let activePartnershipState = null;
let partnerHubRequestSeq = 0;
let historyRequestSeq = 0;
let pendingEndPartnership = null;
let endDialogReturnFocus = null;
let endingInFlight = false;

function initializeRewardsPage() {
    loadProgress();
    loadBadges();
    loadXpHistory();
    loadLeaderboard();

    setupDailyCheckIn();
    setupPartnerInvitation();
    setupPartnerHubControls();
    setupEndPartnershipDialog();

    refreshPartnerHub();
}

if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initializeRewardsPage);
} else {
    initializeRewardsPage();
}

function getCsrfHeaders() {
    const token = document.querySelector('meta[name="_csrf"]')?.content
        || document.querySelector('meta[name="csrf-token"]')?.content
        || document.querySelector('form[action$="/logout"] input[name="_csrf"]')?.value;
    const header = document.querySelector('meta[name="_csrf_header"]')?.content
        || document.querySelector('meta[name="csrf-header"]')?.content
        || "X-CSRF-TOKEN";
    return token ? { [header]: token } : {};
}

async function apiRequest(endpoint, options = {}) {
    const method = (options.method || "GET").toUpperCase();
    const isMutating = method !== "GET" && method !== "HEAD";
    const headers = {
        Accept: options.expectJson ? "application/json" : "application/json, text/plain;q=0.9",
        ...(isMutating ? getCsrfHeaders() : {}),
        ...(options.body ? { "Content-Type": "application/json" } : {}),
        ...options.headers
    };

    const response = await fetch(endpoint, {
        credentials: "same-origin",
        cache: "no-store",
        ...options,
        method,
        headers
    });

    if (response.redirected) {
        const error = new Error("Your session expired. Please sign in again.");
        error.status = 401;
        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    const contentType = response.headers.get("content-type") || "";
    const isJson = contentType.includes("application/json");
    const payload = isJson
        ? await response.json().catch(() => null)
        : await response.text().catch(() => "");

    if (!response.ok) {
        const serverMessage = payload && typeof payload === "object" && payload.message
            ? payload.message
            : typeof payload === "string" && payload.trim() && !contentType.includes("text/html")
                ? payload.trim()
                : "";
        const fallback = response.status === 403
            ? "You do not have permission to perform this action. Please refresh and try again."
            : "Could not complete this request. Please try again.";
        const error = new Error(serverMessage || fallback);
        error.status = response.status;
        throw error;
    }

    if (options.expectJson && !isJson) {
        const error = new Error("Please log in to view your rewards.");
        error.status = 401;
        throw error;
    }

    return payload;
}

async function fetchRewardData(endpoint) {
    return apiRequest(endpoint, { expectJson: true });
}

function createEl(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text != null) node.textContent = text;
    return node;
}

function setStatus(elementOrId, message, variant = "info") {
    const node = typeof elementOrId === "string"
        ? document.getElementById(elementOrId)
        : elementOrId;
    if (!node) return;
    if (!message) {
        node.textContent = "";
        node.hidden = true;
        node.className = "reward-status";
        node.setAttribute("role", "status");
        return;
    }
    node.textContent = message;
    node.hidden = false;
    node.className = `reward-status is-${variant}`;
    node.setAttribute("role", variant === "error" ? "alert" : "status");
}

function renderLoading(container, message) {
    container.setAttribute("aria-busy", "true");
    container.replaceChildren(createEl("div", "reward-loading", message));
}

function renderEmpty(container, message) {
    container.setAttribute("aria-busy", "false");
    container.replaceChildren(createEl("div", "reward-empty", message));
}

function renderError(container, message, onRetry) {
    container.setAttribute("aria-busy", "false");
    const box = createEl("div", "reward-error-box");
    box.setAttribute("role", "alert");
    box.appendChild(createEl("p", "", message));
    if (typeof onRetry === "function") {
        const retry = createEl("button", "reward-btn reward-btn-outline reward-btn-sm", "Try again");
        retry.type = "button";
        retry.addEventListener("click", onRetry);
        box.appendChild(retry);
    }
    container.replaceChildren(box);
}

// Parse YYYY-MM-DD in local calendar coordinates to avoid UTC midnight off-by-one shifts.
function formatLocalDate(dateString) {
    if (!dateString) return "None yet";
    const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(dateString);
    if (!match) return dateString;
    const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
    return date.toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" });
}

function formatDateTime(isoString) {
    if (!isoString) return "";
    const date = new Date(isoString);
    if (Number.isNaN(date.getTime())) return "";
    return date.toLocaleString(undefined, { month: "short", day: "numeric", year: "numeric", hour: "numeric", minute: "2-digit" });
}

function formatShortDate(isoString) {
    if (!isoString) return "";
    const date = new Date(isoString);
    if (Number.isNaN(date.getTime())) return "";
    return date.toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" });
}

function formatTimeOnly(isoString) {
    if (!isoString) return "";
    const date = new Date(isoString);
    if (Number.isNaN(date.getTime())) return "";
    return date.toLocaleTimeString(undefined, { hour: "numeric", minute: "2-digit" });
}

function formatDays(count) {
    const num = Number(count) || 0;
    return `${num} ${num === 1 ? "day" : "days"}`;
}

// Load XP, level and streak information
async function loadProgress() {
    try {
        const progress = await fetchRewardData("/api/rewards/me");
        document.dispatchEvent(new CustomEvent("betterme:rewards-updated", { detail: progress }));

        document.getElementById("totalXp").textContent = progress.totalXp;
        document.getElementById("currentLevel").textContent = progress.level;
        document.getElementById("currentStreak").textContent = progress.currentStreak;

        const checkInButton = document.getElementById("dailyCheckInBtn");
        const checkInMessage = document.getElementById("checkInMessage");
        const now = new Date();
        const today =
            now.getFullYear() + "-" +
            String(now.getMonth() + 1).padStart(2, "0") + "-" +
            String(now.getDate()).padStart(2, "0");

        if (progress.lastCheckInDate === today) {
            checkInButton.disabled = true;
            checkInButton.textContent = "Checked in today";
            checkInMessage.textContent = "You've already earned today's 5 XP!";
        } else {
            checkInButton.disabled = false;
            checkInButton.textContent = "Check in today";
            checkInMessage.textContent = "";
        }

        // Level formula used by XpService:
        // level = 1 + floor(sqrt(totalXp / 100))
        const currentLevel = progress.level;
        const totalXp = progress.totalXp;
        const currentLevelXp = 100 * Math.pow(currentLevel - 1, 2);
        const nextLevelXp = 100 * Math.pow(currentLevel, 2);
        const xpIntoLevel = totalXp - currentLevelXp;
        const xpNeeded = nextLevelXp - currentLevelXp;
        const percentage = Math.min(100, Math.max(0, (xpIntoLevel / xpNeeded) * 100));

        document.getElementById("levelProgressText").textContent =
            `${xpIntoLevel} / ${xpNeeded} XP toward Level ${currentLevel + 1}`;
        document.getElementById("levelProgressBar").style.width = `${percentage}%`;
        document.getElementById("levelProgressPercent").textContent = `${Math.round(percentage)}%`;
        document.getElementById("levelProgressTrack").setAttribute("aria-valuenow", String(Math.round(percentage)));
    } catch (error) {
        console.error("Progress loading error:", error);
        document.getElementById("levelProgressText").textContent = error.message;
    }
}

// Load earned badges
async function loadBadges() {
    const container = document.getElementById("badgesContainer");
    try {
        const badges = await fetchRewardData("/api/rewards/badges");
        container.replaceChildren();
        if (!badges.length) {
            renderEmpty(container, "No badges earned yet. Keep going!");
            return;
        }
        badges.forEach(badge => {
            const card = createEl("article", "reward-card");
            const icon = createEl("div", "reward-value reward-gold");
            const badgeIcon = createEl("i", "bi " + (/^bi-[a-z0-9-]+$/.test(badge.icon || "") ? badge.icon : "bi-award-fill"));
            badgeIcon.setAttribute("aria-hidden", "true");
            icon.appendChild(badgeIcon);

            const name = createEl("h3", "", badge.name);
            const description = createEl("p", "reward-muted", badge.description);
            const date = createEl(
                "small",
                "reward-muted",
                badge.unlockedAt ? `Unlocked: ${formatShortDate(badge.unlockedAt)}` : ""
            );
            card.append(icon, name, description, date);
            container.appendChild(card);
        });
    } catch (error) {
        console.error("Badge loading error:", error);
        renderError(container, error.message, loadBadges);
    }
}

// Load XP history
async function loadXpHistory() {
    const container = document.getElementById("historyContainer");
    try {
        const history = await fetchRewardData("/api/rewards/history");
        container.replaceChildren();
        if (!history.length) {
            renderEmpty(container, "No XP activity recorded yet.");
            return;
        }
        const activityLabels = {
            DAILY_CHECK_IN: "Daily check-in",
            GOAL_COMPLETED: "Goal completed",
            JOURNAL_ENTRY: "Reflection written"
        };
        history.forEach(transaction => {
            const card = createEl("div", "reward-card");
            const activity = createEl(
                "strong",
                "",
                activityLabels[transaction.activityType]
                    || String(transaction.activityType || "Progress earned").toLowerCase().replaceAll("_", " ")
            );
            const amount = createEl("span", "reward-accent reward-xp-amount", `+${transaction.xpAmount} XP`);
            const date = createEl(
                "p",
                "reward-muted",
                transaction.createdAt ? new Date(transaction.createdAt).toLocaleString() : ""
            );
            card.append(activity, amount, date);
            container.appendChild(card);
        });
    } catch (error) {
        console.error("XP history loading error:", error);
        renderError(container, error.message, loadXpHistory);
    }
}

// Load Friends Leaderboard
async function loadLeaderboard() {
    const container = document.getElementById("leaderboardContainer");
    if (!container) return;
    renderLoading(container, "Loading friends leaderboard...");

    try {
        const entries = await fetchRewardData("/api/rewards/leaderboard");
        container.setAttribute("aria-busy", "false");
        container.replaceChildren();

        if (!entries.length) {
            renderEmpty(container, "Add friends on Social to compare XP and streaks.");
            return;
        }

        const list = createEl("ol", "reward-leaderboard-list");
        entries.forEach(entry => {
            const row = createEl("li", `reward-leaderboard-row${entry.currentUser ? " is-self" : ""}`);
            const rank = createEl("span", "reward-rank", `#${entry.rank}`);
            const info = createEl("div", "reward-leaderboard-info");
            info.append(
                createEl("strong", "", entry.currentUser ? `${entry.name} (You)` : entry.name),
                createEl("span", "reward-muted", `Level ${entry.level} · ${formatDays(entry.currentStreak)} streak`)
            );
            const xp = createEl("span", "reward-accent reward-leaderboard-xp", `${entry.totalXp} XP`);
            row.append(rank, info, xp);
            list.appendChild(row);
        });
        container.appendChild(list);
    } catch (error) {
        console.error("Leaderboard loading error:", error);
        renderError(container, error.message, loadLeaderboard);
    }
}

// Personal Daily Check-in
function setupDailyCheckIn() {
    document.getElementById("dailyCheckInBtn").addEventListener("click", async () => {
        const button = document.getElementById("dailyCheckInBtn");
        const message = document.getElementById("checkInMessage");
        button.disabled = true;
        message.textContent = "Recording check-in...";

        try {
            await apiRequest("/api/rewards/check-in", { method: "POST" });
            message.textContent = "Check-in successful! You earned 5 XP.";
            button.textContent = "Checked in today";
            await Promise.all([loadProgress(), loadXpHistory(), loadLeaderboard()]);
        } catch (error) {
            message.textContent = error.message;
            button.disabled = false;
        }
    });
}

function setupPartnerHubControls() {
    const refreshBtn = document.getElementById("refreshPartnerHubBtn");
    if (refreshBtn) {
        refreshBtn.addEventListener("click", async () => {
            refreshBtn.disabled = true;
            setStatus("partnerHubMessage", "Refreshing partnership data...", "loading");
            try {
                await refreshPartnerHub();
                setStatus("partnerHubMessage", "", "info");
            } finally {
                refreshBtn.disabled = false;
            }
        });
    }
}

async function refreshPartnerHub() {
    const seq = ++partnerHubRequestSeq;
    await Promise.allSettled([
        loadPendingInvitations(seq),
        loadSentInvitations(seq),
        loadActivePartners(seq),
        loadPastPartnerships(seq)
    ]);
}

function updateQuickPartnerSummary(text) {
    const el = document.getElementById("partnerQuickStatus");
    if (el) el.textContent = text;
}

// Accountability Partner Invitation Form
function setupPartnerInvitation() {
    const form = document.getElementById("invitePartnerForm");
    const emailInput = document.getElementById("partnerEmail");
    const button = document.getElementById("invitePartnerBtn");
    if (!form || !emailInput || !button) return;

    form.addEventListener("submit", async event => {
        event.preventDefault();
        const email = emailInput.value.trim();

        if (!email) {
            emailInput.setAttribute("aria-invalid", "true");
            setStatus("partnerMessage", "Please enter your partner's email.", "error");
            emailInput.focus();
            return;
        }

        if (!emailInput.checkValidity()) {
            emailInput.setAttribute("aria-invalid", "true");
            setStatus("partnerMessage", "Please enter a valid email address.", "error");
            emailInput.focus();
            return;
        }

        emailInput.removeAttribute("aria-invalid");
        button.disabled = true;
        setStatus("partnerMessage", "Sending invitation...", "loading");

        try {
            const result = await apiRequest("/api/rewards/partnerships/invite", {
                method: "POST",
                body: JSON.stringify({ recipientEmail: email })
            });
            const messageText = typeof result === "string" && result.trim()
                ? result.trim()
                : "Accountability invitation sent successfully.";
            setStatus("partnerMessage", messageText, "success");
            emailInput.value = "";
            await loadSentInvitations();
        } catch (error) {
            setStatus("partnerMessage", error.message, "error");
            if (error.status === 409) {
                await refreshPartnerHub();
            }
        } finally {
            button.disabled = false;
        }
    });

    emailInput.addEventListener("input", () => {
        emailInput.removeAttribute("aria-invalid");
    });
}

// Received Invitations
async function loadPendingInvitations(expectedSeq) {
    const container = document.getElementById("invitationsContainer");
    renderLoading(container, "Loading received invitations...");

    try {
        const invitations = await fetchRewardData("/api/rewards/partnerships/invitations");
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;

        container.setAttribute("aria-busy", "false");
        container.replaceChildren();

        if (!invitations.length) {
            renderEmpty(container, "No received invitations right now.");
            return;
        }

        const list = createEl("div", "reward-card-list");
        invitations.forEach(invitation => {
            const card = createEl("article", "reward-mini-card");
            const top = createEl("div", "reward-mini-top");
            const identity = createEl("div", "reward-identity");
            identity.append(
                createEl("h4", "", invitation.requesterName),
                createEl("p", "reward-muted reward-break", invitation.requesterEmail)
            );
            top.append(identity, createEl("span", "reward-pill is-pending", "Pending"));

            const meta = createEl(
                "p",
                "reward-meta",
                invitation.createdAt ? `Invited ${formatDateTime(invitation.createdAt)}` : ""
            );

            const actions = createEl("div", "reward-actions");
            const acceptButton = createEl("button", "reward-btn reward-btn-sm", "Accept");
            acceptButton.type = "button";
            const rejectButton = createEl("button", "reward-btn reward-btn-outline reward-btn-sm", "Reject");
            rejectButton.type = "button";

            const cardStatus = createEl("p", "reward-status");
            cardStatus.hidden = true;

            acceptButton.addEventListener("click", () => {
                respondToInvitation(invitation.id, true, [acceptButton, rejectButton], cardStatus);
            });
            rejectButton.addEventListener("click", () => {
                respondToInvitation(invitation.id, false, [acceptButton, rejectButton], cardStatus);
            });

            actions.append(acceptButton, rejectButton);
            card.append(top, meta, actions, cardStatus);
            list.appendChild(card);
        });
        container.appendChild(list);
    } catch (error) {
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;
        console.error("Invitation loading error:", error);
        renderError(container, error.message, () => loadPendingInvitations());
    }
}

async function respondToInvitation(invitationId, accept, buttons, cardStatus) {
    buttons.forEach(btn => { btn.disabled = true; });
    setStatus(cardStatus, accept ? "Accepting invitation..." : "Rejecting invitation...", "loading");

    try {
        const result = await apiRequest(`/api/rewards/partnerships/${invitationId}/respond`, {
            method: "POST",
            body: JSON.stringify({ accept })
        });
        const text = typeof result === "string" && result.trim()
            ? result.trim()
            : accept ? "Invitation accepted successfully." : "Invitation rejected successfully.";
        setStatus("partnerHubMessage", text, "success");

        if (accept) {
            await refreshPartnerHub();
        } else {
            await loadPendingInvitations();
        }
    } catch (error) {
        console.error("Invitation response error:", error);
        setStatus(cardStatus, error.message, "error");
        setStatus("partnerHubMessage", error.message, "error");
        if (error.status === 409 || error.status === 404) {
            await refreshPartnerHub();
        } else {
            buttons.forEach(btn => { btn.disabled = false; });
        }
    }
}

// Sent Invitations (read-only list; no cancel button in Phase 1)
async function loadSentInvitations(expectedSeq) {
    const container = document.getElementById("sentInvitationsContainer");
    renderLoading(container, "Loading sent invitations...");

    try {
        const invitations = await fetchRewardData("/api/rewards/partnerships/sent");
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;

        container.setAttribute("aria-busy", "false");
        container.replaceChildren();

        if (!invitations.length) {
            renderEmpty(container, "No sent invitations waiting for a response.");
            return;
        }

        const list = createEl("div", "reward-card-list");
        invitations.forEach(invitation => {
            const card = createEl("article", "reward-mini-card");
            const top = createEl("div", "reward-mini-top");
            const identity = createEl("div", "reward-identity");
            identity.append(
                createEl("h4", "", invitation.recipientName),
                createEl("p", "reward-muted reward-break", invitation.recipientEmail)
            );
            top.append(identity, createEl("span", "reward-pill is-pending", "Awaiting reply"));

            const meta = createEl(
                "p",
                "reward-meta",
                invitation.createdAt ? `Sent ${formatDateTime(invitation.createdAt)}` : ""
            );
            card.append(top, meta);
            list.appendChild(card);
        });
        container.appendChild(list);
    } catch (error) {
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;
        console.error("Sent invitations loading error:", error);
        renderError(container, error.message, () => loadSentInvitations());
    }
}

// Active Partnership & Shared Daily Check-In
async function loadActivePartners(expectedSeq) {
    const container = document.getElementById("partnersContainer");
    const historyContainer = document.getElementById("sharedHistoryContainer");
    renderLoading(container, "Loading active partnership...");

    try {
        const partners = await fetchRewardData("/api/rewards/partnerships/active");
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;

        if (!partners.length) {
            activePartnershipState = null;
            renderEmpty(container, "No active partner yet. Send an invitation or accept one to start checking in together.");
            renderEmpty(historyContainer, "Shared daily check-ins will appear here when you have an active partner.");
            updateQuickPartnerSummary("No active partner yet. Invite someone below to start a shared streak.");
            return;
        }

        const statuses = await Promise.all(
            partners.map(partner =>
                fetchRewardData(`/api/rewards/partnerships/${partner.partnershipId}/check-in`)
                    .then(status => ({ partner, status, error: null }))
                    .catch(error => ({ partner, status: null, error }))
            )
        );
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;

        activePartnershipState = statuses[0];
        container.setAttribute("aria-busy", "false");
        container.replaceChildren();

        statuses.forEach(item => {
            container.appendChild(buildActivePartnerCard(item.partner, item.status, item.error));
        });

        const lead = statuses[0];
        if (lead.status) {
            updateQuickPartnerSummary(`Partnered with ${lead.partner.partnerName} · ${formatDays(lead.status.currentStreak)} shared streak.`);
        } else {
            updateQuickPartnerSummary(`Partnered with ${lead.partner.partnerName}.`);
        }

        await loadSharedHistory(lead.partner.partnershipId);
    } catch (error) {
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;
        console.error("Active partner loading error:", error);
        renderError(container, error.message, () => loadActivePartners());
        updateQuickPartnerSummary("Could not load partner status.");
    }
}

function buildActivePartnerCard(partner, status, statusError) {
    const card = createEl("article", "reward-active-card");

    const top = createEl("div", "reward-active-top");
    const identity = createEl("div", "reward-identity");
    identity.append(
        createEl("h4", "", partner.partnerName),
        createEl("p", "reward-muted reward-break", partner.partnerEmail),
        createEl("p", "reward-meta", partner.since ? `Partners since ${formatShortDate(partner.since)}` : "")
    );
    const badge = status && status.bothCheckedIn
        ? createEl("span", "reward-pill is-success", "Both checked in today")
        : createEl("span", "reward-pill is-active", "Active");
    top.append(identity, badge);
    card.appendChild(top);

    const cardStatus = createEl("p", "reward-status");
    cardStatus.hidden = true;

    if (statusError) {
        const errBox = createEl("div", "reward-error-box");
        errBox.setAttribute("role", "alert");
        errBox.appendChild(createEl("p", "", `Could not load today's check-in status: ${statusError.message}`));
        const retry = createEl("button", "reward-btn reward-btn-outline reward-btn-sm", "Retry status");
        retry.type = "button";
        retry.addEventListener("click", () => loadActivePartners());
        errBox.appendChild(retry);
        card.appendChild(errBox);
    } else if (status) {
        const metrics = createEl("div", "reward-metric-grid");
        metrics.append(
            buildMetricTile("Shared streak", formatDays(status.currentStreak), "bi-fire"),
            buildMetricTile("Longest streak", formatDays(status.longestStreak), "bi-trophy"),
            buildMetricTile("Last completed", formatLocalDate(status.lastCheckInDate), "bi-calendar2-check")
        );
        card.appendChild(metrics);

        const todayGrid = createEl("div", "reward-today-grid");
        todayGrid.append(
            buildParticipantTile("You", status.viewerCheckedIn, status.viewerCheckedInAt),
            buildParticipantTile(partner.partnerName, status.partnerCheckedIn, status.partnerCheckedInAt)
        );
        card.appendChild(todayGrid);

        const footer = createEl("div", "reward-active-actions");
        const checkInBtn = createEl("button", "reward-btn");
        checkInBtn.type = "button";
        checkInBtn.disabled = Boolean(status.viewerCheckedIn);
        checkInBtn.textContent = status.viewerCheckedIn ? "Checked in today" : "Check in together";
        checkInBtn.addEventListener("click", () => submitSharedCheckIn(partner, checkInBtn, cardStatus));

        const endBtn = createEl("button", "reward-btn reward-btn-danger-outline reward-btn-sm", "End partnership");
        endBtn.type = "button";
        endBtn.addEventListener("click", () => openEndPartnershipDialog(partner, endBtn));

        footer.append(checkInBtn, endBtn);
        card.append(footer);

        if (status.viewerCheckedIn && !status.partnerCheckedIn) {
            setStatus(cardStatus, `You're checked in for today. Waiting on ${partner.partnerName} to complete today's streak.`, "info");
        } else if (status.bothCheckedIn) {
            setStatus(cardStatus, "Both of you checked in today. Keep the momentum going!", "success");
        }
    } else {
        const endOnly = createEl("div", "reward-active-actions");
        const endBtn = createEl("button", "reward-btn reward-btn-danger-outline reward-btn-sm", "End partnership");
        endBtn.type = "button";
        endBtn.addEventListener("click", () => openEndPartnershipDialog(partner, endBtn));
        endOnly.appendChild(endBtn);
        card.appendChild(endOnly);
    }

    card.appendChild(cardStatus);
    return card;
}

function buildMetricTile(label, value, iconName) {
    const tile = createEl("div", "reward-metric-tile");
    const head = createEl("span", "reward-label");
    const icon = createEl("i", `bi ${iconName}`);
    icon.setAttribute("aria-hidden", "true");
    head.append(icon, document.createTextNode(` ${label}`));
    tile.append(head, createEl("strong", "", value));
    return tile;
}

function buildParticipantTile(label, checkedIn, checkedInAt) {
    const tile = createEl("div", `reward-participant-tile ${checkedIn ? "is-done" : "is-waiting"}`);
    const icon = createEl("i", `bi ${checkedIn ? "bi-check-circle-fill" : "bi-clock"}`);
    icon.setAttribute("aria-hidden", "true");
    const copy = createEl("div", "reward-participant-copy");
    copy.appendChild(createEl("strong", "", label));
    const detail = checkedIn
        ? (checkedInAt ? `Checked in at ${formatTimeOnly(checkedInAt)}` : "Checked in today")
        : "Not checked in yet";
    copy.appendChild(createEl("span", "", detail));
    tile.append(icon, copy);
    return tile;
}

async function submitSharedCheckIn(partner, button, cardStatus) {
    button.disabled = true;
    setStatus(cardStatus, "Recording shared check-in...", "loading");

    try {
        const updated = await apiRequest(`/api/rewards/partnerships/${partner.partnershipId}/check-in`, {
            method: "POST",
            expectJson: true
        });
        const msg = updated.bothCheckedIn
            ? `Shared check-in complete! Your streak with ${partner.partnerName} is now ${formatDays(updated.currentStreak)}.`
            : `Checked in for today! Waiting on ${partner.partnerName}.`;
        setStatus("partnerHubMessage", msg, "success");
        await loadActivePartners();
    } catch (error) {
        console.error("Shared check-in error:", error);
        setStatus(cardStatus, error.message, "error");
        setStatus("partnerHubMessage", error.message, "error");
        if (error.status === 409 || error.status === 403 || error.status === 404) {
            await refreshPartnerHub();
        } else {
            button.disabled = false;
        }
    }
}

// Shared Check-in History (for active partnership or past partnership detail drawer)
async function loadSharedHistory(partnershipId, targetContainer = null, partnerLabel = null) {
    const isMain = targetContainer === null;
    const container = targetContainer || document.getElementById("sharedHistoryContainer");
    const seq = isMain ? ++historyRequestSeq : null;

    renderLoading(container, "Loading check-in history...");
    try {
        const history = await fetchRewardData(`/api/rewards/partnerships/${partnershipId}/check-ins?limit=60`);
        if (isMain && seq !== historyRequestSeq) return;

        container.setAttribute("aria-busy", "false");
        container.replaceChildren();

        if (!history.length) {
            renderEmpty(container, "No shared check-in records yet.");
            return;
        }

        const displayPartner = partnerLabel || activePartnershipState?.partner?.partnerName || "Partner";
        container.appendChild(buildHistoryList(history, displayPartner));
    } catch (error) {
        if (isMain && seq !== historyRequestSeq) return;
        console.error("Shared history loading error:", error);
        renderError(container, error.message, () => loadSharedHistory(partnershipId, targetContainer, partnerLabel));
    }
}

function buildHistoryList(items, partnerName) {
    const list = createEl("ul", "reward-history-list");
    items.forEach(item => {
        const row = createEl("li", `reward-history-row ${item.bothCheckedIn ? "is-complete" : "is-partial"}`);

        const top = createEl("div", "reward-history-top");
        top.appendChild(createEl("strong", "", formatLocalDate(item.date)));
        const pill = item.bothCheckedIn
            ? createEl("span", "reward-pill is-success", "Completed together")
            : createEl("span", "reward-pill is-muted", "Partial check-in");
        top.appendChild(pill);

        const detail = createEl("div", "reward-history-detail");
        const youText = item.viewerCheckedIn
            ? `You: ${formatTimeOnly(item.viewerCheckedInAt) || "Checked in"}${item.viewerVerificationStatus && item.viewerVerificationStatus !== "PENDING" ? ` (${item.viewerVerificationStatus.toLowerCase()})` : ""}`
            : "You: Missed";
        const partnerText = item.partnerCheckedIn
            ? `${partnerName}: ${formatTimeOnly(item.partnerCheckedInAt) || "Checked in"}`
            : `${partnerName}: Missed`;

        detail.append(
            createEl("span", item.viewerCheckedIn ? "is-done" : "is-missed", youText),
            createEl("span", item.partnerCheckedIn ? "is-done" : "is-missed", partnerText)
        );

        row.append(top, detail);

        if (item.partnerCheckedIn && item.partnerCheckInId && activePartnershipState?.partner?.partnershipId) {
            const partnershipId = activePartnershipState.partner.partnershipId;
            const reviewBox = createEl("div", "reward-review-box");
            const vStatus = item.partnerVerificationStatus || "PENDING";
            if (vStatus !== "PENDING") {
                const badge = createEl(
                    "span",
                    `reward-pill ${vStatus === "CONFIRMED" ? "is-success" : "is-pending"}`,
                    vStatus === "CONFIRMED" ? "Confirmed by you" : "Questioned by you"
                );
                reviewBox.appendChild(badge);
                if (item.partnerVerificationNote) {
                    reviewBox.appendChild(createEl("span", "reward-muted", `Note: ${item.partnerVerificationNote}`));
                }
            } else {
                const confirmBtn = createEl("button", "reward-btn reward-btn-sm", "Confirm");
                confirmBtn.type = "button";
                const questionBtn = createEl("button", "reward-btn reward-btn-outline reward-btn-sm", "Question");
                questionBtn.type = "button";
                confirmBtn.addEventListener("click", () => submitCheckInReview(partnershipId, item.partnerCheckInId, "CONFIRM", null, [confirmBtn, questionBtn]));
                questionBtn.addEventListener("click", () => submitCheckInReview(partnershipId, item.partnerCheckInId, "QUESTION", "Could you share a quick update?", [confirmBtn, questionBtn]));
                reviewBox.append(confirmBtn, questionBtn);
            }
            row.appendChild(reviewBox);
        }

        list.appendChild(row);
    });
    return list;
}

async function submitCheckInReview(partnershipId, checkInId, action, note, buttons) {
    buttons.forEach(b => { b.disabled = true; });
    try {
        await apiRequest(`/api/rewards/partnerships/${partnershipId}/check-ins/${checkInId}/review`, {
            method: "POST",
            expectJson: true,
            body: JSON.stringify({ action, note })
        });
        setStatus(
            "partnerHubMessage",
            action === "CONFIRM" ? "Partner check-in confirmed." : "Partner check-in questioned and partner notified.",
            "success"
        );
        await loadSharedHistory(partnershipId);
    } catch (error) {
        setStatus("partnerHubMessage", error.message, "error");
        buttons.forEach(b => { b.disabled = false; });
    }
}

// Past / Terminated Partnerships (Preserved History)
async function loadPastPartnerships(expectedSeq) {
    const container = document.getElementById("pastPartnershipsContainer");
    renderLoading(container, "Loading past partnerships...");

    try {
        const past = await fetchRewardData("/api/rewards/partnerships/past");
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;

        container.setAttribute("aria-busy", "false");
        container.replaceChildren();

        if (!past.length) {
            renderEmpty(container, "No ended partnerships yet. History from past partnerships will stay preserved here.");
            return;
        }

        const list = createEl("div", "reward-past-list");
        past.forEach(item => {
            const card = createEl("article", "reward-past-card");

            const top = createEl("div", "reward-mini-top");
            const identity = createEl("div", "reward-identity");
            identity.append(
                createEl("h4", "", item.partnerName),
                createEl("p", "reward-muted reward-break", item.partnerEmail)
            );
            top.append(identity, createEl("span", "reward-pill is-ended", "Ended"));

            const windowText = [
                item.startedAt ? `Started ${formatShortDate(item.startedAt)}` : null,
                item.endedAt ? `Ended ${formatShortDate(item.endedAt)}` : null,
                item.endedByCurrentUser ? "Ended by you" : `Ended by ${item.partnerName}`
            ].filter(Boolean).join(" · ");

            const stats = createEl("p", "reward-meta",
                `Final streak: ${formatDays(item.currentStreak)} · Best streak: ${formatDays(item.longestStreak)} · Last completed: ${formatLocalDate(item.lastCheckInDate)}`
            );

            const details = createEl("details", "reward-history-details");
            const summary = createEl("summary", "", "View preserved check-in history");
            const historySlot = createEl("div", "reward-history-slot");
            let loaded = false;

            details.addEventListener("toggle", () => {
                if (details.open && !loaded) {
                    loaded = true;
                    loadSharedHistory(item.partnershipId, historySlot, item.partnerName);
                }
            });

            details.append(summary, historySlot);
            card.append(top, createEl("p", "reward-meta", windowText), stats, details);
            list.appendChild(card);
        });
        container.appendChild(list);
    } catch (error) {
        if (expectedSeq && expectedSeq !== partnerHubRequestSeq) return;
        console.error("Past partnerships loading error:", error);
        renderError(container, error.message, () => loadPastPartnerships());
    }
}

// Accessible End Partnership Confirmation Dialog
function setupEndPartnershipDialog() {
    const dialog = document.getElementById("endPartnershipDialog");
    const closeBtn = document.getElementById("closeEndDialogBtn");
    const cancelBtn = document.getElementById("cancelEndPartnershipBtn");
    const confirmBtn = document.getElementById("confirmEndPartnershipBtn");
    if (!dialog || !closeBtn || !cancelBtn || !confirmBtn) return;

    const closeDialog = () => {
        if (endingInFlight) return;
        if (dialog.open) dialog.close();
    };

    closeBtn.addEventListener("click", closeDialog);
    cancelBtn.addEventListener("click", closeDialog);

    dialog.addEventListener("cancel", event => {
        if (endingInFlight) event.preventDefault();
    });

    dialog.addEventListener("close", () => {
        setStatus("endDialogMessage", "", "info");
        pendingEndPartnership = null;
        if (endDialogReturnFocus && endDialogReturnFocus.isConnected) {
            endDialogReturnFocus.focus();
        }
        endDialogReturnFocus = null;
    });

    confirmBtn.addEventListener("click", async () => {
        if (!pendingEndPartnership || endingInFlight) return;
        const target = pendingEndPartnership;
        endingInFlight = true;
        confirmBtn.disabled = true;
        cancelBtn.disabled = true;
        closeBtn.disabled = true;
        setStatus("endDialogMessage", "Ending partnership...", "loading");

        try {
            await apiRequest(`/api/rewards/partnerships/${target.partnershipId}`, {
                method: "DELETE"
            });
            endingInFlight = false;
            if (dialog.open) dialog.close();
            setStatus(
                "partnerHubMessage",
                `Partnership with ${target.partnerName} ended. Your check-in history has been preserved.`,
                "success"
            );
            await refreshPartnerHub();
        } catch (error) {
            console.error("End partnership error:", error);
            setStatus("endDialogMessage", error.message, "error");
            if (error.status === 409 || error.status === 404 || error.status === 403) {
                await refreshPartnerHub();
            }
        } finally {
            endingInFlight = false;
            confirmBtn.disabled = false;
            cancelBtn.disabled = false;
            closeBtn.disabled = false;
        }
    });
}

function openEndPartnershipDialog(partner, triggerButton) {
    const dialog = document.getElementById("endPartnershipDialog");
    if (!dialog) return;
    pendingEndPartnership = partner;
    endDialogReturnFocus = triggerButton || document.activeElement;
    document.getElementById("endDialogPartnerName").textContent = partner.partnerName;
    setStatus("endDialogMessage", "", "info");
    if (!dialog.open) dialog.showModal();
    document.getElementById("cancelEndPartnershipBtn").focus();
}





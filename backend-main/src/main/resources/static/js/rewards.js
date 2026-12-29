function initializeRewardsPage() {
    loadProgress();
    loadBadges();
    loadXpHistory();

    setupDailyCheckIn();
    setupPartnerInvitation();
    loadPendingInvitations();
    loadActivePartners();
}

if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initializeRewardsPage);
} else {
    initializeRewardsPage();
}
async function fetchRewardData(endpoint) {
    const response = await fetch(endpoint);

    if (!response.ok) {
        throw new Error("Could not load reward data.");
    }

    const contentType = response.headers.get("content-type") || "";

    if (!contentType.includes("application/json")) {
        throw new Error("Please log in to view your rewards.");
    }

    return response.json();
}

// Load XP, level and streak information
async function loadProgress() {
    try {
        const progress = await fetchRewardData("/api/rewards/me");
        document.dispatchEvent(new CustomEvent('betterme:rewards-updated', { detail: progress }));

        document.getElementById("totalXp").textContent =
            progress.totalXp;

        document.getElementById("currentLevel").textContent =
            progress.level;

        document.getElementById("currentStreak").textContent =
            progress.currentStreak;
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

        const percentage = Math.min(
            100,
            Math.max(0, (xpIntoLevel / xpNeeded) * 100)
        );

        document.getElementById("levelProgressText").textContent =
            `${xpIntoLevel} / ${xpNeeded} XP toward Level ${currentLevel + 1}`;

        document.getElementById("levelProgressBar").style.width =
            `${percentage}%`;
        document.getElementById("levelProgressPercent").textContent = `${Math.round(percentage)}%`;
        document.getElementById("levelProgressTrack").setAttribute('aria-valuenow', String(Math.round(percentage)));

    } catch (error) {
        console.error("Progress loading error:", error);

        document.getElementById("levelProgressText").textContent =
            error.message;
    }
}

// Load earned badges
async function loadBadges() {
    const container = document.getElementById("badgesContainer");

    try {
        const badges = await fetchRewardData("/api/rewards/badges/catalog");

        container.replaceChildren();

        if (!badges.length) {
            container.innerHTML =
                '<div class="reward-empty">No badges earned yet. Keep going!</div>';
            return;
        }

        badges.forEach(badge => {
            const card = document.createElement("article");
            card.className = "reward-card";
            card.classList.toggle('badge-locked', !badge.earned);

            const icon = document.createElement("div");
            icon.className = "reward-value reward-gold";
            if (/^\/images\/challenge-badges\/[a-z]+\.png$/.test(badge.icon || '')) {
                const image = document.createElement('img'); image.src = badge.icon; image.alt = ''; image.className = 'reward-badge-art'; image.loading = 'lazy'; icon.appendChild(image);
            } else {
                const badgeIcon = document.createElement('i');
                badgeIcon.className = 'bi ' + (/^bi-[a-z0-9-]+$/.test(badge.icon || '') ? badge.icon : 'bi-award-fill');
                badgeIcon.setAttribute('aria-hidden', 'true');
                icon.appendChild(badgeIcon);
            }

            const name = document.createElement("h3");
            name.textContent = badge.name;

            const description = document.createElement("p");
            description.className = "reward-muted";
            description.textContent = badge.description;

            const date = document.createElement("small");
            date.className = "reward-muted";
            date.textContent = badge.earned
                ? `Earned · ${new Date(badge.unlockedAt).toLocaleDateString()}`
                : `Locked · ${badge.current} / ${badge.target} ${badge.unit}`;

            card.append(icon, name, description, date);
            container.appendChild(card);
        });

    } catch (error) {
        console.error("Badge loading error:", error);

        container.textContent = error.message;
    }
}

// Load XP history
async function loadXpHistory() {
    const container = document.getElementById("historyContainer");

    try {
        const history = await fetchRewardData("/api/rewards/history");

        container.replaceChildren();

        if (!history.length) {
            container.innerHTML =
                '<div class="reward-empty">No XP activity recorded yet.</div>';
            return;
        }

        history.forEach(transaction => {
            const card = document.createElement("div");
            card.className = "reward-card";
            card.style.marginBottom = "12px";

            const activity = document.createElement("strong");
            const activityLabels = { DAILY_CHECK_IN: 'Daily check-in', GOAL_COMPLETED: 'Goal completed', JOURNAL_ENTRY: 'Reflection written' };
            activity.textContent = activityLabels[transaction.activityType] || String(transaction.activityType || 'Progress earned').toLowerCase().replaceAll('_', ' ');

            const amount = document.createElement("span");
            amount.className = "reward-accent";
            amount.style.float = "right";
            amount.textContent = `+${transaction.xpAmount} XP`;

            const date = document.createElement("p");
            date.className = "reward-muted";
            date.textContent = transaction.createdAt
                ? new Date(transaction.createdAt).toLocaleString()
                : "";

            card.append(activity, amount, date);
            container.appendChild(card);
        });

    } catch (error) {
        console.error("XP history loading error:", error);

        container.textContent = error.message;
    }
}
// Daily Check-in
function setupDailyCheckIn() {
document.getElementById("dailyCheckInBtn")
    .addEventListener("click", async () => {

        const button = document.getElementById("dailyCheckInBtn");
        const message = document.getElementById("checkInMessage");

        const csrfToken = document.querySelector(
            'meta[name="_csrf"]'
        )?.content;

        const csrfHeader = document.querySelector(
            'meta[name="_csrf_header"]'
        )?.content;

        button.disabled = true;
        message.textContent = "Recording check-in...";

        try {
            const response = await fetch("/api/rewards/check-in", {
                method: "POST",
                headers: {
                    [csrfHeader]: csrfToken
                }
            });

            if (!response.ok) {
                throw new Error("Could not record check-in.");
            }

            message.textContent = "Check-in successful! You earned 5 XP.";
            button.textContent = "Checked in today";

            await loadProgress();
            await loadXpHistory();

        } catch (error) {
            message.textContent = error.message;
            button.disabled = false;
        }
    });}
    // Accountability Partner Invitation
    function setupPartnerInvitation() {
document.getElementById("invitePartnerBtn")
    .addEventListener("click", async () => {

        const emailInput = document.getElementById("partnerEmail");
        const button = document.getElementById("invitePartnerBtn");
        const message = document.getElementById("partnerMessage");

        const email = emailInput.value.trim();

        if (!email) {
            message.textContent = "Please enter your partner's email.";
            return;
        }

        const csrfToken = document.querySelector(
            'meta[name="_csrf"]'
        )?.content;

        const csrfHeader = document.querySelector(
            'meta[name="_csrf_header"]'
        )?.content;

        button.disabled = true;
        message.textContent = "Sending invitation...";

        try {
            const response = await fetch(
                "/api/rewards/partnerships/invite",
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        [csrfHeader]: csrfToken
                    },
                    body: JSON.stringify({
                        recipientEmail: email
                    })
                }
            );

            const result = await response.text();

            if (!response.ok) {
                throw new Error(result || "Invitation failed.");
            }

            message.textContent = result;
            emailInput.value = "";

        } catch (error) {
            message.textContent = error.message;
        } finally {
            button.disabled = false;
        }
    });}
    // Load received accountability invitations

async function loadPendingInvitations() {
    const container = document.getElementById("invitationsContainer");

    try {
        const invitations = await fetchRewardData(
            "/api/rewards/partnerships/invitations"
        );

        container.replaceChildren();

        if (!invitations.length) {
            container.innerHTML =
                '<p class="reward-muted">No pending invitations.</p>';
            return;
        }

        invitations.forEach(invitation => {
            const card = document.createElement("div");
            card.className = "reward-card";
            card.style.marginBottom = "12px";

            const name = document.createElement("h3");
            name.textContent = invitation.requesterName;

            const email = document.createElement("p");
            email.className = "reward-muted";
            email.textContent = invitation.requesterEmail;

            const date = document.createElement("p");
            date.className = "reward-muted";
            date.textContent = invitation.createdAt
                ? new Date(invitation.createdAt).toLocaleString()
                : "";

            const acceptButton = document.createElement("button");
            acceptButton.type = "button";
            acceptButton.className = "reward-btn";
            acceptButton.textContent = "Accept";
            acceptButton.addEventListener("click", () => {
                respondToInvitation(invitation.id, true);
            });

            const rejectButton = document.createElement("button");
            rejectButton.type = "button";
            rejectButton.className = "reward-btn";
            rejectButton.textContent = "Reject";
            rejectButton.style.marginLeft = "8px";
            rejectButton.addEventListener("click", () => {
                respondToInvitation(invitation.id, false);
            });

            card.append(
                name,
                email,
                date,
                acceptButton,
                rejectButton
            );

            container.appendChild(card);
        });

    } catch (error) {
        console.error("Invitation loading error:", error);
        container.textContent = error.message;
    }
}

async function respondToInvitation(invitationId, accept) {
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    try {
        const response = await fetch(
            `/api/rewards/partnerships/${invitationId}/respond`,
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    [csrfHeader]: csrfToken
                },
                body: JSON.stringify({ accept: accept })
            }
        );

        if (!response.ok) {
            throw new Error(await response.text() || "Could not respond to invitation.");
        }

        const message = await response.text();
        alert(message);

        await loadPendingInvitations();

    } catch (error) {
        console.error("Invitation response error:", error);
        alert(error.message);
    }
}

async function loadActivePartners() {
    const container = document.getElementById("partnersContainer");

    try {
        const partners = await fetchRewardData(
            "/api/rewards/partnerships/active"
        );

        container.replaceChildren();

        if (!partners.length) {
            container.innerHTML =
                '<p class="reward-muted">No active partner yet.</p>';
            return;
        }

        partners.forEach(partner => {
            const card = document.createElement("div");
            card.className = "reward-card";
            card.style.marginBottom = "12px";

            const name = document.createElement("h3");
            name.textContent = partner.partnerName;

            const email = document.createElement("p");
            email.className = "reward-muted";
            email.textContent = partner.partnerEmail;

            const since = document.createElement("p");
            since.className = "reward-muted";
            since.textContent = partner.since
                ? "Partners since: " +
                  new Date(partner.since).toLocaleDateString()
                : "";

            card.append(name, email, since);
            container.appendChild(card);
        });

    } catch (error) {
        console.error("Active partner loading error:", error);
        container.textContent = error.message;
    }
}





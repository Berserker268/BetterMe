(function () {
  const shell = document.getElementById("coachChatShell");
  if (!shell) return;

  const persona = shell.dataset.persona;
  const coachName = shell.dataset.coachName || "Coach";
  const chatUrl = shell.dataset.chatUrl || "/coach/chat";

  const messagesEl = document.getElementById("coachMessages");
  const form = document.getElementById("coachForm");
  const input = document.getElementById("coachInput");
  const sendBtn = document.getElementById("coachSendBtn");
  const errorEl = document.getElementById("coachError");
  const charCountEl = document.getElementById("coachCharCount");

  const csrfToken = document.querySelector('meta[name="_csrf"]')?.getAttribute("content");
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.getAttribute("content") || "X-CSRF-TOKEN";

  let inFlight = false;

  function scrollToBottom() {
    messagesEl.scrollTop = messagesEl.scrollHeight;
  }

  function showError(msg) {
    errorEl.textContent = msg;
    errorEl.hidden = false;
  }

  function clearError() {
    errorEl.textContent = "";
    errorEl.hidden = true;
  }

  function updateCharCount() {
    charCountEl.textContent = `${input.value.length} / 1000`;
  }

  function createBubble(role, text, timestamp, isTyping) {
    const article = document.createElement("article");
    article.className = `coach-bubble ${role === "user" ? "is-user" : "is-assistant"}`;

    const meta = document.createElement("div");
    meta.className = "coach-bubble-meta";

    const author = document.createElement("span");
    author.textContent = role === "user" ? "You" : coachName;

    const time = document.createElement("time");
    time.textContent = timestamp || "";

    meta.appendChild(author);
    meta.appendChild(time);

    const body = document.createElement("p");
    body.className = isTyping ? "coach-bubble-text coach-typing" : "coach-bubble-text";
    body.textContent = text;

    article.appendChild(meta);
    article.appendChild(body);
    return article;
  }

  async function sendMessage(rawText) {
    const text = rawText.trim();
    if (!text || inFlight) return;

    clearError();
    inFlight = true;
    sendBtn.disabled = true;

    const emptyState = document.getElementById("coachEmpty");
    if (emptyState) emptyState.hidden = true;

    const tempUserBubble = createBubble("user", text, "Sending...", false);
    const typingBubble = createBubble("assistant", `${coachName} is thinking...`, "", true);
    messagesEl.appendChild(tempUserBubble);
    messagesEl.appendChild(typingBubble);
    scrollToBottom();

    input.value = "";
    updateCharCount();

    try {
      const headers = { "Content-Type": "application/json" };
      if (csrfToken) headers[csrfHeader] = csrfToken;

      const res = await fetch(chatUrl, {
        method: "POST",
        headers,
        body: JSON.stringify({ persona, message: text })
      });

      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        throw new Error(data.error || "Could not reach your coach right now. Please try again.");
      }

      tempUserBubble.replaceWith(
        createBubble("user", data.userMessage.content, data.userMessage.timestamp, false)
      );
      typingBubble.replaceWith(
        createBubble("assistant", data.assistantMessage.content, data.assistantMessage.timestamp, false)
      );
      scrollToBottom();
    } catch (err) {
      tempUserBubble.remove();
      typingBubble.remove();
      if (emptyState && messagesEl.querySelectorAll(".coach-bubble").length === 0) {
        emptyState.hidden = false;
      }
      input.value = text;
      updateCharCount();
      showError(err.message || "Something went wrong. Please try again.");
    } finally {
      inFlight = false;
      sendBtn.disabled = false;
      input.focus();
    }
  }

  form.addEventListener("submit", function (e) {
    e.preventDefault();
    sendMessage(input.value);
  });

  input.addEventListener("input", updateCharCount);

  input.addEventListener("keydown", function (e) {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      sendMessage(input.value);
    }
  });

  document.querySelectorAll(".coach-starter-chip").forEach((btn) => {
    btn.addEventListener("click", () => {
      sendMessage(btn.dataset.prompt || btn.textContent || "");
    });
  });

  updateCharCount();
  scrollToBottom();
})();
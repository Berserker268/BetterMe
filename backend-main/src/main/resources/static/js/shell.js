var btn = document.getElementById("avatarBtn");
var menu = document.getElementById("avatarMenu");
if (btn && menu) {
  btn.addEventListener("click", function (e) {
    e.stopPropagation();
    menu.classList.toggle("open");
    btn.setAttribute("aria-expanded", String(menu.classList.contains("open")));
  });
  document.addEventListener("click", function () { menu.classList.remove("open"); btn.setAttribute("aria-expanded", "false"); });
  document.addEventListener("keydown", function (event) {
    if (event.key === "Escape" && menu.classList.contains("open")) {
      menu.classList.remove("open"); btn.setAttribute("aria-expanded", "false"); btn.focus();
    }
  });
}

// Keep presence fresh on authenticated pages that use the shared top bar.
(() => {
  if (!document.querySelector('.sh-topbar')) return;
  const token = document.querySelector('meta[name="csrf-token"]')?.content
    || document.querySelector('form[action$="/logout"] input[name="_csrf"]')?.value;
  const header = document.querySelector('meta[name="csrf-header"]')?.content || 'X-CSRF-TOKEN';
  if (!token) return;
  let pending = false;
  let stopped = false;
  async function heartbeat() {
    if (pending || stopped) return;
    pending = true;
    try {
      const response = await fetch('/social/api/presence', {
        method: 'POST', credentials: 'same-origin', cache: 'no-store', headers: { [header]: token }
      });
      if (response.redirected || response.status === 401 || response.status === 403) stopped = true;
    } catch (error) {
      // A temporary connection failure will be retried at the next heartbeat.
    } finally { pending = false; }
  }
  heartbeat();
  window.setInterval(heartbeat, 30000);
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden) heartbeat();
  });
})();

// Live notifications badge (SSE + 30s fallback poll) on authenticated shell pages.
(() => {
  const badges = document.querySelectorAll('[data-notif-badge]');
  if (!badges.length) return;

  function renderBadges(count) {
    const num = Number(count) || 0;
    const label = num > 99 ? '99+' : String(num);
    badges.forEach((el) => {
      el.textContent = label;
      el.hidden = num <= 0;
    });
  }

  function showToast(data) {
    let stack = document.getElementById('notifToastStack');
    if (!stack) {
      stack = document.createElement('div');
      stack.id = 'notifToastStack';
      stack.className = 'notif-toast-stack';
      document.body.appendChild(stack);
    }

    const link = (typeof data.link === 'string' && data.link.startsWith('/') && !data.link.startsWith('//'))
      ? data.link
      : '/notifications';

    const toast = document.createElement('a');
    toast.className = 'notif-toast';
    toast.href = link;

    const tag = document.createElement('span');
    tag.className = 'notif-toast-type';
    tag.textContent = data.type || 'ALERT';

    const msg = document.createElement('span');
    msg.className = 'notif-toast-msg';
    msg.textContent = data.message || 'New notification';

    toast.appendChild(tag);
    toast.appendChild(msg);
    stack.appendChild(toast);

    window.setTimeout(() => toast.remove(), 5000);
  }

  let stopped = false;
  async function fetchUnreadCount() {
    if (stopped) return;
    try {
      const response = await fetch('/api/notifications/unread-count', {
        credentials: 'same-origin',
        cache: 'no-store'
      });
      if (response.redirected || response.status === 401 || response.status === 403) {
        stopped = true;
        return;
      }
      if (!response.ok) return;
      const data = await response.json();
      renderBadges(data.count);
    } catch (error) {
      // Retry on the next poll cycle.
    }
  }

  fetchUnreadCount();
  window.setInterval(fetchUnreadCount, 30000);

  if (typeof window.EventSource !== 'undefined') {
    const source = new EventSource('/api/notifications/stream');
    window.addEventListener('pagehide', () => source.close());
    source.addEventListener('notification', (event) => {
      try {
        const data = JSON.parse(event.data);
        renderBadges(data.unreadCount);
        showToast(data);
      } catch (error) {
        fetchUnreadCount();
      }
    });
    source.addEventListener('unread-count', (event) => {
      try {
        const data = JSON.parse(event.data);
        renderBadges(data.count);
      } catch (error) {
        fetchUnreadCount();
      }
    });
  }
})();

// Keep the shared Rewards totals current while a page remains open.
(() => {
  const streak = document.querySelector('[data-rewards-streak]');
  const level = document.querySelector('[data-rewards-level]');
  if (!streak || !level) return;
  let pending = false, stopped = false;
  function render(progress) {
    if (![progress.currentStreak, progress.level, progress.totalXp].every(Number.isFinite)) return;
    streak.textContent = `${progress.currentStreak} ${progress.currentStreak === 1 ? 'day' : 'days'}`;
    level.textContent = `Level ${progress.level} - ${progress.totalXp} XP`;
  }
  async function refresh() {
    if (document.hidden || pending || stopped) return;
    pending = true;
    try {
      const response = await fetch('/api/rewards/me', { credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'application/json' } });
      if (response.redirected || response.status === 401 || response.status === 403) { stopped = true; return; }
      if (response.ok) render(await response.json());
    } catch (_) { /* Retain the server-rendered totals until the next refresh. */ }
    finally { pending = false; }
  }
  document.addEventListener('betterme:rewards-updated', event => {
    if (event.detail) render(event.detail); else refresh();
  });
  document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(); });
  window.addEventListener('focus', refresh);
  window.setInterval(refresh, 30000);
})();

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

// Bell inbox, preferences dialog, live alerts and fallback polling.
(() => {
  const $ = id => document.getElementById(id);
  const bell = $('shNotifications');
  if (!bell) return;
  const prefs = $('shNotifPrefs'), list = $('shNotifList');
  const token = document.querySelector('meta[name="csrf-token"]')?.content || document.querySelector('meta[name="_csrf"]')?.content || document.querySelector('form[action$="/logout"] input[name="_csrf"]')?.value;
  const csrfHeader = document.querySelector('meta[name="csrf-header"]')?.content || document.querySelector('meta[name="_csrf_header"]')?.content || 'X-CSRF-TOKEN';
  let page = 0, revision = 0, busyList = false, queuedRefresh = false, lastCount = null, stopped = false, preferencesLoading = false, returnFocus;
  const labels = { GOAL: 'Goals', STREAK: 'Streaks', CHALLENGE: 'Challenges', FRIEND: 'Friends & Social', BOOKING: 'Bookings', SYSTEM: 'System' };
  const icons = { GOAL: 'trophy', STREAK: 'fire', CHALLENGE: 'lightning', FRIEND: 'people', BOOKING: 'camera-video', SYSTEM: 'stars' };
  function el(tag, cls, text) { const n = document.createElement(tag); if (cls) n.className = cls; if (text != null) n.textContent = text; return n; }
  function button(text, action) { const n = el('button', '', text); n.type = 'button'; n.addEventListener('click', action); return n; }
  function status(id, message, failed = false) { const n = $(id); n.textContent = message; n.hidden = !message; n.classList.toggle('is-error', failed); }
  function safeLink(link) { return typeof link === 'string' && link.startsWith('/') && !link.startsWith('//') && !link.includes('\\') ? link : null; }
  async function api(path, options = {}) {
    const headers = { Accept: 'application/json', ...options.headers };
    if (options.method) headers[csrfHeader] = token || '';
    if (options.body) headers['Content-Type'] = 'application/json';
    const response = await fetch('/api/notifications' + path, { credentials: 'same-origin', cache: 'no-store', ...options, headers });
    if (response.redirected || response.status === 401 || response.status === 403) { stopped = true; throw new Error('Please refresh and sign in again to view notifications.'); }
    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.message || data.detail || 'Could not complete this action. Please try again.');
    return data;
  }
  function badges(count) {
    count = Number(count) || 0;
    document.querySelectorAll('[data-notif-badge]').forEach(n => { n.textContent = count > 99 ? '99+' : String(count); n.hidden = count === 0; });
    $('shNotifBell').setAttribute('aria-label', count ? `Notifications, ${count} unread` : 'Notifications');
    $('shNotifReadAll').disabled = count === 0;
    lastCount = count;
  }
  async function action(control, fn, target = 'shNotifStatus') {
    control.disabled = true; status(target, '');
    try { await fn(); } catch (error) { status(target, error.message, true); }
    finally { control.disabled = control.id === 'shNotifReadAll' && lastCount === 0; }
  }
  function row(item) {
    const article = el('article', 'sh-notif-item' + (item.read ? '' : ' is-unread'));
    const icon = el('i', 'bi bi-' + (icons[item.type] || 'bell')); icon.setAttribute('aria-hidden', 'true');
    const body = el('div', 'sh-notif-item-body');
    const meta = el('div', 'sh-notif-meta'); meta.append(el('span', '', labels[item.type] || item.type));
    const time = el('time', '', new Date(item.createdAt).toLocaleString([], { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' })); time.dateTime = item.createdAt; meta.append(time);
    body.append(meta, el('p', '', item.message));
    const actions = el('div', 'sh-notif-item-actions');
    const link = safeLink(item.link);
    if (link) {
      const open = button('Open', () => action(open, async () => { const result = await api('/' + item.id + '/read', { method: 'POST' }); badges(result.count); window.location.assign(link); }));
      actions.append(open);
    }
    if (!item.read) {
      const read = button('Mark read', () => action(read, async () => { const result = await api('/' + item.id + '/read', { method: 'POST' }); badges(result.count); await loadInbox(0); })); actions.append(read);
    }
    body.append(actions); article.append(icon, body); return article;
  }
  async function loadInbox(next = 0) {
    if (busyList && next > 0) return;
    const request = ++revision, filter = $('shNotifFilter').value;
    busyList = true; $('shNotifMore').disabled = true;
    if (next === 0 && !list.children.length) list.append(el('p', 'sh-notif-empty', 'Loading notifications...'));
    try {
      const data = await api('?filter=' + encodeURIComponent(filter) + '&page=' + next);
      if (request !== revision) return;
      if (next === 0) list.replaceChildren();
      data.items.forEach(item => list.append(row(item)));
      if (!list.children.length) list.append(el('p', 'sh-notif-empty', filter === 'ALL' ? "You're all caught up. New alerts will appear here." : 'No notifications match this filter.'));
      page = next; badges(data.unread);
      $('shNotifCount').textContent = `${data.unread} unread / ${data.total} ${filter === 'ALL' ? 'total' : 'matching'}`;
      $('shNotifMore').hidden = !data.hasMore;
    } catch (error) { if (request === revision) { status('shNotifStatus', error.message, true); if (next === 0) { list.replaceChildren(button('Try again', () => loadInbox(0))); } } }
    finally { if (request === revision) { busyList = false; $('shNotifMore').disabled = false; if (queuedRefresh) { queuedRefresh = false; if (bell.open) loadInbox(0); } } }
  }
  function refreshInbox() { if (!bell.open) return; if (busyList) queuedRefresh = true; else loadInbox(0); }
  bell.addEventListener('toggle', () => { $('shNotifBell').setAttribute('aria-expanded', String(bell.open)); if (bell.open) loadInbox(0); });
  document.addEventListener('click', event => { if (!bell.contains(event.target) && !prefs.contains(event.target) && !prefs.open) bell.open = false; });
  document.addEventListener('keydown', event => { if (event.key === 'Escape' && bell.open && !prefs.open) { bell.open = false; $('shNotifBell').focus(); } });
  $('shNotifFilter').addEventListener('change', () => loadInbox(0));
  $('shNotifMore').addEventListener('click', () => loadInbox(page + 1));
  $('shNotifReadAll').addEventListener('click', () => action($('shNotifReadAll'), async () => { const data = await api('/read-all', { method: 'POST' }); badges(data.count); await loadInbox(0); }));
  $('shNotifDigest').addEventListener('click', () => action($('shNotifDigest'), async () => { const result = await api('/digest', { method: 'POST' }); status('shNotifStatus', result.message); }));

  async function openPreferences() {
    returnFocus = document.activeElement;
    if (!prefs.open) prefs.showModal();
    preferencesLoading = true;
    $('shNotifSave').disabled = true;
    $('shNotifEnableAll').disabled = true; $('shNotifMuteEmails').disabled = true;
    $('shNotifPrefRows').replaceChildren(el('p', 'sh-notif-empty', 'Loading your preferences...')); status('shNotifPrefsStatus', '');
    try {
      const data = await api('/preferences');
      const rows = $('shNotifPrefRows'); rows.replaceChildren();
      data.forEach(pref => {
        const group = el('fieldset', 'sh-notif-pref-row');
        group.append(el('legend', '', pref.label), el('p', '', pref.description));
        const switches = el('div', 'sh-notif-switches');
        for (const [key, text, checked] of [['inAppTypes', 'In-app', pref.inAppEnabled], ['emailTypes', 'Email', pref.emailEnabled]]) {
          const label = el('label', 'sh-notif-switch');
          const input = el('input'); input.type = 'checkbox'; input.name = key; input.value = pref.type; input.checked = checked;
          input.setAttribute('aria-label', pref.label + ': ' + text); label.append(input, document.createTextNode(text)); switches.append(label);
        }
        group.append(switches); rows.append(group);
      });
      $('shNotifSave').disabled = false; $('shNotifEnableAll').disabled = false; $('shNotifMuteEmails').disabled = false;
    } catch (error) { status('shNotifPrefsStatus', error.message, true); $('shNotifPrefRows').replaceChildren(button('Try again', openPreferences)); }
    finally { preferencesLoading = false; }
  }
  $('shNotifSettings').addEventListener('click', openPreferences);
  $('shNotifPrefsClose').addEventListener('click', () => prefs.close());
  prefs.addEventListener('close', () => { if (returnFocus?.isConnected) returnFocus.focus(); });
  $('shNotifEnableAll').addEventListener('click', () => prefs.querySelectorAll('input[type="checkbox"]').forEach(n => { n.checked = true; }));
  $('shNotifMuteEmails').addEventListener('click', () => prefs.querySelectorAll('input[name="emailTypes"]').forEach(n => { n.checked = false; }));
  $('shNotifPrefsForm').addEventListener('submit', event => {
    event.preventDefault(); if (preferencesLoading) return;
    action($('shNotifSave'), async () => {
      const form = new FormData($('shNotifPrefsForm'));
      const result = await api('/preferences', { method: 'PUT', body: JSON.stringify({ inAppTypes: form.getAll('inAppTypes'), emailTypes: form.getAll('emailTypes') }) });
      status('shNotifPrefsStatus', result.message);
    }, 'shNotifPrefsStatus');
  });
  function toast(data) {
    let stack = $('notifToastStack');
    if (!stack) { stack = el('div', 'notif-toast-stack'); stack.id = 'notifToastStack'; document.body.append(stack); }
    const n = button('', () => { bell.open = true; $('shNotifBell').focus(); n.remove(); }); n.className = 'notif-toast';
    n.append(el('span', 'notif-toast-type', labels[data.type] || 'Alert'), el('span', 'notif-toast-msg', data.message || 'New notification'));
    stack.append(n); while (stack.children.length > 3) stack.firstElementChild.remove(); setTimeout(() => n.remove(), 5000);
  }
  async function poll() {
    if (stopped || document.hidden) return;
    try { const data = await api('/unread-count'); const changed = lastCount !== data.count; badges(data.count); if (changed) refreshInbox(); } catch (_) { /* Retry on the next poll. */ }
  }
  poll(); setInterval(poll, 30000);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) { poll(); refreshInbox(); } });
  if (window.EventSource) {
    const stream = new EventSource('/api/notifications/stream');
    window.addEventListener('pagehide', () => stream.close());
    stream.addEventListener('notification', event => { try { const data = JSON.parse(event.data); badges(data.unreadCount); toast(data); refreshInbox(); } catch (_) { poll(); } });
    stream.addEventListener('unread-count', event => { try { badges(JSON.parse(event.data).count); refreshInbox(); } catch (_) { poll(); } });
  }
  const query = new URLSearchParams(location.search);
  if (query.get('notifications')) {
    bell.open = true;
    if (query.get('notifications') === 'preferences') openPreferences();
    query.delete('notifications'); history.replaceState(null, '', location.pathname + (query.size ? '?' + query : '') + location.hash);
  }
})();

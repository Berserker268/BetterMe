(() => {
  const $ = id => document.getElementById(id);
  if (!$('home-tasks')) return;
  let pending = false, stopped = false;
  const days = value => `${value} ${value === 1 ? 'day' : 'days'}`;
  function text(id, value) { $(id).textContent = value; }
  function node(tag, cls, value) {
    const n = document.createElement(tag); if (cls) n.className = cls;
    if (value != null) n.textContent = value; return n;
  }
  function icon(name) { const n = node('i', 'bi bi-' + name); n.setAttribute('aria-hidden', 'true'); return n; }
  function empty(container, message, label, link) {
    const p = node('p', 'home-empty', message + ' '), a = node('a', '', label); a.href = link; p.append(a); container.append(p);
  }
  function render(data) {
    text('home-name', data.firstName);
    text('home-xp', data.xp + ' XP'); text('home-level', 'Level ' + data.level);
    text('home-best-streak', days(data.bestStreak)); text('home-badges', data.badges);
    text('home-goal-percent', data.goalProgress + '%');
    $('home-goal-ring').style.setProperty('--p', data.goalProgress + '%');
    $('home-goal-ring').setAttribute('aria-valuenow', data.goalProgress);
    text('home-goal-caption', data.goalCount ? 'Average goal progress' : 'Set your first goal');
    text('home-current-streak', days(data.streak)); text('home-reward-level', 'Level ' + data.level);
    text('home-level-fraction', `${data.levelEarned} / ${data.levelRequired} XP`);
    $('home-level-fill').style.width = data.levelPercent + '%';
    $('home-level-track').setAttribute('aria-valuenow', data.levelPercent);
    text('home-next-level', 'To Level ' + (data.level + 1)); text('home-next-xp', data.nextLevelRemaining + ' XP');
    const tasks = $('home-tasks'); tasks.replaceChildren();
    data.tasks.forEach(task => {
      const a = node('a', 'task' + (task.done ? ' done' : '')); a.href = task.link;
      const name = node('span', 'name'); name.append(node('span', '', task.title), node('small', '', task.label));
      a.append(icon(task.done ? 'check-circle' : 'circle'), name);
      if (task.done) a.append(node('span', 'badge', 'Done')); tasks.append(a);
    });
    const friends = $('home-friends'); friends.replaceChildren();
    if (!data.friends.length) empty(friends, 'No shared updates yet.', 'Find friends on Social', '/social');
    data.friends.forEach(friend => {
      const a = node('a', 'friend'); a.href = '/social';
      const avatar = node('span', 'avatar home-friend-avatar', friend.initials);
      if (friend.photoUrl) { const image = node('img'); image.alt = ''; image.src = friend.photoUrl;
        image.addEventListener('error', () => { avatar.textContent = friend.initials; }, { once: true }); avatar.replaceChildren(image); }
      const body = node('span', 'text'); body.append(node('b', '', friend.name), node('span', 'home-friend-preview', friend.text));
      a.append(avatar, body, node('span', 'muted', friend.time)); friends.append(a);
    });
    const activity = $('home-activities'); activity.replaceChildren();
    if (!data.activities.length) empty(activity, 'Your journey starts here.', 'Check in today', '/rewards');
    data.activities.forEach(item => {
      const a = node('a', 'activity'); a.href = item.link;
      a.append(icon(item.icon), node('span', 'what', item.text), node('span', 'muted', item.time)); activity.append(a);
    });
    document.dispatchEvent(new CustomEvent('betterme:rewards-updated', { detail: { totalXp: data.xp, level: data.level, currentStreak: data.streak } }));
  }
  async function refresh() {
    if (pending || stopped || document.hidden) return;
    pending = true;
    try {
      const response = await fetch('/home/api', { credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'application/json' } });
      if (response.redirected || response.status === 401 || response.status === 403) {
        stopped = true; throw new Error('Sign in again to refresh your dashboard.');
      }
      if (!response.ok) throw new Error('Dashboard updates are paused. Please try refreshing the page.');
      render(await response.json()); $('home-update-status').hidden = true;
    } catch (error) { text('home-update-status', error.message || 'Could not refresh your dashboard.'); $('home-update-status').hidden = false; }
    finally { pending = false; }
  }
  setInterval(refresh, 30000);
  window.addEventListener('focus', refresh);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(); });
})();

(() => {
  'use strict';

  const $ = id => document.getElementById(id);
  if (!$('home-tasks')) return;

  const PET_MINI_SVG = {
    EGG: `<svg viewBox="0 0 80 80" aria-hidden="true"><ellipse cx="40" cy="66" rx="22" ry="5" fill="#2c4a3e"/><path d="M40 14c-14 0-23 18-23 34 0 14 10 22 23 22s23-8 23-22c0-16-9-34-23-34z" fill="#e8955a" stroke="#ffe5ca" stroke-width="1.8" stroke-opacity="0.7"/><path d="M40 38c-4 5-6 9-4 13 1 3 7 3 8 0 2-4 0-8-4-13z" fill="#ffdf9e" opacity="0.8"/></svg>`,
    HATCHLING: `<svg viewBox="0 0 80 80" aria-hidden="true"><path d="M40 24c-2-10-10-15-16-11 1 8 8 13 16 11z" fill="#6ac494"/><path d="M40 24c2-10 9-14 15-10-1 7-7 12-15 10z" fill="#97e3b9"/><ellipse cx="40" cy="48" rx="21" ry="19" fill="#e7b98f" stroke="#fff0e0" stroke-width="1.5"/><ellipse cx="40" cy="54" rx="13" ry="10" fill="#fff5e9" opacity="0.9"/><circle cx="32" cy="44" r="3" fill="#182227"/><circle cx="48" cy="44" r="3" fill="#182227"/></svg>`,
    COMPANION: `<svg viewBox="0 0 80 80" aria-hidden="true"><path d="M22 34l6-18 12 10z" fill="#e38a4f"/><path d="M58 34l-6-18-12 10z" fill="#e38a4f"/><ellipse cx="40" cy="46" rx="21" ry="19" fill="#e38a4f"/><path d="M22 48c6 9 12 13 18 13s12-4 18-13c-6 2-12 3-18 3s-12-1-18-3z" fill="#fff0e0"/><path d="M24 58c8 4 24 4 32 0l-2 5c-9 3-19 3-28 0z" fill="#3a6b60"/><circle cx="33" cy="44" r="3" fill="#182227"/><circle cx="47" cy="44" r="3" fill="#182227"/></svg>`,
    GUARDIAN: `<svg viewBox="0 0 80 80" aria-hidden="true"><circle cx="40" cy="40" r="34" fill="none" stroke="#efb589" stroke-width="1.3" stroke-dasharray="3 4" opacity="0.5"/><path d="M20 34l5-20 14 11z" fill="#e18348"/><path d="M60 34l-5-20-14 11z" fill="#e18348"/><ellipse cx="40" cy="46" rx="21" ry="19" fill="#e18348"/><polygon points="40,30 43,34 40,38 37,34" fill="#82e8c7"/><circle cx="33" cy="45" r="3" fill="#182227"/><circle cx="47" cy="45" r="3" fill="#182227"/></svg>`,
    ASCENDANT: `<svg viewBox="0 0 80 80" aria-hidden="true"><path d="M40 40c-14-10-26-8-34 2 10 4 18 9 24 14z" fill="#e8955a"/><path d="M40 40c14-10 26-8 34 2-10 4-18 9-24 14z" fill="#e8955a"/><ellipse cx="40" cy="44" rx="14" ry="18" fill="#f5c293"/><ellipse cx="40" cy="47" rx="8" ry="10" fill="#fff0dc"/><circle cx="35" cy="39" r="2.2" fill="#182227"/><circle cx="45" cy="39" r="2.2" fill="#182227"/></svg>`
  };

  let pending = false;
  let stopped = false;

  const days = value => `${value} ${value === 1 ? 'day' : 'days'}`;
  function text(id, value) { const el = $(id); if (el) el.textContent = value; }
  function node(tag, cls, value) {
    const n = document.createElement(tag);
    if (cls) n.className = cls;
    if (value != null) n.textContent = value;
    return n;
  }
  function icon(name) {
    const safe = /^[a-z0-9-]+$/.test(name || '') ? name : 'star';
    const n = node('i', 'bi bi-' + safe);
    n.setAttribute('aria-hidden', 'true');
    return n;
  }
  function empty(container, message, label, link) {
    const p = node('p', 'home-empty', message + ' ');
    const a = node('a', '', label);
    a.href = link;
    p.append(a);
    container.append(p);
  }
  function setInlineStatus(id, message, failed = false) {
    const el = $(id);
    if (!el) return;
    if (!message) {
      el.textContent = '';
      el.hidden = true;
      el.classList.remove('is-error', 'is-success');
      return;
    }
    el.textContent = message;
    el.hidden = false;
    el.classList.toggle('is-error', failed);
    el.classList.toggle('is-success', !failed);
  }
  function csrfHeaders() {
    const token = document.querySelector('meta[name="_csrf"]')?.content
      || document.querySelector('meta[name="csrf-token"]')?.content
      || document.querySelector('form[action$="/logout"] input[name="_csrf"]')?.value;
    const header = document.querySelector('meta[name="_csrf_header"]')?.content
      || document.querySelector('meta[name="csrf-header"]')?.content
      || 'X-CSRF-TOKEN';
    return token ? { [header]: token } : {};
  }

  function renderPetEmblem(stage) {
    const emblem = $('home-pet-emblem');
    if (!emblem) return;
    const key = stage && PET_MINI_SVG[stage] ? stage : 'EGG';
    emblem.dataset.stage = key;
    emblem.innerHTML = PET_MINI_SVG[key];
  }

  function renderPartner(partner) {
    const body = $('home-partner-body');
    if (!body || !partner) return;
    body.replaceChildren();

    if (!partner.hasActivePartner) {
      const wrap = node('div', 'home-partner-empty');
      const msg = partner.pendingReceivedInvites > 0
        ? `You have ${partner.pendingReceivedInvites} pending partner invitation(s).`
        : partner.pendingSentInvites > 0
          ? `Waiting for a reply on ${partner.pendingSentInvites} sent invitation(s).`
          : 'No active partner yet. Build a shared daily streak with someone you trust.';
      wrap.append(node('p', 'home-empty', msg));
      const link = node('a', 'home-link-pill', 'Find a partner →');
      link.href = '/rewards#accountability-hub';
      wrap.append(link);
      body.append(wrap);
      return;
    }

    const top = node('div', 'home-partner-top');
    const info = node('div');
    info.append(
      node('strong', '', partner.partnerName),
      node('span', 'muted', `${days(partner.sharedStreak)} shared streak (best ${partner.longestSharedStreak})`)
    );
    const pill = node('span', 'home-pill' + (partner.bothCheckedInToday ? ' is-done' : ''),
      partner.bothCheckedInToday ? 'Both done' : partner.viewerCheckedInToday ? 'Waiting' : 'Active');
    top.append(info, pill);

    const pills = node('div', 'home-partner-pills');
    const youTag = node('span', 'home-check-tag' + (partner.viewerCheckedInToday ? ' is-done' : ''));
    youTag.append(icon(partner.viewerCheckedInToday ? 'check-circle-fill' : 'clock'),
      document.createTextNode(' ' + (partner.viewerCheckedInToday ? 'You checked in' : 'You: pending')));
    const pTag = node('span', 'home-check-tag' + (partner.partnerCheckedInToday ? ' is-done' : ''));
    pTag.append(icon(partner.partnerCheckedInToday ? 'check-circle-fill' : 'clock'),
      document.createTextNode(' ' + (partner.partnerCheckedInToday ? 'Partner checked in' : 'Partner: pending')));
    pills.append(youTag, pTag);

    const footer = node('div', 'home-card-footer');
    const hist = node('a', 'muted', 'View history');
    hist.href = '/rewards#accountability-hub';
    const btn = node('button', 'home-action-btn', partner.viewerCheckedInToday ? 'Checked in together' : 'Shared check-in');
    btn.type = 'button';
    btn.id = 'home-partner-checkin-btn';
    btn.dataset.partnershipId = String(partner.partnershipId);
    btn.disabled = Boolean(partner.viewerCheckedInToday);
    btn.addEventListener('click', () => handleSharedCheckIn(btn, partner.partnershipId));
    footer.append(hist, btn);

    body.append(top, pills, footer);
  }

  function render(data) {
    text('home-name', data.firstName);
    text('home-xp', data.xp + ' XP');
    text('home-level', 'Level ' + data.level);
    text('home-best-streak', days(data.bestStreak));
    text('home-badges', data.badges);
    text('home-goal-percent', data.goalProgress + '%');
    $('home-goal-ring').style.setProperty('--p', data.goalProgress + '%');
    $('home-goal-ring').setAttribute('aria-valuenow', data.goalProgress);
    text('home-goal-caption', data.goalCount ? `${data.completedGoalCount || 0} of ${data.goalCount} goals completed` : 'Set your first goal');
    text('home-current-streak', days(data.streak));
    text('home-reward-level', 'Level ' + data.level);
    text('home-level-fraction', `${data.levelEarned} / ${data.levelRequired} XP`);
    $('home-level-fill').style.width = data.levelPercent + '%';
    $('home-level-track').setAttribute('aria-valuenow', data.levelPercent);
    text('home-next-level', 'To Level ' + (data.level + 1));
    text('home-next-xp', data.nextLevelRemaining + ' XP');

    const checkBtn = $('home-daily-checkin-btn');
    if (checkBtn) {
      checkBtn.disabled = Boolean(data.checkedInToday);
      checkBtn.textContent = data.checkedInToday ? 'Checked in today' : 'Check in (+5 XP)';
    }

    const badgeStrip = $('home-recent-badges');
    if (badgeStrip && Array.isArray(data.recentBadges)) {
      badgeStrip.replaceChildren();
      if (!data.recentBadges.length) {
        badgeStrip.append(node('span', 'muted', 'Earn badges by staying consistent.'));
      } else {
        data.recentBadges.forEach(b => {
          const chip = node('span', 'home-chip');
          const iconName = (b.icon || '').replace(/^bi-/, '');
          chip.append(icon(iconName), document.createTextNode(' ' + b.name));
          badgeStrip.append(chip);
        });
      }
    }

    if (data.betterThanYesterday) {
      const bty = data.betterThanYesterday;
      text('home-bty-score', `${bty.todayScore} / 100`);
      const btyPill = $('home-bty-delta');
      if (btyPill) {
        btyPill.textContent = bty.delta > 0 ? `+${bty.delta} vs yesterday` : bty.delta === 0 ? 'Even' : `${bty.delta} vs yesterday`;
        btyPill.classList.toggle('is-done', bty.delta > 0);
      }
      text('home-bty-summary', bty.summary);
    }

    if (data.pet) {
      renderPetEmblem(data.pet.stage);
      text('home-pet-name', data.pet.name);
      text('home-pet-mood', data.pet.moodLabel);
      text('home-pet-stage', data.pet.stageTitle);
      $('home-pet-fill').style.width = data.pet.progressPercent + '%';
      $('home-pet-track').setAttribute('aria-valuenow', data.pet.progressPercent);
      text('home-pet-next', data.pet.maxStage ? 'Final evolution reached' : `${data.pet.progressPercent}% toward ${data.pet.nextStageTitle}`);
      text('home-pet-care', `Health ${data.pet.health}% · ${data.pet.interactedToday ? 'Visited today' : 'Ready for a daily greeting'}`);
    }

    if (data.partner) {
      renderPartner(data.partner);
    }

    if (data.journal) {
      text('home-journal-status', data.journal.writtenToday ? 'Written today' : 'Not written yet');
      text('home-journal-count', `${data.journal.totalEntries} total (private)`);
    }
    if (data.fitness) {
      const n = data.fitness.workoutsLast7Days;
      text('home-fitness-count', `${n} ${n === 1 ? 'workout' : 'workouts'}`);
      text('home-fitness-meta', `${data.fitness.minutesLast7Days} min · last 7 days`);
    }
    text('home-prayers-today', `${data.prayersLoggedToday || 0} logged`);
    text('home-unread-notifs', `${data.unreadNotifications || 0} unread`);

    const tasks = $('home-tasks');
    tasks.replaceChildren();
    data.tasks.forEach(task => {
      const a = node('a', 'task' + (task.done ? ' done' : ''));
      a.href = task.link;
      const name = node('span', 'name');
      name.append(node('span', '', task.title), node('small', '', task.label));
      a.append(icon(task.done ? 'check-circle' : 'circle'), name);
      if (task.done) a.append(node('span', 'badge', 'Done'));
      tasks.append(a);
    });

    const priorityBox = $('home-priority-goals');
    if (priorityBox && Array.isArray(data.priorityGoals)) {
      priorityBox.replaceChildren();
      if (!data.priorityGoals.length) {
        empty(priorityBox, 'No active goals yet.', 'Create your first goal', '/goals');
      } else {
        data.priorityGoals.forEach(g => {
          const a = node('a', 'home-goal-row');
          a.href = '/goals';
          const top = node('div', 'home-goal-top');
          top.append(node('strong', '', g.title), node('span', 'home-goal-due' + (g.overdue ? ' is-overdue' : ''), g.dueLabel));
          const wrap = node('div', 'home-goal-bar-wrap');
          const bar = node('div', 'bar');
          const fill = node('span');
          fill.style.width = `${g.progress}%`;
          bar.append(fill);
          wrap.append(bar, node('span', 'muted', `${g.progress}%`));
          a.append(top, wrap);
          priorityBox.append(a);
        });
      }
    }

    const friends = $('home-friends');
    friends.replaceChildren();
    if (!data.friends.length) empty(friends, 'No shared updates yet.', 'Find friends on Social', '/social');
    data.friends.forEach(friend => {
      const a = node('a', 'friend');
      a.href = '/social';
      const avatar = node('span', 'avatar home-friend-avatar', friend.initials);
      if (friend.photoUrl) {
        const image = node('img');
        image.alt = '';
        image.src = friend.photoUrl;
        image.addEventListener('error', () => { avatar.textContent = friend.initials; }, { once: true });
        avatar.replaceChildren(image);
      }
      const body = node('span', 'text');
      body.append(node('b', '', friend.name), node('span', 'home-friend-preview', friend.text));
      a.append(avatar, body, node('span', 'muted', friend.time));
      friends.append(a);
    });

    const activity = $('home-activities');
    activity.replaceChildren();
    if (!data.activities.length) empty(activity, 'Your journey starts here.', 'Check in today', '/rewards');
    data.activities.forEach(item => {
      const a = node('a', 'activity');
      a.href = item.link;
      a.append(icon(item.icon), node('span', 'what', item.text), node('span', 'muted', item.time));
      activity.append(a);
    });

    document.dispatchEvent(new CustomEvent('betterme:rewards-updated', {
      detail: { totalXp: data.xp, level: data.level, currentStreak: data.streak }
    }));
  }

  async function handlePersonalCheckIn(button) {
    button.disabled = true;
    setInlineStatus('home-checkin-status', 'Recording check-in...');
    try {
      const response = await fetch('/api/rewards/check-in', {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: csrfHeaders()
      });
      if (response.redirected || response.status === 401) throw new Error('Please sign in again to check in.');
      if (!response.ok) {
        const err = await response.json().catch(() => null);
        throw new Error(err?.message || 'Could not record check-in.');
      }
      setInlineStatus('home-checkin-status', 'Daily check-in recorded! +5 XP earned.');
      await refresh(true);
    } catch (error) {
      setInlineStatus('home-checkin-status', error.message, true);
      button.disabled = false;
    }
  }

  async function handleSharedCheckIn(button, partnershipId) {
    button.disabled = true;
    setInlineStatus('home-partner-status', 'Recording shared check-in...');
    try {
      const response = await fetch(`/api/rewards/partnerships/${partnershipId}/check-in`, {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { Accept: 'application/json', ...csrfHeaders() }
      });
      if (response.redirected || response.status === 401) throw new Error('Please sign in again to check in.');
      const payload = await response.json().catch(() => null);
      if (!response.ok) {
        if (response.status === 409) {
          setInlineStatus('home-partner-status', payload?.message || 'Already checked in today.');
          await refresh(true);
          return;
        }
        throw new Error(payload?.message || 'Could not record shared check-in.');
      }
      setInlineStatus(
        'home-partner-status',
        payload?.bothCheckedIn
          ? `Both checked in! Shared streak: ${days(payload.currentStreak)}.`
          : 'Checked in for today! Waiting on your partner.'
      );
      await refresh(true);
    } catch (error) {
      setInlineStatus('home-partner-status', error.message, true);
      button.disabled = false;
    }
  }

  async function refresh(force = false) {
    if (pending || stopped || (!force && document.hidden)) return;
    pending = true;
    try {
      const response = await fetch('/home/api', {
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { Accept: 'application/json' }
      });
      if (response.redirected || response.status === 401 || response.status === 403) {
        stopped = true;
        throw new Error('Sign in again to refresh your dashboard.');
      }
      if (!response.ok) throw new Error('Dashboard updates are paused. Please try refreshing the page.');
      render(await response.json());
      $('home-update-status').hidden = true;
    } catch (error) {
      text('home-update-status', error.message || 'Could not refresh your dashboard.');
      $('home-update-status').hidden = false;
    } finally {
      pending = false;
    }
  }

  // Hydrate initial server-rendered mini pet emblem & bind action buttons.
  const emblem = $('home-pet-emblem');
  if (emblem) renderPetEmblem(emblem.dataset.stage);

  const personalBtn = $('home-daily-checkin-btn');
  if (personalBtn) personalBtn.addEventListener('click', () => handlePersonalCheckIn(personalBtn));

  const partnerBtn = $('home-partner-checkin-btn');
  if (partnerBtn) {
    const pid = partnerBtn.dataset.partnershipId;
    if (pid) partnerBtn.addEventListener('click', () => handleSharedCheckIn(partnerBtn, pid));
  }

  setInterval(() => refresh(false), 30000);
  window.addEventListener('focus', () => refresh(false));
  document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(false); });
})();

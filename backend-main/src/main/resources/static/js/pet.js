(() => {
  'use strict';

  const STAGE_SVG = {
    EGG: `<svg viewBox="0 0 240 240" class="pet-svg" aria-hidden="true">
      <defs>
        <radialGradient id="eggGlow" cx="50%" cy="55%" r="50%">
          <stop offset="0%" stop-color="#f29f67" stop-opacity="0.45"/>
          <stop offset="60%" stop-color="#5d9e89" stop-opacity="0.14"/>
          <stop offset="100%" stop-color="#0d1215" stop-opacity="0"/>
        </radialGradient>
        <linearGradient id="eggShell" x1="25%" y1="10%" x2="80%" y2="95%">
          <stop offset="0%" stop-color="#fff0dc"/>
          <stop offset="48%" stop-color="#e8955a"/>
          <stop offset="100%" stop-color="#7c4226"/>
        </linearGradient>
      </defs>
      <circle cx="120" cy="122" r="96" fill="url(#eggGlow)"/>
      <!-- Ghibli mossy nest & warm embers -->
      <ellipse cx="120" cy="192" rx="68" ry="16" fill="#1b2d26" stroke="#456b5a" stroke-width="1.5"/>
      <path d="M62 190c14-12 36-8 58-8s44-4 58 8c-18 8-98 8-116 0z" fill="#2c4a3e"/>
      <circle cx="72" cy="96" r="2.5" fill="#ffd9a8" opacity="0.8"/>
      <circle cx="168" cy="84" r="3" fill="#ffd9a8" opacity="0.7"/>
      <circle cx="154" cy="150" r="2" fill="#9de3be" opacity="0.7"/>
      <g class="pet-float">
        <path d="M120 46c-36 0-58 46-58 88 0 36 26 56 58 56s58-20 58-56c0-42-22-88-58-88z" fill="url(#eggShell)" stroke="#ffe5ca" stroke-width="2" stroke-opacity="0.65"/>
        <!-- Calcifer-like inner flame crest -->
        <path d="M120 112c-10 12-16 22-12 32 3 8 21 8 24 0 4-10-2-20-12-32z" fill="#ffdf9e" opacity="0.75"/>
        <path d="M84 116l17-12 16 14 17-17 19 14" fill="none" stroke="#241c1a" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" opacity="0.48"/>
        <ellipse cx="100" cy="86" rx="11" ry="20" fill="#fff7ec" opacity="0.32" transform="rotate(-18 100 86)"/>
      </g>
    </svg>`,
    HATCHLING: `<svg viewBox="0 0 240 240" class="pet-svg" aria-hidden="true">
      <defs>
        <radialGradient id="sproutGlow" cx="50%" cy="55%" r="52%">
          <stop offset="0%" stop-color="#87dfb2" stop-opacity="0.36"/>
          <stop offset="62%" stop-color="#e8955a" stop-opacity="0.16"/>
          <stop offset="100%" stop-color="#0d1215" stop-opacity="0"/>
        </radialGradient>
        <linearGradient id="sproutBody" x1="20%" y1="10%" x2="85%" y2="95%">
          <stop offset="0%" stop-color="#fff0e0"/>
          <stop offset="65%" stop-color="#e7b98f"/>
          <stop offset="100%" stop-color="#ba784d"/>
        </linearGradient>
      </defs>
      <circle cx="120" cy="122" r="98" fill="url(#sproutGlow)"/>
      <ellipse cx="120" cy="194" rx="56" ry="11" fill="#080d10" opacity="0.58"/>
      <!-- Tiny soot-sprite pebbles -->
      <circle cx="58" cy="176" r="8" fill="#1b2226" stroke="#45565e" stroke-width="1"/>
      <circle cx="55.5" cy="174.5" r="1.6" fill="#fff"/><circle cx="60.5" cy="174.5" r="1.6" fill="#fff"/>
      <circle cx="182" cy="172" r="6.5" fill="#1b2226" stroke="#45565e" stroke-width="1"/>
      <circle cx="180" cy="171" r="1.3" fill="#fff"/><circle cx="184" cy="171" r="1.3" fill="#fff"/>
      <g class="pet-float">
        <!-- Ghibli forest leaf umbrella/crown -->
        <path d="M120 74c-6-26-26-38-44-30 3 20 21 34 44 30z" fill="#6ac494"/>
        <path d="M120 74c6-24 24-36 42-28-3 18-19 32-42 28z" fill="#97e3b9"/>
        <path d="M120 74v-16" stroke="#3f8761" stroke-width="3" stroke-linecap="round"/>
        <!-- Spirit body -->
        <ellipse cx="120" cy="134" rx="54" ry="50" fill="url(#sproutBody)" stroke="#fff0e0" stroke-width="2" stroke-opacity="0.55"/>
        <!-- Totoro-inspired belly crescent -->
        <ellipse cx="120" cy="152" rx="34" ry="26" fill="#fff5e9" opacity="0.88"/>
        <path d="M104 146l6-5 6 5M124 146l6-5 6 5" fill="none" stroke="#9e6d4b" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" opacity="0.65"/>
        <circle cx="99" cy="122" r="8" fill="#182227"/>
        <circle cx="141" cy="122" r="8" fill="#182227"/>
        <circle cx="96.5" cy="119" r="2.6" fill="#fff"/>
        <circle cx="138.5" cy="119" r="2.6" fill="#fff"/>
        <path d="M111 132c5 5 13 5 18 0" fill="none" stroke="#182227" stroke-width="2.8" stroke-linecap="round"/>
        <ellipse cx="83" cy="132" rx="7" ry="4" fill="#e57f65" opacity="0.5"/>
        <ellipse cx="157" cy="132" rx="7" ry="4" fill="#e57f65" opacity="0.5"/>
      </g>
    </svg>`,
    COMPANION: `<svg viewBox="0 0 240 240" class="pet-svg" aria-hidden="true">
      <defs>
        <radialGradient id="kitGlow" cx="50%" cy="55%" r="54%">
          <stop offset="0%" stop-color="#e8955a" stop-opacity="0.38"/>
          <stop offset="100%" stop-color="#0d1215" stop-opacity="0"/>
        </radialGradient>
        <linearGradient id="kitFur" x1="20%" y1="10%" x2="85%" y2="95%">
          <stop offset="0%" stop-color="#fbd2aa"/>
          <stop offset="60%" stop-color="#e38a4f"/>
          <stop offset="100%" stop-color="#9e4d26"/>
        </linearGradient>
      </defs>
      <circle cx="120" cy="122" r="100" fill="url(#kitGlow)"/>
      <ellipse cx="120" cy="194" rx="60" ry="12" fill="#080d10" opacity="0.58"/>
      <g class="pet-float">
        <!-- Warm flame-tipped tail -->
        <path d="M158 160c28 2 44-22 32-44-14 6-26 16-34 30z" fill="#e8955a"/>
        <path d="M180 132c7-5 10-12 6-18-6 2-11 8-13 14z" fill="#fff0dc"/>
        <!-- Ears -->
        <path d="M68 100l13-46 34 28z" fill="url(#kitFur)"/>
        <path d="M172 100l-13-46-34 28z" fill="url(#kitFur)"/>
        <path d="M78 92l6-25 20 16z" fill="#fff2e4" opacity="0.85"/>
        <path d="M162 92l-6-25-20 16z" fill="#fff2e4" opacity="0.85"/>
        <!-- Head & cheeks -->
        <ellipse cx="120" cy="130" rx="56" ry="50" fill="url(#kitFur)"/>
        <path d="M68 134c16 24 34 36 52 36s36-12 52-36c-16 6-32 9-52 9s-36-3-52-9z" fill="#fff0e0"/>
        <!-- One Piece / Scout adventure scarf -->
        <path d="M78 168c18 10 66 10 84 0l-6 14c-22 8-50 8-72 0z" fill="#3a6b60" stroke="#7ec7b4" stroke-width="1.5"/>
        <path d="M138 176l16 14-12 6-10-14z" fill="#2e564d"/>
        <circle cx="98" cy="124" r="8" fill="#182227"/>
        <circle cx="142" cy="124" r="8" fill="#182227"/>
        <circle cx="95.5" cy="121" r="2.7" fill="#fff"/>
        <circle cx="139.5" cy="121" r="2.7" fill="#fff"/>
        <polygon points="114,136 126,136 120,144" fill="#1c2529"/>
        <path d="M110 148c4 5 16 5 20 0" fill="none" stroke="#1c2529" stroke-width="2.6" stroke-linecap="round"/>
      </g>
    </svg>`,
    GUARDIAN: `<svg viewBox="0 0 240 240" class="pet-svg" aria-hidden="true">
      <defs>
        <radialGradient id="foxGlow" cx="50%" cy="50%" r="54%">
          <stop offset="0%" stop-color="#f3b683" stop-opacity="0.42"/>
          <stop offset="65%" stop-color="#5da7a3" stop-opacity="0.16"/>
          <stop offset="100%" stop-color="#0d1215" stop-opacity="0"/>
        </radialGradient>
        <linearGradient id="foxBody" x1="20%" y1="10%" x2="85%" y2="90%">
          <stop offset="0%" stop-color="#fbd2aa"/>
          <stop offset="55%" stop-color="#e18348"/>
          <stop offset="100%" stop-color="#9e4923"/>
        </linearGradient>
      </defs>
      <circle cx="120" cy="120" r="104" fill="url(#foxGlow)"/>
      <circle cx="120" cy="118" r="84" fill="none" stroke="#efb589" stroke-width="1.4" stroke-dasharray="5 7" opacity="0.45"/>
      <ellipse cx="120" cy="196" rx="64" ry="12" fill="#080d10" opacity="0.6"/>
      <g class="pet-float">
        <!-- Floating Ghibli spirit lantern -->
        <line x1="44" y1="86" x2="44" y2="104" stroke="#efb589" stroke-width="2"/>
        <rect x="35" y="104" width="18" height="24" rx="5" fill="#ffd99a" stroke="#e8955a" stroke-width="2"/>
        <circle cx="44" cy="116" r="16" fill="#ffd99a" opacity="0.22"/>
        <!-- Sweeping tails -->
        <path d="M162 168c34 4 48-26 38-54-18 8-32 24-40 40z" fill="#e8955a"/>
        <path d="M192 128c8-6 12-16 6-24-8 2-14 10-16 18z" fill="#fff2e2"/>
        <!-- Tall guardian ears -->
        <path d="M64 96l11-52 37 30z" fill="url(#foxBody)"/>
        <path d="M176 96l-11-52-37 30z" fill="url(#foxBody)"/>
        <path d="M74 88l6-28 21 17z" fill="#fff2e2" opacity="0.85"/>
        <path d="M166 88l-6-28-21 17z" fill="#fff2e2" opacity="0.85"/>
        <!-- Body & Survey-inspired emerald cloak collar -->
        <path d="M120 74c-36 0-58 28-58 60 0 30 24 52 58 52s58-22 58-52c0-32-22-60-58-60z" fill="url(#foxBody)"/>
        <path d="M66 134c18 26 36 42 54 42s36-16 54-42c-16 7-34 11-54 11s-38-4-54-11z" fill="#fff2e2"/>
        <path d="M84 176c24 10 48 10 72 0l6 14c-28 9-56 9-84 0z" fill="#2c5346" stroke="#8ad8b8" stroke-width="1.5"/>
        <!-- Forehead spirit gem -->
        <polygon points="120,90 126,99 120,108 114,99" fill="#82e8c7" stroke="#fff" stroke-width="1"/>
        <circle cx="96" cy="126" r="8" fill="#182227"/>
        <circle cx="144" cy="126" r="8" fill="#182227"/>
        <circle cx="93.5" cy="123" r="2.8" fill="#fff"/>
        <circle cx="141.5" cy="123" r="2.8" fill="#fff"/>
        <polygon points="113,140 127,140 120,148" fill="#182227"/>
        <path d="M108 152c6 5 18 5 24 0" fill="none" stroke="#182227" stroke-width="2.6" stroke-linecap="round"/>
      </g>
    </svg>`,
    ASCENDANT: `<svg viewBox="0 0 240 240" class="pet-svg" aria-hidden="true">
      <defs>
        <radialGradient id="phoenixGlow" cx="50%" cy="50%" r="55%">
          <stop offset="0%" stop-color="#ffe0ab" stop-opacity="0.52"/>
          <stop offset="55%" stop-color="#e8955a" stop-opacity="0.25"/>
          <stop offset="100%" stop-color="#0d1215" stop-opacity="0"/>
        </radialGradient>
        <linearGradient id="phoenixWing" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stop-color="#ffe8c2"/>
          <stop offset="50%" stop-color="#e8955a"/>
          <stop offset="100%" stop-color="#9e431f"/>
        </linearGradient>
      </defs>
      <circle cx="120" cy="118" r="106" fill="url(#phoenixGlow)"/>
      <circle cx="120" cy="116" r="88" fill="none" stroke="#ffd8a8" stroke-width="1.5" opacity="0.5"/>
      <circle cx="120" cy="116" r="74" fill="none" stroke="#e8955a" stroke-width="1.2" stroke-dasharray="4 6" opacity="0.55"/>
      <!-- Starlight motes -->
      <circle cx="48" cy="64" r="2.5" fill="#ffe6bf"/><circle cx="192" cy="70" r="3" fill="#ffe6bf"/>
      <circle cx="64" cy="166" r="2" fill="#9de3be"/><circle cx="182" cy="162" r="2.5" fill="#ffe6bf"/>
      <ellipse cx="120" cy="196" rx="56" ry="10" fill="#080d10" opacity="0.55"/>
      <g class="pet-float">
        <!-- Layered Wings of Dawn -->
        <path d="M120 116c-38-28-76-22-96 6 28 8 50 24 68 40z" fill="url(#phoenixWing)"/>
        <path d="M120 116c38-28 76-22 96 6-28 8-50 24-68 40z" fill="url(#phoenixWing)"/>
        <path d="M120 124c-26-16-54-10-68 10 20 5 36 16 48 26z" fill="#ffe2b8" opacity="0.65"/>
        <path d="M120 124c26-16 54-10 68 10-20 5-36 16-48 26z" fill="#ffe2b8" opacity="0.65"/>
        <path d="M108 162l-12 34 24-18 24 18-12-34z" fill="#e8955a"/>
        <!-- Crown plumes -->
        <path d="M120 50c-6-14 8-24 16-14-4 9-2 16 2 22-7 0-14-3-18-8z" fill="#ffe8c2"/>
        <path d="M106 58c-9-11 0-22 9-15-2 7 0 13 5 18z" fill="#f3b683"/>
        <ellipse cx="120" cy="122" rx="36" ry="46" fill="url(#phoenixWing)"/>
        <ellipse cx="120" cy="132" rx="22" ry="28" fill="#fff4e4" opacity="0.92"/>
        <circle cx="107" cy="108" r="5.5" fill="#182227"/>
        <circle cx="133" cy="108" r="5.5" fill="#182227"/>
        <circle cx="105" cy="105.5" r="2" fill="#fff"/>
        <circle cx="131" cy="105.5" r="2" fill="#fff"/>
        <polygon points="114,117 126,117 120,127" fill="#f8d49a" stroke="#8b4f2e" stroke-width="1"/>
      </g>
    </svg>`
  };

  function getCsrfHeaders() {
    const token = document.querySelector('meta[name="_csrf"]')?.content
      || document.querySelector('meta[name="csrf-token"]')?.content
      || document.querySelector('form[action$="/logout"] input[name="_csrf"]')?.value;
    const header = document.querySelector('meta[name="_csrf_header"]')?.content
      || document.querySelector('meta[name="csrf-header"]')?.content
      || 'X-CSRF-TOKEN';
    return token ? { [header]: token } : {};
  }

  function setStatus(id, message, variant = 'info') {
    const el = document.getElementById(id);
    if (!el) return;
    if (!message) {
      el.textContent = '';
      el.hidden = true;
      el.className = 'pet-status';
      el.setAttribute('role', 'status');
      return;
    }
    el.textContent = message;
    el.hidden = false;
    el.className = `pet-status is-${variant}`;
    el.setAttribute('role', variant === 'error' ? 'alert' : 'status');
  }

  async function api(path, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const mutating = method !== 'GET' && method !== 'HEAD';
    const headers = {
      Accept: 'application/json',
      ...(mutating ? getCsrfHeaders() : {}),
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...options.headers
    };
    const response = await fetch('/api/pet' + path, {
      credentials: 'same-origin',
      cache: 'no-store',
      ...options,
      method,
      headers
    });
    if (response.redirected) {
      throw new Error('Your session expired. Please sign in again.');
    }
    const contentType = response.headers.get('content-type') || '';
    const payload = contentType.includes('application/json')
      ? await response.json().catch(() => null)
      : null;
    if (!response.ok) {
      const err = new Error(payload?.message || 'Could not update your companion. Please try again.');
      err.status = response.status;
      throw err;
    }
    if (!payload) {
      throw new Error('Unexpected response from server.');
    }
    return payload;
  }

  function render(pet) {
    if (!pet) return;
    const frame = document.getElementById('petArtFrame');
    frame.dataset.stage = pet.stage;
    frame.dataset.mood = pet.mood;
    frame.setAttribute('aria-label', `${pet.name}, a ${pet.stageTitle}`);
    frame.innerHTML = STAGE_SVG[pet.stage] || STAGE_SVG.EGG;

    document.getElementById('petHeadingName').textContent = pet.name;
    document.getElementById('petStageTitle').textContent = pet.name;
    document.getElementById('petStagePill').textContent = pet.stageTitle;
    const moodPill = document.getElementById('petMoodPill');
    moodPill.textContent = pet.moodLabel;
    moodPill.dataset.mood = pet.mood;
    document.getElementById('petTagline').textContent = pet.stageTagline;
    document.getElementById('petMoodMessage').textContent = pet.moodMessage;

    const health = Number.isFinite(pet.health) ? pet.health : 100;
    const healthPct = document.getElementById('petHealthPercent');
    const healthFill = document.getElementById('petHealthFill');
    const healthTrack = document.getElementById('petHealthTrack');
    if (healthPct && healthFill && healthTrack) {
      healthPct.textContent = `${health}%`;
      healthFill.style.width = `${health}%`;
      healthTrack.setAttribute('aria-valuenow', String(health));
    }

    document.getElementById('petNextLabel').textContent = pet.maxStage
      ? 'Final evolution reached'
      : `Next: ${pet.nextStageTitle}`;
    document.getElementById('petProgressPercent').textContent = `${pet.stageProgressPercent}%`;
    document.getElementById('petProgressFill').style.width = `${pet.stageProgressPercent}%`;
    document.getElementById('petProgressTrack').setAttribute('aria-valuenow', String(pet.stageProgressPercent));
    document.getElementById('petXpDetail').textContent = pet.maxStage
      ? `${pet.currentXp} total XP earned`
      : `${pet.stageXpEarned} / ${pet.stageXpRequired} XP in this stage (${pet.currentXp} / ${pet.nextStageMinXp} total XP)`;

    document.querySelectorAll('.pet-interact-btn').forEach(btn => {
      btn.disabled = Boolean(pet.interactedToday);
    });
    document.getElementById('petInteractStatus').textContent = pet.interactedToday
      ? `You already spent time with ${pet.name} today. Come back tomorrow!`
      : 'Choose one interaction for today.';

    const input = document.getElementById('petNameInput');
    if (document.activeElement !== input) {
      input.value = pet.name;
    }

    document.getElementById('petStatXp').textContent = String(pet.currentXp);
    document.getElementById('petStatLevel').textContent = String(pet.level);
    document.getElementById('petStatStreak').textContent = `${pet.currentStreak} ${pet.currentStreak === 1 ? 'day' : 'days'}`;
    document.getElementById('petStatGoals').textContent = String(pet.completedGoals);
    document.getElementById('petStatJournals').textContent = String(pet.journalEntries);
    document.getElementById('petStatInteractions').textContent = String(pet.totalInteractions);

    const list = document.getElementById('petMilestones');
    list.replaceChildren();
    (pet.milestones || []).forEach(m => {
      const li = document.createElement('li');
      li.className = 'pet-milestone' + (m.current ? ' is-current' : m.reached ? ' is-reached' : '');
      const xp = document.createElement('span');
      xp.className = 'pet-milestone-xp';
      xp.textContent = `${m.minXp} XP`;
      const title = document.createElement('strong');
      title.textContent = m.title;
      const desc = document.createElement('p');
      desc.textContent = m.tagline;
      const state = document.createElement('span');
      state.className = 'pet-milestone-state';
      state.textContent = m.current ? 'Current stage' : m.reached ? 'Unlocked' : 'Locked';
      li.append(xp, title, desc, state);
      list.appendChild(li);
    });
  }

  function bindInteractions() {
    document.querySelectorAll('.pet-interact-btn').forEach(btn => {
      btn.addEventListener('click', async () => {
        const type = btn.dataset.interaction;
        document.querySelectorAll('.pet-interact-btn').forEach(b => { b.disabled = true; });
        setStatus('petNotice', 'Spending a moment with your companion...', 'loading');
        try {
          const updated = await api('/interact', {
            method: 'POST',
            body: JSON.stringify({ type })
          });
          render(updated);
          setStatus('petNotice', updated.message || 'Interaction recorded for today.', 'success');
        } catch (error) {
          setStatus('petNotice', error.message, 'error');
          if (error.status === 409) {
            api('').then(render).catch(() => {});
          } else {
            document.querySelectorAll('.pet-interact-btn').forEach(b => { b.disabled = false; });
          }
        }
      });
    });
  }

  function bindRename() {
    const form = document.getElementById('petRenameForm');
    const input = document.getElementById('petNameInput');
    const btn = document.getElementById('petRenameBtn');

    form.addEventListener('submit', async event => {
      event.preventDefault();
      const name = input.value.trim().replace(/\s+/g, ' ');
      if (!name || name.length > 30) {
        input.setAttribute('aria-invalid', 'true');
        setStatus('petRenameStatus', 'Companion name must be between 1 and 30 characters.', 'error');
        input.focus();
        return;
      }
      input.removeAttribute('aria-invalid');
      btn.disabled = true;
      setStatus('petRenameStatus', 'Saving name...', 'loading');
      try {
        const updated = await api('/name', {
          method: 'PUT',
          body: JSON.stringify({ name })
        });
        render(updated);
        setStatus('petRenameStatus', updated.message || 'Companion name saved.', 'success');
      } catch (error) {
        setStatus('petRenameStatus', error.message, 'error');
      } finally {
        btn.disabled = false;
      }
    });

    input.addEventListener('input', () => input.removeAttribute('aria-invalid'));
  }

  if (window.__INITIAL_PET__) {
    render(window.__INITIAL_PET__);
  } else {
    api('').then(render).catch(err => setStatus('petNotice', err.message, 'error'));
  }
  bindInteractions();
  bindRename();
})();

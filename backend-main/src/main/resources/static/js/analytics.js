(() => {
  'use strict';
  const $ = (id) => document.getElementById(id);
  if (!$('anCards')) return;
  const chartDetails = $('profile-chart-details');
  const csrfToken = document.querySelector('meta[name="csrf-token"]')?.content;
  const csrfHeader = document.querySelector('meta[name="csrf-header"]')?.content;
  const tz = (() => { try { return Intl.DateTimeFormat().resolvedOptions().timeZone || ''; } catch (e) { return ''; } })();
  const COLORS = { goals: '#cf9d7b', focus: '#8fb3c9', workouts: '#9bc4a6', prayers: '#d9c48a', challenges: '#c79bd1' };
  const UP = '#6b8a7c', DOWN = '#b8764f', MUTED = '#4a5a60';
  const STATUS_COLORS = { COMPLETED: '#6b8a7c', IN_PROGRESS: '#cf9d7b', NOT_STARTED: '#626969' };
  const STATUS_LABELS = { COMPLETED: 'Completed', IN_PROGRESS: 'In progress', NOT_STARTED: 'Not started' };

  const state = { overview: null, metric: null, range: 30, charts: {} };

  // ---------- helpers (all text goes through textContent, never innerHTML) ----------
  function el(tag, cls, text) {
    const n = document.createElement(tag);
    if (cls) n.className = cls;
    if (text !== undefined && text !== null) n.textContent = text;
    return n;
  }
  const num = (v) => (v === null || v === undefined ? '-' : Number.isInteger(v) ? String(v) : v.toFixed(1));
  const signed = (v) => (v > 0 ? '+' : '') + num(v);
  const shortDate = (iso) => new Date(iso + 'T00:00:00').toLocaleDateString(undefined, { day: 'numeric', month: 'short' });
  const withUnit = (card, v) => (v === null || v === undefined ? '-' : card.level ? num(v) + '%' : num(v) + ' ' + card.unit);

  async function api(path, options = {}) {
    const headers = { Accept: 'application/json', ...(options.headers || {}) };
    if (options.body) headers['Content-Type'] = 'application/json';
    if (options.method && options.method !== 'GET' && csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
    const res = await fetch(path, { credentials: 'same-origin', ...options, headers });
    if (res.redirected || !(res.headers.get('content-type') || '').includes('json')) {
      throw new Error('Please sign in again.');
    }
    const body = await res.json();
    if (!res.ok) throw new Error(body.message || 'Something went wrong. Please try again.');
    return body;
  }

  let noticeTimer = 0;
  function notice(text, isError) {
    const box = $('anNotice');
    box.textContent = text || '';
    box.hidden = !text;
    box.classList.toggle('is-error', !!isError);
    clearTimeout(noticeTimer);
    if (text) noticeTimer = setTimeout(() => { box.hidden = true; }, isError ? 8000 : 4500);
  }

  // ---------- chart setup ----------
  function themeCharts() {
    if (!window.Chart) return false;
    Chart.defaults.color = '#b2b7b7';
    Chart.defaults.borderColor = '#3a3534';
    Chart.defaults.font.family = "'Inter', system-ui, sans-serif";
    Chart.defaults.font.size = 12;
    Chart.defaults.animation = false;
    return true;
  }

  function mount(id, config) {
    if (!window.Chart) return;
    if (state.charts[id]) state.charts[id].destroy();
    state.charts[id] = new Chart($(id), config);
  }

  const baseOptions = (extra = {}) => ({
    responsive: true,
    maintainAspectRatio: false,
    interaction: { mode: 'index', intersect: false },
    plugins: { legend: { position: 'bottom', labels: { boxWidth: 12 } }, ...(extra.plugins || {}) },
    scales: extra.scales || {},
    ...(extra.rest || {})
  });

  const byKey = (list, key) => list.find((x) => x.key === key);

  // ---------- KPI cards ----------
  function renderCards(o) {
    const box = $('anCards');
    box.replaceChildren();
    for (const c of o.cards.filter(c => c.connected)) {
      const card = el('button', 'an-kpi' + (c.connected ? '' : ' is-off') + (c.key === state.metric ? ' is-selected' : ''));
      card.type = 'button';
      card.style.setProperty('--kpi', COLORS[c.key]);
      card.disabled = !c.connected;
      const label = el('div', 'an-kpi-label');
      label.append(el('span', 'an-dot'), document.createTextNode(c.label));
      card.append(label);
      if (!c.connected) {
        card.append(el('div', 'an-kpi-change', 'Not connected yet'), el('div', 'an-kpi-prev', c.note));
      } else {
        const value = el('div', 'an-kpi-value', c.current === null ? '-' : num(c.current));
        value.append(el('span', 'an-kpi-unit', c.current === null ? '' : c.level ? '%' : c.unit));
        card.append(value);
        const change = el('div', 'an-kpi-change');
        if (c.level && c.change !== null) {
          change.classList.add(c.change > 0 ? 'up' : c.change < 0 ? 'down' : 'same');
          change.textContent = (c.change > 0 ? '\u25b2 ' : c.change < 0 ? '\u25bc ' : '\u25cf ') + signed(c.change) + ' pts vs same day last week';
        } else if (!c.level && c.changePercent !== null) {
          change.classList.add(c.changePercent > 0 ? 'up' : c.changePercent < 0 ? 'down' : 'same');
          change.textContent = (c.changePercent > 0 ? '\u25b2 ' : c.changePercent < 0 ? '\u25bc ' : '\u25cf ') + signed(c.changePercent) + '% vs same days last week';
        } else if (!c.level && c.current > 0 && c.previous === 0) {
          change.classList.add('up');
          change.textContent = '\u25b2 New: nothing on the same days last week';
        } else {
          change.textContent = c.note || 'No change vs same days last week';
        }
        card.append(change);
        if (c.previous !== null) card.append(el('div', 'an-kpi-prev', 'Last week: ' + withUnit(c, c.previous)));
        card.addEventListener('click', () => selectMetric(c.key));
      }
      box.append(card);
    }
    const unavailable = o.cards.filter(c => !c.connected);
    if (!o.cards.some(c => c.connected)) box.append(el('p', 'an-state', 'Your weekly summary will appear as you start logging activity.'));
    if (unavailable.length) {
      const details = el('details', 'an-unconnected');
      details.append(el('summary', null, 'Other activity (' + unavailable.length + ')'));
      unavailable.forEach(c => details.append(el('p', 'an-hint', c.label + ': ' + (c.note || 'Not connected yet.'))));
      box.append(details);
    }
  }

  function renderPills(o) {
    const box = $('anPills');
    box.replaceChildren();
    for (const c of o.cards) {
      const pill = el('button', 'an-pill' + (c.key === state.metric ? ' is-active' : ''));
      pill.type = 'button';
      pill.style.setProperty('--kpi', COLORS[c.key]);
      pill.disabled = !c.connected;
      pill.setAttribute('aria-pressed', String(c.key === state.metric));
      pill.append(el('span', 'an-dot'), document.createTextNode(c.label));
      pill.addEventListener('click', () => selectMetric(c.key));
      box.append(pill);
    }
  }

  function selectMetric(key) {
    state.metric = key;
    renderCards(state.overview);
    renderPills(state.overview);
    if (chartDetails && !chartDetails.open) chartDetails.open = true;
    else renderCharts();
  }

  function renderCharts() {
    if (!state.overview || !window.Chart) return;
    if (state.metric) { renderWeekChart(); renderTrendChart(); }
    renderChangeChart();
    renderGoals();
  }

  // ---------- charts ----------
  function renderWeekChart() {
    const o = state.overview;
    const card = byKey(o.cards, state.metric);
    const series = byKey(o.weekCompare, state.metric);
    if (!card || !series) return;
    $('anWeekTitle').textContent = card.label + ': this week vs last week';
    mount('chWeek', {
      type: 'bar',
      data: {
        labels: series.labels,
        datasets: [
          { label: 'Last week', data: series.previous, backgroundColor: MUTED, borderRadius: 4 },
          { label: 'This week', data: series.current, backgroundColor: COLORS[card.key], borderRadius: 4 }
        ]
      },
      options: baseOptions({
        scales: { y: { beginAtZero: true, suggestedMax: card.level ? 100 : undefined, max: card.level ? 100 : undefined, title: { display: true, text: card.level ? '%' : card.unit } } },
        plugins: { tooltip: { callbacks: { label: (ctx) => ctx.dataset.label + ': ' + (ctx.parsed.y === null ? '-' : num(ctx.parsed.y)) + (card.level ? '%' : ' ' + card.unit) } } }
      })
    });
    $('chWeek').setAttribute('aria-label', card.label + ' by day, this week against last week. ' +
      (card.connected ? 'So far: ' + withUnit(card, card.current) + ' against ' + withUnit(card, card.previous) + ' on the same days last week.' : ''));
    const rows = $('anWeekRows');
    rows.replaceChildren();
    series.labels.forEach((day, i) => {
      const tr = el('tr');
      tr.append(el('td', null, day), el('td', null, series.previous[i] === null ? '-' : num(series.previous[i])),
        el('td', null, series.current[i] === null ? '-' : num(series.current[i])));
      rows.append(tr);
    });
  }

  function renderTrendChart() {
    const o = state.overview;
    const card = byKey(o.cards, state.metric);
    const series = byKey(o.trends, state.metric);
    if (!card || !series) return;
    $('anTrendTitle').textContent = card.label + ': last ' + o.rangeDays + ' days';
    const labels = series.dates.map(shortDate);
    const color = COLORS[card.key];
    const datasets = card.level
      ? [{ type: 'line', label: 'Progress', data: series.values, borderColor: color, backgroundColor: color, tension: 0.25, pointRadius: 2, spanGaps: false },
         { type: 'line', label: '7-day average', data: series.average, borderColor: '#f3ede8', borderDash: [5, 4], pointRadius: 0, tension: 0.25 }]
      : [{ type: 'bar', label: 'Daily', data: series.values, backgroundColor: color, borderRadius: 3, order: 2 },
         { type: 'line', label: '7-day average', data: series.average, borderColor: '#f3ede8', pointRadius: 0, tension: 0.3, order: 1 }];
    mount('chTrend', {
      type: card.level ? 'line' : 'bar',
      data: { labels, datasets },
      options: baseOptions({
        scales: { y: { beginAtZero: true, max: card.level ? 100 : undefined, title: { display: true, text: card.level ? '%' : card.unit } },
                  x: { ticks: { maxTicksLimit: 10, autoSkip: true } } },
        plugins: { tooltip: { callbacks: { label: (ctx) => ctx.dataset.label + ': ' + (ctx.parsed.y === null ? '-' : num(ctx.parsed.y)) + (card.level ? '%' : ' ' + card.unit) } } }
      })
    });
    $('chTrend').setAttribute('aria-label', card.label + ' per day over the last ' + o.rangeDays + ' days with a 7-day average.');
  }

  function renderChangeChart() {
    const o = state.overview;
    const comparable = o.cards.filter((c) => c.connected && !c.level && c.changePercent !== null);
    const state$ = $('anChangeState');
    $('anChangeBox').hidden = comparable.length === 0;
    state$.hidden = comparable.length > 0;
    if (state.charts.chChange && comparable.length === 0) { state.charts.chChange.destroy(); delete state.charts.chChange; }
    if (!comparable.length) {
      state$.textContent = 'Nothing to compare yet. Once you have activity on the same days last week and this week, the change shows here.';
      return;
    }
    mount('chChange', {
      type: 'bar',
      data: {
        labels: comparable.map((c) => c.label),
        datasets: [{ label: 'Change', data: comparable.map((c) => c.changePercent),
          backgroundColor: comparable.map((c) => (c.changePercent >= 0 ? UP : DOWN)), borderRadius: 4 }]
      },
      options: {
        indexAxis: 'y', responsive: true, maintainAspectRatio: false,
        plugins: { legend: { display: false }, tooltip: { callbacks: {
          label: (ctx) => { const c = comparable[ctx.dataIndex]; return signed(c.changePercent) + '% (' + withUnit(c, c.current) + ' vs ' + withUnit(c, c.previous) + ')'; } } } },
        scales: { x: { ticks: { callback: (v) => v + '%' }, title: { display: true, text: '% change' } } }
      }
    });
  }

  function renderGoals() {
    const g = state.overview.goals;
    const chips = $('anGoalChips');
    chips.replaceChildren();
    const empty = g.goals.length === 0;
    $('anGoalsBox').hidden = empty;
    $('anGoalsState').hidden = !empty;
    if (empty) {
      if (state.charts.chGoals) { state.charts.chGoals.destroy(); delete state.charts.chGoals; }
      $('anGoalsState').textContent = 'No goals yet. Add one on the Goals page and its progress shows up here.';
      return;
    }
    chips.append(el('span', 'an-chip', g.completed + ' completed'), el('span', 'an-chip', g.inProgress + ' in progress'),
      el('span', 'an-chip', g.notStarted + ' not started'));
    if (g.averageProgress !== null) chips.append(el('span', 'an-chip', 'Average ' + num(g.averageProgress) + '%'));
    const shown = g.goals.slice(0, 12);
    const trunc = (t) => (t.length > 26 ? t.slice(0, 25) + '\u2026' : t);
    $('anGoalsBox').style.height = Math.max(200, shown.length * 34 + 60) + 'px';
    mount('chGoals', {
      type: 'bar',
      data: {
        labels: shown.map((x) => trunc(x.title)),
        datasets: [{ label: 'Progress', data: shown.map((x) => x.progress), backgroundColor: shown.map((x) => STATUS_COLORS[x.status] || '#626969'), borderRadius: 4 }]
      },
      options: {
        indexAxis: 'y', responsive: true, maintainAspectRatio: false,
        plugins: { legend: { display: false }, tooltip: { callbacks: {
          title: (items) => shown[items[0].dataIndex].title,
          label: (ctx) => ctx.parsed.x + '% \u00b7 ' + (STATUS_LABELS[shown[ctx.dataIndex].status] || '') } } },
        scales: { x: { min: 0, max: 100, ticks: { callback: (v) => v + '%' } } }
      }
    });
    if (g.goals.length > shown.length) chips.append(el('span', 'an-chip', 'Showing ' + shown.length + ' of ' + g.goals.length));
  }

  // ---------- page ----------
  function renderAll() {
    const o = state.overview;
    const first = o.cards.find((c) => c.connected);
    if (!state.metric || !byKey(o.cards, state.metric)?.connected) state.metric = first ? first.key : null;
    const days = o.daysElapsed;
    $('anWeekLabel').textContent = shortDate(o.weekStart) + ' - ' + shortDate(o.weekEnd) + ' \u00b7 ' +
      (o.weekComplete ? 'full week' : 'day ' + days + ' of 7') + '. Compared with the same days last week.';
    renderCards(o);
    renderPills(o);
    if (!chartDetails || chartDetails.open) renderCharts();
  }

  let overviewRequest = 0;
  async function loadOverview() {
    const request = ++overviewRequest;
    if ($('anRetry')) $('anRetry').hidden = true;
    try {
      const p = new URLSearchParams({ range: String(state.range) });
      if (tz) p.set('tz', tz);
      const overview = await api('/analytics/api/overview?' + p);
      if (request !== overviewRequest) return;
      state.overview = overview;
      renderAll();
    } catch (e) {
      if (request !== overviewRequest) return;
      $('anCards').replaceChildren(el('p', 'an-warn', e.message));
      $('anWeekLabel').textContent = 'Your profile is ready. The weekly summary could not be loaded.';
      if ($('anRetry')) $('anRetry').hidden = false;
    }
  }

  // ---------- weekly email ----------
  async function loadPrefs() {
    try {
      const p = await api('/analytics/api/report' + (tz ? '?tz=' + encodeURIComponent(tz) : ''));
      $('rpEnabled').checked = p.enabled;
      $('rpSchedule').textContent = p.schedule + '.';
      $('rpStatus').textContent = p.lastSentWeek ? 'Last automatic report went out in the week of ' + shortDate(p.lastSentWeek) + '.'
        : (p.enabled ? 'The first report will arrive at the next scheduled time.' : 'Switched off. Nothing is sent unless you turn it on.');
      const warn = $('rpWarn');
      warn.hidden = p.mailConfigured;
      warn.textContent = p.mailConfigured ? '' : 'Email isn\'t set up on this server yet, so reports can\'t be sent. You can still preview the report.';
      $('rpSend').disabled = !p.mailConfigured;
      $('rpEnabled').disabled = !p.mailConfigured && !p.enabled;
    } catch (e) {
      prefsLoaded = false;
      $('rpWarn').textContent = e.message + ' Close and reopen this section to try again.';
      $('rpWarn').hidden = false;
    }
  }

  async function togglePrefs() {
    const box = $('rpEnabled');
    const wanted = box.checked;
    box.disabled = true;
    try {
      await api('/analytics/api/report', { method: 'PUT', body: JSON.stringify({ enabled: wanted, tz }) });
      notice(wanted ? 'Weekly report switched on.' : 'Weekly report switched off.');
    } catch (e) { box.checked = !wanted; $('rpStatus').textContent = e.message; }
    finally { box.disabled = false; loadPrefs(); }
  }

  async function previewReport() {
    const button = $('rpPreview');
    button.disabled = true;
    try {
      const r = await api('/analytics/api/report/preview' + (tz ? '?tz=' + encodeURIComponent(tz) : ''));
      $('rpSubject').textContent = 'Subject: ' + r.subject;
      $('rpFrame').srcdoc = r.html;   // sandboxed iframe: no scripts can run inside it
      $('rpPreviewBox').hidden = false;
    } catch (e) { $('rpStatus').textContent = e.message; }
    finally { button.disabled = false; }
  }

  async function sendReport() {
    const button = $('rpSend');
    button.disabled = true;
    try {
      const r = await api('/analytics/api/report/send', { method: 'POST', body: JSON.stringify({ tz }) });
      $('rpStatus').textContent = r.message;
    } catch (e) { $('rpStatus').textContent = e.message; }
    finally { button.disabled = false; }
  }

  // ---------- wiring ----------
  $('anRange').addEventListener('change', () => { state.range = parseInt($('anRange').value, 10) || 30; loadOverview(); });
  $('rpEnabled').addEventListener('change', togglePrefs);
  $('rpPreview').addEventListener('click', previewReport);
  $('rpSend').addEventListener('click', sendReport);

  const chartsReady = themeCharts();
  if (!chartsReady) notice('Charts are unavailable right now. Your weekly totals and email options still work.', true);
  if (chartDetails) chartDetails.addEventListener('toggle', () => {
    if (chartDetails.open) renderCharts();
  });
  if ($('anRetry')) $('anRetry').addEventListener('click', loadOverview);
  let prefsLoaded = false;
  const reportDetails = $('profile-report-details');
  if (reportDetails) reportDetails.addEventListener('toggle', () => {
    if (reportDetails.open && !prefsLoaded) { prefsLoaded = true; loadPrefs(); }
  });
  else loadPrefs();
  loadOverview();
})();

(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const panel = $('challenges-panel');
  if (!panel) return;
  const tabs = [$('goals-tab'), $('challenges-tab')];
  let selected = Number(new URLSearchParams(location.search).get('challenge')) || null;
  let items = [], friends = [], initialized = false, stream, refreshing = false, rerun = false, submitting = false;
  let options;
  const node = (tag, text, cls) => { const el = document.createElement(tag); if (text != null) el.textContent = text; if (cls) el.className = cls; return el; };
  const date = value => new Date(value + 'T12:00:00').toLocaleDateString(undefined, {month:'short', day:'numeric', year:'numeric'});
  const status = text => { $('challenge-feedback').textContent = text; $('challenge-feedback').hidden = false; setTimeout(() => { $('challenge-feedback').hidden = true; }, 3000); };
  const error = e => { $('challenge-error').textContent = e.message || 'Could not load challenges. Try again.'; $('challenge-error').hidden = false; };
  async function request(url, method = 'GET', body) {
    const headers = {Accept:'application/json'};
    if (method !== 'GET') headers[document.querySelector('meta[name=csrf-header]').content] = document.querySelector('meta[name=csrf-token]').content;
    if (body && !(body instanceof FormData)) { headers['Content-Type'] = 'application/json'; body = JSON.stringify(body); }
    const response = await fetch(url, {method, headers, body});
    if (response.redirected || response.headers.get('content-type')?.includes('text/html')) throw Error('Your session expired. Reload and log in again.');
    const data = await response.json();
    if (!response.ok) throw Error(data.message || 'Could not complete this action. Try again.');
    return data;
  }
  async function action(button, work) {
    if (submitting) return;
    submitting = true; button.disabled = true; $('challenge-error').hidden = true;
    try { await work(); await refresh(true); }
    catch (e) { error(e); }
    finally { submitting = false; button.disabled = false; }
  }
  function button(text, work, cls = 'btn') {
    const el = node('button', text, cls); el.type = 'button'; el.addEventListener('click', () => action(el, work)); return el;
  }
  function showTab(challenges, update = true) {
    tabs.forEach((t, i) => { const active = challenges === (i === 1); t.setAttribute('aria-selected', active); t.tabIndex = active ? 0 : -1; });
    $('goals-panel').hidden = challenges; panel.hidden = !challenges;
    if (update) { const url = new URL(location); if (challenges) url.searchParams.set('tab','challenges'); else {url.searchParams.delete('tab');url.searchParams.delete('challenge');} history.replaceState(null,'',url); }
    if (challenges && !initialized) { initialized = true; initialize().catch(error); }
    else if (challenges) refresh().catch(error);
  }
  tabs.forEach((t, i) => {
    t.addEventListener('click', () => showTab(i === 1));
    t.addEventListener('keydown', e => {
      if (['ArrowLeft','ArrowRight','Home','End'].includes(e.key)) {
        e.preventDefault(); const index = e.key === 'Home' ? 0 : e.key === 'End' ? 1 : 1-i; showTab(index === 1); tabs[index].focus();
      }
    });
  });
  function friendChoices(container, exclude = []) {
    container.replaceChildren();
    const available = friends.filter(f => !exclude.includes(f.id));
    if (!available.length) { container.append(node('p', friends.length ? 'All your friends have already been invited.' : 'Add friends on Social, then invite them here.', 'challenge-help')); return; }
    const selected=new Map(), picked=node('div',null,'challenge-picked-friends');
    const search=node('input');search.type='search';search.placeholder='Search your friends…';search.setAttribute('aria-label','Search friends to invite');search.autocomplete='off';
    const results=node('div',null,'challenge-friend-results');results.hidden=true;
    const hint=node('p','Search a name, then select it to add an invite.','challenge-help');
    function render(){
      picked.replaceChildren();
      for(const friend of selected.values()){
        const chip=node('button',null,'challenge-friend-chip');chip.type='button';chip.dataset.selectedFriend=friend.id;chip.setAttribute('aria-label','Remove '+friend.name+' from invitations');
        chip.append(node('span',friend.name),node('i',null,'bi bi-x'));chip.addEventListener('click',()=>{selected.delete(friend.id);render();search.focus();});picked.append(chip);
      }
      results.replaceChildren();const query=search.value.trim().toLocaleLowerCase();results.hidden=!query;
      if(!query)return;
      const matches=available.filter(f=>!selected.has(f.id)&&f.name.toLocaleLowerCase().includes(query)).slice(0,10);
      if(!matches.length){results.append(node('p','No matching friends. Try another name.','challenge-help'));return;}
      for(const friend of matches){
        const choose=node('button',null,'challenge-friend-result');choose.type='button';
        if(friend.photoUrl){const img=node('img');img.src=friend.photoUrl;img.alt='';choose.append(img);}
        else choose.append(node('span',friend.name.trim().split(/\s+/).map(x=>x[0]).slice(0,2).join(''),'challenge-friend-initials'));
        choose.append(node('span',friend.name),node('i',null,'bi bi-plus-lg'));
        choose.addEventListener('click',()=>{if(selected.size>=29){error(Error('Choose up to 29 friends.'));return;}selected.set(friend.id,friend);search.value='';render();search.focus();});
        choose.addEventListener('keydown',e=>{if(e.key==='Escape'){results.hidden=true;search.focus();}});results.append(choose);
      }
    }
    search.addEventListener('input',render);
    search.addEventListener('keydown',e=>{if(e.key==='ArrowDown'){results.querySelector('button')?.focus();e.preventDefault();}if(e.key==='Escape')results.hidden=true;});
    search.addEventListener('focus',render);container.append(picked,search,results,hint);
  }
  const selectedFriends=container=>[...container.querySelectorAll('[data-selected-friend]')].map(x=>Number(x.dataset.selectedFriend));
  async function loadFriends() {
    friends=[];
    for (let page=0; ;page++) { const result = await request('/social/api/friends?page='+page); friends.push(...result.items); if (!result.hasNext) break; }
  }
  async function initialize() {
    options = await request('/challenges/api/options');
    $('challenge-start').value = options.today; $('challenge-start').min = options.today;
    $('challenge-timezone').textContent = 'Daily check-ins use '+options.timezone+'.';
    await loadFriends(); friendChoices($('challenge-create-friends'));
    await refresh(true);
    stream = new EventSource('/challenges/api/events');
    stream.addEventListener('ready', () => refresh().catch(error));
    stream.addEventListener('challenge-changed', () => refresh().catch(error));
    stream.onerror = () => { const live = $('challenge-live-status'); if (live) live.textContent='Reconnecting… updates also refresh every 30 seconds.'; };
  }
  async function refresh(force = false) {
    if (!initialized || panel.hidden || document.hidden) return;
    if (refreshing) { rerun = true; return; }
    refreshing = true;
    try {
      items = await request('/challenges/api');
      if(selected && !items.some(c=>c.id===selected))selected=null;
      const count=items.filter(c => c.membership==='INVITED').length;
      $('challenge-invite-count').textContent=count; $('challenge-invite-count').hidden=!count;
      $('challenge-list-count').textContent=items.length;
      renderList();
      if (!selected && items.length) selected=items[0].id;
      if (selected) {
        const data=await request('/challenges/api/'+selected);
        // Keep a member's unfinished note, upload or invite selection intact during live updates.
        const busy = $('challenge-checkin-form')?.contains(document.activeElement) || $('challenge-checkin-note')?.value || $('challenge-checkin-photo')?.files.length || $('challenge-extra-invites')?.querySelector('[data-selected-friend]') || $('challenge-extra-invites')?.contains(document.activeElement);
        if (force || !busy) renderDetail(data);
        else renderLeaderboard(data);
        renderList();
      }
    } finally { refreshing=false; if(rerun){rerun=false;refresh().catch(error);} }
  }
  function renderList() {
    const list=$('challenge-list'); list.replaceChildren();
    if(!items.length) {
      list.append(node('p','No challenges yet. Start one with your circle.','challenge-help'));
      if(!selected){const empty=node('div',null,'challenge-empty');empty.append(node('h3','Your next shared win starts here'),node('p','Create a challenge or accept an invitation from a friend.'));$('challenge-detail').replaceChildren(empty);}
      return;
    }
    for(const c of items){
      const b=node('button',null,'challenge-select');b.type='button';b.setAttribute('aria-current',String(c.id===selected));
      b.append(node('span',c.membership==='INVITED'?'Invitation':c.phase.toLowerCase(),'challenge-tag'+(c.membership==='INVITED'?' challenge-invitation':'')),node('strong',c.title),node('small',`${c.durationDays} days · ${c.points} points`));
      b.addEventListener('click',()=>{selected=c.id;const u=new URL(location);u.searchParams.set('challenge',c.id);history.replaceState(null,'',u);refresh(true).catch(error);});list.append(b);
    }
  }
  function renderDetail(data) {
    const c=data.challenge, root=$('challenge-detail');root.replaceChildren();root.classList.remove('is-updated');
    root.append(node('span',c.phase.toLowerCase(),'challenge-tag'),node('h2',c.title),node('p',`${date(c.startDate)} – ${date(c.endDate)} · ${c.participants} member${c.participants===1?'':'s'}`,'challenge-meta'),node('p',c.description,'challenge-task'));
    const rules=node('div',null,'challenge-rules');
    if(/^\/images\/challenge-badges\/[a-z]+\.png$/.test(c.badgeIcon)){const image=node('img');image.src=c.badgeIcon;image.alt=c.badgeName+' badge';rules.append(image);}
    else {const icon=node('i',null,'bi '+c.badgeIcon);icon.setAttribute('aria-hidden','true');rules.append(icon);}
    rules.append(node('span',`${c.badgeName || c.title} · 10 points per approved day. All ${c.durationDays} daily submissions must be approved to earn this badge. Dates follow ${data.timezone}.`));root.append(rules);
    if(c.membership==='INVITED'){
      const actions=node('div',null,'challenge-actions');
      if(data.today<=c.startDate && c.phase!=='FINISHED')actions.append(button('Accept challenge',async()=>{await request(`/challenges/api/${c.id}/respond`,'POST',{accept:true});status('You joined the challenge.');},'btn btn-primary'));
      else root.append(node('p','This invitation has expired. Joining closed after the first day.','challenge-state'));
      actions.append(button('Decline',async()=>{await request(`/challenges/api/${c.id}/respond`,'POST',{accept:false});selected=null;root.replaceChildren();status('Invitation declined.');}));root.append(actions);return;
    }
    if(data.canCheckIn){
      const form=node('form',null,'challenge-checkin');form.id='challenge-checkin-form';
      const label=node('label',"Today's check-in");label.htmlFor='challenge-checkin-note';
      const note=node('textarea');note.id='challenge-checkin-note';note.name='note';note.rows=2;note.minLength=10;note.maxLength=500;note.required=true;note.placeholder='Describe what you completed so another member can review it.';
      const fileLabel=node('label','Photo evidence (optional)');fileLabel.htmlFor='challenge-checkin-photo';
      const file=node('input');file.type='file';file.name='photo';file.id='challenge-checkin-photo';file.accept='image/jpeg,image/png';
      const submit=node('button','Submit for approval','btn btn-primary');submit.type='submit';
      form.append(label,note,fileLabel,file,node('small','One JPEG or PNG, up to 2 MB. Another member must approve your submission before you earn points.'),submit);
      if(c.participants<2)form.append(node('small','Invite a friend to join: you cannot approve your own check-in.'));
      form.addEventListener('submit',e=>{e.preventDefault();action(submit,async()=>{if(file.files[0]?.size>2*1024*1024)throw Error('Choose a photo smaller than 2 MB.');await request(`/challenges/api/${c.id}/check-ins`,'POST',new FormData(form));form.reset();status('Submitted for review. Points are awarded after another member approves.');});});root.append(form);
    }else root.append(node('p',c.phase==='UPCOMING'?`Starts ${date(c.startDate)}. Invite friends before the first day ends.`:c.phase==='FINISHED'?`Challenge finished · ${c.completedDays} / ${c.durationDays} approved days. ${c.completedDays===c.durationDays?'Badge earned!':'Pending submissions can still be reviewed. Missed days cannot be backdated.'}`:c.approvedToday?'Approved! You earned 10 points for today.':'Submitted today · pending approval from another member. No points awarded yet.','challenge-state'));
    if(data.canInvite){
      const details=node('details');details.append(node('summary','Invite more friends'));
      const form=node('form'),choices=node('div',null,'challenge-invite-list');choices.id='challenge-extra-invites';
      // Accepted friends already in the leaderboard are excluded; the server also makes invitations idempotent.
      friendChoices(choices,data.members.map(m=>m.id));const submit=node('button','Send invitations','btn btn-primary');submit.type='submit';form.append(choices,submit);
      form.addEventListener('submit',e=>{e.preventDefault();action(submit,async()=>{const ids=selectedFriends(choices);if(!ids.length)throw Error('Choose at least one friend.');await request(`/challenges/api/${c.id}/invitations`,'POST',{friendIds:ids});status('Invitations sent.');});});details.append(form);root.append(details);
    }
    const head=node('div',null,'challenge-library-head');head.append(node('h3','Live leaderboard'));const live=node('span','Updates live','challenge-live');live.id='challenge-live-status';head.append(live);root.append(head);
    const board=node('div',null,'challenge-table-wrap');board.id='challenge-leaderboard';root.append(board);renderLeaderboard(data);
    const pending=data.checkIns.filter(e=>e.canReview).length;
    const history=node('details',null,'challenge-history');history.open=pending>0;history.append(node('summary','Daily check-ins · '+data.checkIns.length+(pending?' · '+pending+' awaiting your review':'')));
    if(!data.checkIns.length)history.append(node('p','No check-ins yet. Be the first to show up.','challenge-help'));
    for(const entry of data.checkIns){const row=node('article',null,'challenge-entry');row.append(node('strong',entry.name),node('small',' · '+date(entry.date)));if(entry.note)row.append(node('p',entry.note));if(entry.photoUrl){const img=node('img',null,'challenge-evidence');img.src=entry.photoUrl;img.alt=`${entry.name}'s check-in evidence`;img.loading='lazy';row.append(img);}row.append(node('p',entry.approved?'Approved by '+entry.approvedBy+' · +10 points':'Pending approval · 0 points','challenge-review-status'));if(entry.canReview){const approve=button('Approve check-in',async()=>{await request(`/challenges/api/${c.id}/check-ins/${entry.id}/approve`,'POST');status('Check-in approved. 10 points awarded.');},'btn btn-primary');approve.setAttribute('aria-label','Approve '+entry.name+' check-in for '+date(entry.date));row.append(approve,node('small','Approve only if their note or evidence supports completing the task.'));}history.append(row);}root.append(history);
    if(c.creator){const actions=node('div',null,'challenge-delete-actions');actions.append(button('Delete challenge',async()=>{if(!confirm('Delete this challenge for everyone? Check-ins, photos and the leaderboard will be removed. Previously earned badges will remain.'))return;await request(`/challenges/api/${c.id}`,'DELETE');selected=null;const url=new URL(location);url.searchParams.delete('challenge');window.history.replaceState(null,'',url);root.replaceChildren();status('Challenge deleted.');},'btn btn-danger'));root.append(actions);}
  }
  function renderLeaderboard(data){
    const board=$('challenge-leaderboard');if(!board)return;
    const table=node('table',null,'challenge-table'),head=node('thead'),tr=node('tr');
    for(const name of ['Rank','Member','Points','Days','Consistency']){const th=node('th',name);th.scope='col';tr.append(th);}head.append(tr);table.append(head);
    const body=node('tbody');for(const m of data.members){const row=node('tr',null,m.currentUser?'is-you':'');row.append(node('td',String(m.rank)));
      const person=node('td'),wrap=node('div',null,'challenge-person');if(m.photoUrl){const img=node('img',null,'challenge-avatar');img.src=m.photoUrl;img.alt='';wrap.append(img);}wrap.append(node('span',m.name+(m.currentUser?' (you)':'')));person.append(wrap);row.append(person,node('td',String(m.points),'challenge-points'),node('td',`${m.completedDays}/${data.challenge.durationDays}`),node('td',`${m.consistency}% · ${m.streak}d streak`));body.append(row);}
    table.append(body);board.replaceChildren(table);const live=$('challenge-live-status');if(live)live.textContent='Live · ties share a rank';
  }
  $('challenge-create-toggle').addEventListener('click',async()=>{
    const form=$('challenge-create');form.hidden=!form.hidden;$('challenge-create-toggle').setAttribute('aria-expanded',String(!form.hidden));
    if(!form.hidden){try{await loadFriends();friendChoices($('challenge-create-friends'));$('challenge-title').focus();}catch(e){error(e);}}
  });
  $('challenge-create-cancel').addEventListener('click',()=>{$('challenge-create').hidden=true;$('challenge-create-toggle').setAttribute('aria-expanded','false');$('challenge-create-toggle').focus();});
  $('challenge-create').addEventListener('submit',e=>{
    e.preventDefault();const form=e.currentTarget;action(form.querySelector('[type=submit]'),async()=>{
      const payload={title:form.elements.title.value,description:form.elements.description.value,startDate:form.elements.startDate.value,durationDays:Number(form.elements.durationDays.value),badgeStyle:form.elements.badgeStyle.value,badgeName:form.elements.badgeName.value,friendIds:selectedFriends($('challenge-create-friends'))};
      const data=await request('/challenges/api','POST',payload);selected=data.challenge.id;form.reset();$('challenge-start').value=options.today;form.hidden=true;$('challenge-create-toggle').setAttribute('aria-expanded','false');status('Challenge created. Your friends will receive invitations.');
    });
  });
  setInterval(()=>refresh().catch(error),30000);
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh().catch(error);});
  window.addEventListener('pagehide',()=>stream?.close());
  showTab(new URLSearchParams(location.search).get('tab')==='challenges',false);
})();

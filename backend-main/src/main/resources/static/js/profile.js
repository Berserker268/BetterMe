(() => {
  const avatar = document.getElementById('profile-avatar-button');
  if (!avatar) return;
  const photoInput = document.getElementById('profile-photo-input');
  const editButton = document.getElementById('profile-edit-toggle');
  const form = document.getElementById('profile-edit-form');
  const nameInput = document.getElementById('profile-name-input');
  const bioInput = document.getElementById('profile-bio-input');
  const save = document.getElementById('profile-save');
  const feedback = document.getElementById('profile-feedback');
  const error = document.getElementById('profile-error');
  let dismissTimer, hideTimer;

  function message(text, failed = false) {
    clearTimeout(dismissTimer); clearTimeout(hideTimer);
    feedback.hidden = true; error.hidden = true;
    if (failed) { error.textContent = text; error.hidden = false; return; }
    feedback.textContent = text; feedback.classList.remove('is-dismissing'); feedback.hidden = false;
    dismissTimer = setTimeout(() => {
      feedback.classList.add('is-dismissing');
      hideTimer = setTimeout(() => { feedback.hidden = true; }, 400);
    }, 1000);
  }

  async function post(url, body, json = false) {
    const headers = { Accept: 'application/json' };
    const token = document.querySelector('meta[name="csrf-token"]')?.content;
    const header = document.querySelector('meta[name="csrf-header"]')?.content;
    if (token && header) headers[header] = token;
    if (json) headers['Content-Type'] = 'application/json';
    const response = await fetch(url, { method: 'POST', headers, body: json ? JSON.stringify(body) : body });
    if (response.redirected) throw new Error('Please sign in again to update your profile.');
    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.message || 'Unable to save your profile. Please try again.');
    return data;
  }

  avatar.addEventListener('click', () => photoInput.click());
  photoInput.addEventListener('change', async () => {
    const file = photoInput.files[0];
    if (!file) return;
    try {
      if (!['image/jpeg', 'image/png'].includes(file.type)) throw new Error('Choose a JPEG or PNG picture.');
      if (file.size > 2 * 1024 * 1024) throw new Error('Choose a picture under 2 MB.');
      avatar.disabled = true; avatar.setAttribute('aria-busy', 'true');
      const body = new FormData(); body.append('photo', file);
      const result = await post('/profile/api/photo', body);
      await new Promise((resolve, reject) => {
        const image = new Image(); image.onload = resolve;
        image.onerror = () => reject(new Error('Picture saved. Refresh the page to load it.'));
        image.src = result.url;
      });
      document.querySelectorAll('[data-profile-photo]').forEach(image => { image.src = result.url; image.hidden = false; });
      document.querySelectorAll('[data-profile-initials]').forEach(initials => { initials.hidden = true; });
      const topbarAvatar = document.querySelector('#avatarBtn .avatar');
      if (topbarAvatar) {
        const image = document.createElement('img'); image.src = result.url; image.alt = '';
        topbarAvatar.replaceChildren(image);
      }
      message('Profile picture updated.');
    } catch (failure) { message(failure.message || 'Unable to upload your picture.', true); }
    finally { photoInput.value = ''; avatar.disabled = false; avatar.removeAttribute('aria-busy'); }
  });

  function edit(open) {
    form.hidden = !open; editButton.setAttribute('aria-expanded', String(open));
    if (open) nameInput.focus();
  }
  editButton.addEventListener('click', () => edit(form.hidden));
  document.getElementById('profile-edit-cancel').addEventListener('click', () => {
    form.reset(); edit(false); editButton.focus();
  });
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (!form.reportValidity()) return;
    save.disabled = true;
    try {
      const details = await post('/profile/api/details', { name: nameInput.value, bio: bioInput.value }, true);
      document.getElementById('profile-name').textContent = details.name;
      document.getElementById('profile-bio').textContent = details.bio || 'Be a little better than yesterday.';
      document.querySelectorAll('[data-profile-initials]').forEach(initials => { initials.textContent = details.initials; });
      const topbarAvatar = document.querySelector('#avatarBtn .avatar');
      if (topbarAvatar && !topbarAvatar.querySelector('img')) topbarAvatar.textContent = details.initials;
      nameInput.value = nameInput.defaultValue = details.name;
      bioInput.value = bioInput.defaultValue = details.bio;
      edit(false); editButton.focus(); message('Profile updated.');
    } catch (failure) { message(failure.message || 'Unable to save your profile.', true); }
    finally { save.disabled = false; }
  });
})();

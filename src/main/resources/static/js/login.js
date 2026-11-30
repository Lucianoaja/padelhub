// Sign-in page: checks the username and password with POST /api/auth/login and opens the right app.
import { api, session } from './api.js';
import { html, icon, LOGO, avatar, checkForm, showApiError, withLoading } from './ui.js';

// The demo logins created by DataLoader (see the README)
const DEMO_ACCOUNTS = [
  { username: 'member1', password: 'member123', name: 'Lucia Fernandez', role: 'Member · books courts and clinics', featured: true },
  { username: 'manager', password: 'manager123', name: 'Javier Molina', role: 'Club manager' },
  { username: 'reception', password: 'reception123', name: 'Rosa Delgado', role: 'Reception desk' },
  { username: 'coach1', password: 'coach123', name: 'Carlos Ruiz', role: 'Coach' },
  { username: 'admin', password: 'admin123', name: 'Admin PadelHub', role: 'Administrator' }
];

/** Members get the member app; everybody else gets the staff console (it adapts to the role). */
function homePageFor(role) {
  return role === 'MEMBER' ? 'member.html' : 'staff.html';
}

const signedIn = session.user();
if (signedIn) {
  window.location.replace(homePageFor(signedIn.role));
}

document.getElementById('logo').innerHTML = LOGO;
document.querySelectorAll('[data-icon]').forEach((element) => {
  element.innerHTML = icon(element.dataset.icon);
});

const form = document.getElementById('login-form');
const button = document.getElementById('login-button');

if (new URLSearchParams(window.location.search).has('expired')) {
  form.querySelector('[data-form-alert]').innerHTML = html`<div class="alert alert-warn">${icon('info')}
    <div>Your session ended because the account is no longer active. Please sign in again.</div></div>`;
}

document.getElementById('demo-accounts').innerHTML = html`${DEMO_ACCOUNTS.map((account) => html`
  <button type="button" class="demo-account ${account.featured ? 'featured' : ''}" data-username="${account.username}"
          data-password="${account.password}">
    ${avatar(account.name)}
    <div><b>${account.name}</b><span class="role">${account.role}</span></div>
  </button>`)}`;

document.getElementById('demo-accounts').addEventListener('click', (event) => {
  const choice = event.target.closest('.demo-account');
  if (!choice) return;
  form.username.value = choice.dataset.username;
  form.password.value = choice.dataset.password;
  form.requestSubmit();
});

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  // Layer 1: the browser checks that both fields are filled in
  const values = checkForm(form, { username: ['required'], password: ['required'] });
  if (!values) return;

  await withLoading(button, async () => {
    try {
      // Layer 2: the server checks the password (a wrong one is a 401 with a clean JSON error body)
      const user = await api.post('/api/auth/login', { username: values.username, password: values.password });
      session.save(user);
      window.location.href = homePageFor(user.role);
    } catch (error) {
      showApiError(form, error);
    }
  });
});

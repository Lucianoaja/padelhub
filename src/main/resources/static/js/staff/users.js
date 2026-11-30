// Users and roles (admin): every login, staff roles, activating and deactivating, and new staff or coaches.
import { api } from '../api.js';
import {
  html, icon, avatar, money, toast, toastError, openModal, withLoading, errorState, skeletonCards, field, selectField,
  checkForm, showApiError, serverCheckToggle, jsonValue
} from '../ui.js';
import { user, view, refreshPage, ROLE_NAMES } from './common.js';

const STAFF_ROLES = ['RECEPTIONIST', 'MANAGER', 'ADMIN'];

export async function renderUsers() {
  view.innerHTML = html`<div class="stack">${skeletonCards(1, 50)}${skeletonCards(1, 420)}</div>`;
  let users;
  try {
    users = await api.get('/api/users');
  } catch (error) {
    view.innerHTML = errorState(error);
    return;
  }

  const count = (role) => users.filter((u) => u.role === role).length;
  view.innerHTML = html`
    <div class="section-head">
      <div class="row wrap">${Object.keys(ROLE_NAMES).map((role) => html`<span class="pill plain">${count(role)} ${ROLE_NAMES[role].toLowerCase()}${count(role) === 1 ? '' : 's'}</span>`)}</div>
      <div class="row">
        <button class="btn btn-ghost" id="new-coach">${icon('coach', 'icon-sm')} Register coach</button>
        <button class="btn btn-primary" id="new-staff">${icon('plus', 'icon-sm')} New staff login</button>
      </div>
    </div>
    <section class="card"><div class="table-wrap"><table class="table">
      <thead><tr><th>User</th><th>E-mail</th><th>Role</th><th>Can sign in</th></tr></thead>
      <tbody>${users.map((u) => {
        const isMe = u.username === user.username;
        const isStaff = STAFF_ROLES.includes(u.role);
        return html`<tr>
          <td><div class="person">${avatar(u.fullName)}<div><b>${u.fullName}${isMe ? ' (you)' : ''}</b><span class="small muted">${u.username}</span></div></div></td>
          <td class="muted">${u.email}</td>
          <td>${isStaff && !isMe
            ? html`<select class="select" data-role-for="${u.id}" style="height:34px;width:170px">${STAFF_ROLES.map((r) => html`<option value="${r}" ${r === u.role ? 'selected' : ''}>${ROLE_NAMES[r]}</option>`)}</select>`
            : html`<span class="badge">${ROLE_NAMES[u.role]}</span>`}</td>
          <td><label class="switch" title="${isMe ? 'You cannot deactivate your own account' : ''}">
            <input type="checkbox" data-active-for="${u.id}" ${u.active ? 'checked' : ''} ${isMe ? 'disabled' : ''}><span></span></label></td>
        </tr>`;
      })}</tbody>
    </table></div></section>
    <p class="small muted" style="margin-top:10px">Members are registered by reception and coaches here, because both also need a club profile.
      Roles can only change between the three staff roles.</p>`;

  view.querySelectorAll('[data-role-for]').forEach((select) => select.addEventListener('change', async () => {
    try {
      const updated = await api.patch(`/api/users/${select.dataset.roleFor}/role`, { role: select.value });
      toast('Role changed', `${updated.fullName} is now ${ROLE_NAMES[updated.role].toLowerCase()}.`);
    } catch (error) {
      toastError(error, 'Role not changed');
      refreshPage();
    }
  }));
  view.querySelectorAll('[data-active-for]').forEach((box) => box.addEventListener('change', async () => {
    try {
      const updated = await api.patch(`/api/users/${box.dataset.activeFor}/active`, { active: box.checked });
      toast(updated.active ? 'Login activated' : 'Login deactivated', `${updated.fullName} ${updated.active ? 'can sign in again' : 'can no longer sign in'}.`);
    } catch (error) {
      toastError(error);
      refreshPage();
    }
  }));
  view.querySelector('#new-staff').addEventListener('click', openStaffForm);
  view.querySelector('#new-coach').addEventListener('click', openCoachForm);
}

const LOGIN_RULES = {
  username: ['required', ['min', 3], ['max', 50]], password: ['required', ['min', 6], ['max', 100]],
  fullName: ['required', ['max', 100]], email: ['required', 'email', ['max', 100]]
};

function loginFields() {
  return html`<div class="form-row">
      ${field({ name: 'username', label: 'Username', attrs: 'autocomplete="off"' })}
      ${field({ name: 'password', label: 'Password', type: 'password', hint: 'At least 6 characters', attrs: 'autocomplete="new-password"' })}
    </div>
    ${field({ name: 'fullName', label: 'Full name' })}
    ${field({ name: 'email', label: 'E-mail', type: 'email', placeholder: 'name@padelhub.test' })}`;
}

/** Shared by both forms: send, show the server's answer under the fields, close on success. */
function wireForm(modal, path, rules, toBody, done) {
  const form = modal.body.querySelector('form');
  const save = modal.foot.querySelector('[data-save]');
  save.addEventListener('click', () => withLoading(save, async () => {
    const values = checkForm(form, rules);
    if (!values) return;
    try {
      const saved = await api.post(path, toBody(values));
      toast(...done(saved));
      modal.close();
      refreshPage();
    } catch (error) {
      if (error.status === 409 && error.message.startsWith('Username')) error.fieldErrors.username = error.message;
      showApiError(form, error);
    }
  }));
}

function openStaffForm() {
  const modal = openModal({
    title: 'New staff login',
    subtitle: 'For the reception desk, a manager or another admin.',
    body: html`<form novalidate><div data-form-alert style="margin-bottom:10px"></div>${loginFields()}
      ${selectField({ name: 'role', label: 'Role', options: STAFF_ROLES.map((r) => ({ value: r, label: ROLE_NAMES[r] })) })}
      ${serverCheckToggle()}</form>`,
    footer: html`<button class="btn btn-ghost" data-close>Cancel</button><button class="btn btn-primary" data-save>Create login</button>`
  });
  wireForm(modal, '/api/users', { ...LOGIN_RULES, role: ['required'] }, (values) => values,
    (saved) => ['Login created', `${saved.fullName} can sign in as "${saved.username}" (${ROLE_NAMES[saved.role].toLowerCase()}).`]);
}

function openCoachForm() {
  const modal = openModal({
    title: 'Register a coach',
    subtitle: 'Creates a COACH login and the coach profile in one step.',
    body: html`<form novalidate><div data-form-alert style="margin-bottom:10px"></div>${loginFields()}
      <div class="form-row">
        ${field({ name: 'level', label: 'Level', placeholder: 'e.g. Advanced' })}
        ${field({ name: 'hourlyRate', label: 'Hourly rate', suffix: '€', attrs: 'inputmode="decimal"' })}
      </div>
      ${serverCheckToggle()}</form>`,
    footer: html`<button class="btn btn-ghost" data-close>Cancel</button><button class="btn btn-primary" data-save>Register coach</button>`
  });
  wireForm(modal, '/api/coaches', { ...LOGIN_RULES, level: ['required', ['max', 30]], hourlyRate: ['required', 'money', 'positive'] },
    (values) => ({ ...values, hourlyRate: jsonValue(values.hourlyRate) }),
    (saved) => ['Coach registered', `${saved.fullName} · ${saved.level} · ${money(saved.hourlyRate)} per hour.`]);
}

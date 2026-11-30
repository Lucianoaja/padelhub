// Members: search and filter the list, open a member to see their account, record payments,
// and (reception) register, edit or deactivate members.
import { api } from '../api.js';
import {
  html, icon, money, dayLabel, dateTimeLabel, avatar, toast, toastError, openModal, confirmDialog, withLoading,
  emptyState, errorState, skeletonCards, field, selectField, checkForm, showApiError, serverCheckToggle, parseDay
} from '../ui.js';
import { can, view, refreshPage, openPaymentModal, invoiceStatusPill, INVOICE_TYPES } from './common.js';

const page = { members: [], plans: [], accounts: null, search: '', plan: 'All' };

export async function renderMembers() {
  view.innerHTML = html`<div class="stack">${skeletonCards(1, 52)}${skeletonCards(1, 380)}</div>`;
  try {
    const [members, plans] = await Promise.all([api.get('/api/members'), api.get('/api/plans')]);
    page.members = members;
    page.plans = plans;
    page.accounts = null;
    if (can('balances')) {
      const accounts = await Promise.all(members.map((m) => api.get(`/api/members/${m.id}/invoices`)));
      page.accounts = new Map(accounts.map((account) => [account.memberId, account]));
    }
    draw();
  } catch (error) {
    view.innerHTML = errorState(error);
  }
}

function draw() {
  view.innerHTML = html`
    <div class="section-head">
      <div class="row wrap">
        <div class="input-group" style="width:280px">
          <input class="input" id="member-search" placeholder="Search by name, code or e-mail" value="${page.search}" style="height:38px">
          <span class="suffix">${icon('search', 'icon-sm')}</span>
        </div>
        <div class="segmented" id="plan-filter">
          ${['All', ...page.plans.map((p) => p.name)].map((name) => html`<button class="${page.plan === name ? 'active' : ''}" data-plan="${name}">${name}</button>`)}
        </div>
      </div>
      ${can('registerMembers') ? html`<button class="btn btn-primary" id="register-member">${icon('plus', 'icon-sm')} Register member</button>` : ''}
    </div>
    <section class="card">
      <div class="table-wrap"><table class="table">
        <thead><tr><th>Member</th><th>Plan</th><th>E-mail</th><th>Phone</th><th>Joined</th><th>Status</th>
          ${page.accounts ? html`<th class="right">Balance</th>` : ''}</tr></thead>
        <tbody id="member-rows"></tbody>
      </table></div>
    </section>`;
  drawRows();

  view.querySelector('#member-search').addEventListener('input', (event) => {
    page.search = event.target.value;
    drawRows();
  });
  view.querySelectorAll('[data-plan]').forEach((button) => button.addEventListener('click', () => {
    page.plan = button.dataset.plan;
    view.querySelectorAll('[data-plan]').forEach((b) => b.classList.toggle('active', b === button));
    drawRows();
  }));
  const register = view.querySelector('#register-member');
  if (register) register.addEventListener('click', () => openMemberForm(null));
  view.querySelector('#member-rows').addEventListener('click', (event) => {
    const row = event.target.closest('[data-member]');
    if (row) openMemberDrawer(page.members.find((m) => m.id === Number(row.dataset.member)));
  });
}

function drawRows() {
  const text = page.search.trim().toLowerCase();
  const shown = page.members.filter((m) => (page.plan === 'All' || m.planName === page.plan)
    && (!text || `${m.fullName} ${m.memberCode} ${m.email} ${m.username}`.toLowerCase().includes(text)));
  const columns = page.accounts ? 7 : 6;
  view.querySelector('#member-rows').innerHTML = shown.length === 0
    ? html`<tr><td colspan="${columns}">${emptyState('search', 'No member matches', 'Try another name or plan.')}</td></tr>`
    : html`${shown.map((m) => {
      const account = page.accounts ? page.accounts.get(m.id) : null;
      return html`<tr class="clickable" data-member="${m.id}">
        <td><div class="person">${avatar(m.fullName)}<div><b>${m.fullName}</b><span class="small muted">${m.memberCode} · ${m.username}</span></div></div></td>
        <td><span class="badge">${m.planName}</span></td>
        <td class="muted">${m.email}</td>
        <td class="muted num">${m.phone}</td>
        <td class="muted">${dayLabel(m.joinDate)}</td>
        <td>${m.active ? html`<span class="pill pill-good">Active</span>` : html`<span class="pill">Deactivated</span>`}</td>
        ${account ? html`<td class="right num"><b style="${Number(account.outstandingBalance) > 0 ? 'color:var(--bad-ink)' : ''}">${money(account.outstandingBalance)}</b></td>` : ''}
      </tr>`;
    })}`;
}

// ---------- One member ----------

async function openMemberDrawer(member) {
  const drawer = openModal({ drawer: true, title: member.fullName, subtitle: `${member.memberCode} · ${member.planName} plan`, body: skeletonCards(3, 80) });

  async function fill() {
    let account = null;
    try {
      if (can('balances')) account = await api.get(`/api/members/${member.id}/invoices`);
    } catch (error) {
      drawer.body.innerHTML = errorState(error);
      return;
    }
    drawer.body.innerHTML = html`
      <div class="row">${avatar(member.fullName, 'avatar-lg')}
        <div><h2>${member.fullName}</h2><div class="row" style="gap:6px;margin-top:4px"><span class="badge">${member.memberCode}</span>
          ${member.active ? html`<span class="pill pill-good">Active</span>` : html`<span class="pill">Deactivated</span>`}</div></div></div>
      <dl class="kv">
        <dt>Username</dt><dd>${member.username}</dd><dt>E-mail</dt><dd>${member.email}</dd>
        <dt>Phone</dt><dd>${member.phone}</dd><dt>Member since</dt><dd>${dayLabel(member.joinDate)} ${parseDay(member.joinDate).getFullYear()}</dd>
        <dt>Plan</dt><dd>${member.planName}</dd>
      </dl>
      ${can('registerMembers') ? html`<div class="row">
        <button class="btn btn-ghost btn-sm" data-edit>${icon('edit', 'icon-sm')} Edit details</button>
        ${member.active ? html`<button class="btn btn-danger btn-sm" data-deactivate>${icon('lock', 'icon-sm')} Deactivate</button>` : ''}</div>` : ''}
      ${account ? accountSection(account) : html`<p class="small muted">${icon('lock', 'icon-sm')} Your role cannot see members' invoices.</p>`}`;

    const edit = drawer.body.querySelector('[data-edit]');
    if (edit) edit.addEventListener('click', () => {
      drawer.close();
      openMemberForm(member);
    });
    const deactivate = drawer.body.querySelector('[data-deactivate]');
    if (deactivate) deactivate.addEventListener('click', async () => {
      if (!(await confirmDialog({ title: `Deactivate ${member.fullName}?`, danger: true, confirmLabel: 'Deactivate',
        message: 'They can no longer sign in or be added to bookings. Their reservations and invoices are kept.' }))) return;
      try {
        await api.delete(`/api/members/${member.id}`);
        toast('Member deactivated', `${member.fullName} can no longer sign in. Nothing was deleted.`);
        drawer.close();
        refreshPage();
      } catch (error) {
        toastError(error);
      }
    });
    drawer.body.querySelectorAll('[data-pay]').forEach((button) => button.addEventListener('click', () => {
      const invoice = account.invoices.find((i) => i.id === Number(button.dataset.pay));
      openPaymentModal(invoice, member.fullName, () => {
        fill();
        refreshPage();
      });
    }));
  }
  fill();
}

function accountSection(account) {
  return html`
    <div class="grid grid-3" style="gap:10px">
      <div class="card tile" style="padding:12px 14px"><span class="tile-label">To pay</span><b class="num" style="font-size:20px;${Number(account.outstandingBalance) > 0 ? 'color:var(--bad-ink)' : ''}">${money(account.outstandingBalance)}</b></div>
      <div class="card tile" style="padding:12px 14px"><span class="tile-label">Invoiced</span><b class="num" style="font-size:20px">${money(account.totalInvoiced)}</b></div>
      <div class="card tile" style="padding:12px 14px"><span class="tile-label">Paid</span><b class="num" style="font-size:20px">${money(account.totalPaid)}</b></div>
    </div>
    <section class="card">
      <div class="card-head"><h3>${icon('receipt', 'icon-sm')} Invoices</h3><span class="small muted">refunded ${money(account.totalRefunded)}</span></div>
      ${account.invoices.length === 0 ? emptyState('receipt', 'No invoices') : html`<div class="list">${account.invoices.map((invoice) => html`
        <div class="list-item">
          <div class="grow">
            <div class="title">#${invoice.id} · ${INVOICE_TYPES[invoice.type]} <span class="muted small">for reservation ${invoice.reservationId || '-'}</span></div>
            <div class="sub">${dateTimeLabel(invoice.issuedAt)} · ${money(invoice.amount)}${invoice.payments.length ? ` · ${invoice.payments.length} payment${invoice.payments.length === 1 ? '' : 's'}` : ''}</div>
          </div>
          ${invoiceStatusPill(invoice)}
          ${can('payments') && invoice.payable && Number(invoice.outstanding) > 0
            ? html`<button class="btn btn-primary btn-xs" data-pay="${invoice.id}">${icon('euro', 'icon-sm')} ${money(invoice.outstanding)}</button>` : ''}
        </div>`)}</div>`}
    </section>
    ${can('payments') ? '' : html`<p class="small muted">Payments are recorded by the reception desk.</p>`}`;
}

// ---------- Register or edit a member (reception) ----------

function openMemberForm(member) {
  const isNew = member === null;
  const planOptions = page.plans.map((p) => ({ value: p.id, label: `${p.name} · ${money(p.monthlyFee)}/month` }));
  const modal = openModal({
    title: isNew ? 'Register a member' : `Edit ${member.fullName}`,
    subtitle: isNew ? 'They get the next member code and can sign in straight away.' : `${member.memberCode} · the username cannot change`,
    body: html`<form id="member-form" novalidate>
      <div data-form-alert style="margin-bottom:10px"></div>
      ${isNew ? html`<div class="form-row">
        ${field({ name: 'username', label: 'Username', placeholder: 'e.g. jdoe', attrs: 'autocomplete="off"' })}
        ${field({ name: 'password', label: 'Password', type: 'password', hint: 'At least 6 characters', attrs: 'autocomplete="new-password"' })}
      </div>` : ''}
      ${field({ name: 'fullName', label: 'Full name', value: isNew ? '' : member.fullName })}
      <div class="form-row">
        ${field({ name: 'email', label: 'E-mail', type: 'email', value: isNew ? '' : member.email, placeholder: 'name@example.com' })}
        ${field({ name: 'phone', label: 'Phone', value: isNew ? '' : member.phone, placeholder: '+34 600 000 000' })}
      </div>
      ${selectField({ name: 'planId', label: 'Membership plan', options: planOptions, value: isNew ? page.plans[0].id : member.planId })}
      ${serverCheckToggle()}
    </form>`,
    footer: html`<button class="btn btn-ghost" data-close>Cancel</button>
      <button class="btn btn-primary" id="save-member">${isNew ? 'Register member' : 'Save changes'}</button>`
  });

  const form = modal.body.querySelector('#member-form');
  const save = modal.foot.querySelector('#save-member');
  // The same limits as the @NotBlank / @Size / @Email annotations on CreateMemberRequest
  const rules = {
    fullName: ['required', ['max', 100]], email: ['required', 'email', ['max', 100]], phone: ['required', ['max', 20]], planId: ['required']
  };
  if (isNew) {
    rules.username = ['required', ['min', 3], ['max', 50]];
    rules.password = ['required', ['min', 6], ['max', 100]];
  }
  const submit = () => withLoading(save, async () => {
    const values = checkForm(form, rules);
    if (!values) return;
    const body = { ...values, planId: values.planId ? Number(values.planId) : null };
    try {
      const saved = isNew ? await api.post('/api/members', body) : await api.put(`/api/members/${member.id}`, body);
      toast(isNew ? 'Member registered' : 'Member updated',
        isNew ? `${saved.fullName} is ${saved.memberCode}. They can sign in as "${saved.username}".` : `${saved.fullName} · ${saved.planName} plan`);
      modal.close();
      refreshPage();
    } catch (error) {
      // "Username 'x' is already taken" (409) belongs under the username field
      if (error.status === 409 && error.message.startsWith('Username')) error.fieldErrors.username = error.message;
      showApiError(form, error);
    }
  });
  save.addEventListener('click', submit);
  form.addEventListener('submit', (event) => {
    event.preventDefault();
    submit();
  });
}

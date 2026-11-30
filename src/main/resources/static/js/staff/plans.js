// Membership plans: everybody on the staff can read them; the manager creates, changes and deletes them.
import { api } from '../api.js';
import {
  html, icon, money, percent, toast, toastError, openModal, confirmDialog, withLoading, errorState, skeletonCards,
  field, checkForm, showApiError, serverCheckToggle, jsonValue
} from '../ui.js';
import { can, view, refreshPage } from './common.js';

export async function renderPlans() {
  view.innerHTML = html`<div class="grid grid-3">${skeletonCards(3, 320)}</div>`;
  try {
    const [plans, members] = await Promise.all([api.get('/api/plans'), api.get('/api/members')]);
    const membersOf = (plan) => members.filter((m) => m.planId === plan.id).length;
    // Only one plan can be "most popular": with a tie, no plan gets the label
    const most = Math.max(...plans.map(membersOf));
    const mostPopular = plans.filter((p) => membersOf(p) === most).length === 1 ? most : -1;

    view.innerHTML = html`
      <div class="section-head">
        <p>A member's plan decides their discount on every court, how many days ahead they can book and how many bookings they get each month.</p>
        ${can('plans') ? html`<button class="btn btn-primary" id="add-plan">${icon('plus', 'icon-sm')} New plan</button>` : ''}
      </div>
      <div class="grid grid-3">${plans.map((plan) => html`
        <article class="card plan-card ${membersOf(plan) === mostPopular && mostPopular > 0 ? 'featured' : ''}">
          <div class="row-between"><h2>${plan.name}</h2>
            ${membersOf(plan) === mostPopular && mostPopular > 0 ? html`<span class="pill pill-lime plain">Most popular</span>` : ''}</div>
          <div class="price num">${money(plan.monthlyFee)} <small>/ month</small></div>
          <ul>
            <li>${icon('check', 'icon-sm')} ${percent(plan.discountPercent)} off every court booking</li>
            <li>${icon('check', 'icon-sm')} Book up to ${plan.advanceBookingDays} days ahead</li>
            <li>${icon('check', 'icon-sm')} ${plan.monthlyBookingQuota} court bookings a month</li>
          </ul>
          <div class="row-between" style="margin-top:auto;padding-top:10px;border-top:1px solid var(--line-2)">
            <span class="small muted">${icon('users', 'icon-sm')} ${membersOf(plan)} member${membersOf(plan) === 1 ? '' : 's'}</span>
            ${can('plans') ? html`<span class="row" style="gap:6px">
              <button class="btn btn-ghost btn-xs" data-edit="${plan.id}">${icon('edit', 'icon-sm')} Edit</button>
              <button class="btn btn-danger btn-xs" data-delete="${plan.id}">${icon('trash', 'icon-sm')} Delete</button></span>` : ''}
          </div>
        </article>`)}</div>`;

    const add = view.querySelector('#add-plan');
    if (add) add.addEventListener('click', () => openPlanForm(null));
    view.querySelectorAll('[data-edit]').forEach((button) => button.addEventListener('click', () => {
      openPlanForm(plans.find((p) => p.id === Number(button.dataset.edit)));
    }));
    view.querySelectorAll('[data-delete]').forEach((button) => button.addEventListener('click', () => {
      deletePlan(plans.find((p) => p.id === Number(button.dataset.delete)));
    }));
  } catch (error) {
    view.innerHTML = errorState(error);
  }
}

async function deletePlan(plan) {
  if (!(await confirmDialog({ title: `Delete the ${plan.name} plan?`, danger: true, confirmLabel: 'Delete plan',
    message: 'A plan can only be deleted when no member uses it. The deletion is saved in the audit log.' }))) return;
  try {
    await api.delete(`/api/plans/${plan.id}`);
    toast('Plan deleted', `${plan.name} no longer exists.`);
    refreshPage();
  } catch (error) {
    // e.g. 409 "Plan 'Standard' still has members. Move them to another plan first"
    toastError(error, 'Plan not deleted');
  }
}

function openPlanForm(plan) {
  const isNew = plan === null;
  const value = (key, fallback) => (isNew ? fallback : String(plan[key]));
  const modal = openModal({
    title: isNew ? 'New membership plan' : `Edit ${plan.name}`,
    subtitle: 'Every change is saved in the audit log with the old and the new values.',
    body: html`<form id="plan-form" novalidate>
      <div data-form-alert style="margin-bottom:10px"></div>
      <div class="form-row">
        ${field({ name: 'name', label: 'Name', value: value('name', ''), placeholder: 'e.g. Gold' })}
        ${field({ name: 'monthlyFee', label: 'Monthly fee', value: isNew ? '' : Number(plan.monthlyFee).toFixed(2), suffix: '€', attrs: 'inputmode="decimal"' })}
      </div>
      <div class="form-row">
        ${field({ name: 'monthlyBookingQuota', label: 'Bookings a month', value: value('monthlyBookingQuota', ''), attrs: 'inputmode="numeric"' })}
        ${field({ name: 'advanceBookingDays', label: 'Days ahead', value: value('advanceBookingDays', ''), suffix: 'days', attrs: 'inputmode="numeric"' })}
      </div>
      ${field({ name: 'discountPercent', label: 'Discount on court bookings', value: value('discountPercent', '0'), suffix: '%', hint: 'Between 0 and 100, at most 2 decimals', attrs: 'inputmode="decimal"' })}
      ${serverCheckToggle()}
    </form>`,
    footer: html`<button class="btn btn-ghost" data-close>Cancel</button><button class="btn btn-primary" id="save-plan">${isNew ? 'Create plan' : 'Save changes'}</button>`
  });
  const form = modal.body.querySelector('#plan-form');
  const save = modal.foot.querySelector('#save-plan');
  save.addEventListener('click', () => withLoading(save, async () => {
    // Format only; the range of the discount (0-100) is left to the server's @DecimalMax
    const values = checkForm(form, {
      name: ['required', ['max', 50]], monthlyFee: ['required', 'money', 'positive'],
      monthlyBookingQuota: ['required', 'integer', 'positive'], advanceBookingDays: ['required', 'integer', 'positive'],
      discountPercent: ['required', 'money']
    });
    if (!values) return;
    const body = {
      name: values.name,
      monthlyFee: jsonValue(values.monthlyFee),
      monthlyBookingQuota: jsonValue(values.monthlyBookingQuota),
      advanceBookingDays: jsonValue(values.advanceBookingDays),
      discountPercent: jsonValue(values.discountPercent)
    };
    try {
      const saved = isNew ? await api.post('/api/plans', body) : await api.put(`/api/plans/${plan.id}`, body);
      toast(isNew ? 'Plan created' : 'Plan saved', `${saved.name}: ${money(saved.monthlyFee)} a month, ${percent(saved.discountPercent)} off.`);
      modal.close();
      refreshPage();
    } catch (error) {
      showApiError(form, error);
    }
  }));
}

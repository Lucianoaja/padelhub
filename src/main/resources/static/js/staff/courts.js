// Courts and prices: status for reception and manager, name and base price for the manager.
// The slot price on each card comes from the server: Court.calculateBasePrice() is different for
// IndoorCourt (full price) and OutdoorCourt (20% cheaper). That is polymorphism, visible in the UI.
import { api } from '../api.js';
import {
  html, raw, icon, money, toast, toastError, openModal, withLoading, errorState, skeletonCards, field,
  checkForm, showApiError, serverCheckToggle, segmentedInput, jsonValue
} from '../ui.js';
import { can, view, refreshPage } from './common.js';

const STATUSES = [
  { value: 'AVAILABLE', label: 'Available' }, { value: 'MAINTENANCE', label: 'Maintenance' }, { value: 'CLOSED_WEATHER', label: 'Weather' }
];

// A padel court seen from above: walls, net in the middle, service lines and the centre line
const COURT_DRAWING = raw(`<svg viewBox="0 0 150 72" fill="none" aria-hidden="true">
  <rect x="2" y="2" width="146" height="68" rx="3" stroke="rgba(255,255,255,.9)" stroke-width="2"/>
  <path d="M24 2v68M126 2v68M24 36h102" stroke="rgba(255,255,255,.6)" stroke-width="1.5"/>
  <path d="M75 -2v76" stroke="#fff" stroke-width="3"/></svg>`);

export async function renderCourts() {
  view.innerHTML = html`<div class="grid grid-3">${skeletonCards(6, 250)}</div>`;
  try {
    const courts = await api.get('/api/courts');
    view.innerHTML = html`
      <div class="section-head">
        <p>Outdoor courts cost 20% less than indoor ones. From 18:00 every slot costs 25% more, and members get their plan discount.</p>
        ${can('prices') ? html`<button class="btn btn-primary" id="add-court">${icon('plus', 'icon-sm')} Add court</button>` : ''}
      </div>
      <div class="grid grid-3">${courts.map(courtCard)}</div>`;

    const add = view.querySelector('#add-court');
    if (add) add.addEventListener('click', () => openCourtForm(null));
    view.querySelectorAll('[data-edit]').forEach((button) => button.addEventListener('click', () => {
      openCourtForm(courts.find((c) => c.id === Number(button.dataset.edit)));
    }));
    view.querySelectorAll('[data-status-for]').forEach((group) => group.addEventListener('click', (event) => {
      const choice = event.target.closest('button[data-value]');
      if (choice) changeStatus(courts.find((c) => c.id === Number(group.dataset.statusFor)), choice.dataset.value);
    }));
  } catch (error) {
    view.innerHTML = errorState(error);
  }
}

function courtCard(court) {
  const outdoor = court.type === 'OUTDOOR';
  return html`<article class="card court-card">
    <div class="court-art-mini ${outdoor ? 'outdoor' : ''} ${court.bookable ? '' : 'off'}">
      <span class="badge">${icon(outdoor ? 'sun' : 'roof', 'icon-sm')} ${outdoor ? 'Outdoor' : 'Indoor'}</span>${COURT_DRAWING}
    </div>
    <div class="card-body">
      <div class="row-between"><h3>${court.name}</h3>${statusPillFor(court.status)}</div>
      <dl class="kv" style="grid-template-columns:1fr auto">
        <dt>Base price</dt><dd class="num">${money(court.basePricePerSlot)}</dd>
        <dt>Slot price ${outdoor ? '(−20% outdoor)' : '(indoor, full price)'}</dt><dd class="num">${money(court.slotPrice)}</dd>
      </dl>
      ${can('courtStatus') ? html`<div><span class="label">Status</span>
        <div class="segmented block" data-status-for="${court.id}" style="margin-top:6px">
          ${STATUSES.map((s) => html`<button type="button" data-value="${s.value}" class="${court.status === s.value ? 'active' : ''}">${s.label}</button>`)}
        </div></div>` : ''}
      ${can('prices') ? html`<button class="btn btn-ghost btn-sm" data-edit="${court.id}" style="align-self:flex-start">${icon('edit', 'icon-sm')} Edit name and price</button>` : ''}
    </div>
  </article>`;
}

function statusPillFor(status) {
  if (status === 'AVAILABLE') return html`<span class="pill pill-good">Available</span>`;
  if (status === 'MAINTENANCE') return html`<span class="pill pill-warn">Maintenance</span>`;
  return html`<span class="pill pill-warn">Closed: weather</span>`;
}

async function changeStatus(court, status) {
  if (status === court.status) return;
  try {
    // An indoor court cannot close for weather: the server answers 400, because IndoorCourt.isAffectedByWeather() is false
    const updated = await api.patch(`/api/courts/${court.id}/status`, { status });
    toast('Status changed', `${updated.name} is now ${STATUSES.find((s) => s.value === status).label.toLowerCase()}.`);
  } catch (error) {
    toastError(error, 'Status not changed');
  }
  refreshPage();
}

function openCourtForm(court) {
  const isNew = court === null;
  const modal = openModal({
    title: isNew ? 'Add a court' : `Edit ${court.name}`,
    subtitle: isNew ? 'The type decides which Java class is created: IndoorCourt or OutdoorCourt.' : 'A price change is saved in the audit log.',
    body: html`<form id="court-form" novalidate>
      <div data-form-alert style="margin-bottom:10px"></div>
      ${field({ name: 'name', label: 'Name', value: isNew ? '' : court.name, placeholder: 'e.g. Indoor 5' })}
      ${isNew ? html`<div class="field"><span class="label">Type</span>${segmentedInput('type', [{ value: 'INDOOR', label: 'Indoor' }, { value: 'OUTDOOR', label: 'Outdoor (−20%)' }], 'INDOOR')}<span class="field-error"></span></div>` : ''}
      ${field({ name: 'basePricePerSlot', label: 'Base price per 90-minute slot', value: isNew ? '24.00' : Number(court.basePricePerSlot).toFixed(2), suffix: '€', attrs: 'inputmode="decimal"' })}
      ${serverCheckToggle()}
    </form>`,
    footer: html`<button class="btn btn-ghost" data-close>Cancel</button><button class="btn btn-primary" id="save-court">${isNew ? 'Add court' : 'Save'}</button>`
  });
  const form = modal.body.querySelector('#court-form');
  const save = modal.foot.querySelector('#save-court');
  save.addEventListener('click', () => withLoading(save, async () => {
    const values = checkForm(form, { name: ['required', ['max', 50]], basePricePerSlot: ['required', 'money', 'positive'] });
    if (!values) return;
    const body = { ...values, basePricePerSlot: jsonValue(values.basePricePerSlot) };
    try {
      const saved = isNew ? await api.post('/api/courts', body) : await api.put(`/api/courts/${court.id}`, body);
      toast(isNew ? 'Court added' : 'Court saved', `${saved.name}: ${money(saved.slotPrice)} per slot.`);
      modal.close();
      refreshPage();
    } catch (error) {
      showApiError(form, error);
    }
  }));
}

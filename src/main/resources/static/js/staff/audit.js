// Audit log (manager): every money change with who, what, the old and the new value, and when.
import { api } from '../api.js';
import { html, icon, avatar, dayLabel, timeLabel, emptyState, errorState, skeletonCards } from '../ui.js';
import { view } from './common.js';

// The filter buttons group the AuditAction enum values
const FILTERS = [
  { label: 'All', actions: null },
  { label: 'Payments', actions: ['PAYMENT_RECORDED'] },
  { label: 'Refunds and fees', actions: ['REFUND_ISSUED', 'CANCELLATION_FEE_ISSUED'] },
  { label: 'Prices and plans', actions: ['COURT_CREATED', 'COURT_PRICE_CHANGED', 'PLAN_CREATED', 'PLAN_CHANGED', 'PLAN_DELETED'] },
  { label: 'Payouts', actions: ['PAYOUT_CREATED'] }
];

const ACTION_ICONS = {
  PAYMENT_RECORDED: 'card', REFUND_ISSUED: 'refresh', CANCELLATION_FEE_ISSUED: 'receipt', COURT_CREATED: 'court',
  COURT_PRICE_CHANGED: 'court', PLAN_CREATED: 'tag', PLAN_CHANGED: 'tag', PLAN_DELETED: 'trash', PAYOUT_CREATED: 'euro'
};

let chosen = 'All';
let search = '';

/** PAYMENT_RECORDED -> "Payment recorded" */
function readable(action) {
  const words = action.replaceAll('_', ' ').toLowerCase();
  return words.charAt(0).toUpperCase() + words.substring(1);
}

export async function renderAudit() {
  view.innerHTML = html`<div class="stack">${skeletonCards(1, 50)}${skeletonCards(1, 400)}</div>`;
  let rows;
  try {
    rows = await api.get('/api/audit-log');
  } catch (error) {
    view.innerHTML = errorState(error);
    return;
  }

  view.innerHTML = html`
    <div class="section-head">
      <div class="segmented" id="audit-filter">${FILTERS.map((f) => html`<button class="${f.label === chosen ? 'active' : ''}" data-filter="${f.label}">${f.label}</button>`)}</div>
      <div class="input-group" style="width:260px">
        <input class="input" id="audit-search" placeholder="Search user or value" value="${search}" style="height:38px">
        <span class="suffix">${icon('search', 'icon-sm')}</span>
      </div>
    </div>
    <section class="card"><div class="timeline" id="audit-rows"></div></section>
    <p class="small muted" style="margin-top:10px">The services write these rows (AuditService.record) in the same transaction as the change itself. Nobody can edit or delete them through the API.</p>`;

  function drawRows() {
    const filter = FILTERS.find((f) => f.label === chosen);
    const text = search.trim().toLowerCase();
    const shown = rows.filter((row) => (!filter.actions || filter.actions.includes(row.action))
      && (!text || `${row.username} ${row.oldValue} ${row.newValue} ${row.entityType}`.toLowerCase().includes(text)));
    view.querySelector('#audit-rows').innerHTML = shown.length === 0 ? emptyState('history', 'No changes match') : html`${shown.map((row) => html`
      <div class="tl-item">
        <div class="tl-time">${dayLabel(row.timestamp)}<br>${timeLabel(row.timestamp)}</div>
        <div class="tl-dot">${icon(ACTION_ICONS[row.action] || 'history', 'icon-sm')}</div>
        <div class="tl-body">
          <div class="what">${readable(row.action)} <span class="badge">${row.entityType} #${row.entityId}</span>
            <span class="row small muted" style="gap:6px;font-weight:500">by ${row.username ? html`${avatar(row.username, 'avatar-sm')} ${row.username}` : 'the system'}</span></div>
          <div class="change">${row.oldValue ? html`<span class="old">${row.oldValue}</span>${icon('arrow', 'icon-sm')}` : ''}
            ${row.newValue ? html`<span class="new">${row.newValue}</span>` : html`<span class="muted">(deleted)</span>`}</div>
        </div>
      </div>`)}`;
  }
  drawRows();

  view.querySelectorAll('[data-filter]').forEach((button) => button.addEventListener('click', () => {
    chosen = button.dataset.filter;
    view.querySelectorAll('[data-filter]').forEach((b) => b.classList.toggle('active', b === button));
    drawRows();
  }));
  view.querySelector('#audit-search').addEventListener('input', (event) => {
    search = event.target.value;
    drawRows();
  });
}

// Pieces shared by the pages of the staff console: who is signed in, what their role may do,
// and the dialogs that several pages open (a reservation's details, recording a payment).
import { api, requireRole } from '../api.js';
import {
  html, icon, money, longDayLabel, timeLabel, avatar, typeClass, statusPill, toast, toastError,
  openModal, confirmDialog, withLoading, field, checkForm, showApiError, serverCheckToggle, segmentedInput, jsonValue
} from '../ui.js';

export const user = requireRole('RECEPTIONIST', 'MANAGER', 'ADMIN', 'COACH');

/**
 * What each role may do, used only to decide which buttons to show.
 * The services check the same rules again (RoleCheck.requireRole), so hiding a button is not the security:
 * a forbidden request would still get 403 from the server.
 */
const ALLOWED = {
  book: ['RECEPTIONIST'],
  attendance: ['RECEPTIONIST'],
  cancel: ['RECEPTIONIST'],
  payments: ['RECEPTIONIST'],
  registerMembers: ['RECEPTIONIST'],
  balances: ['RECEPTIONIST', 'MANAGER'],
  courtStatus: ['RECEPTIONIST', 'MANAGER'],
  prices: ['MANAGER'],
  plans: ['MANAGER'],
  payouts: ['MANAGER'],
  audit: ['MANAGER'],
  reminders: ['RECEPTIONIST', 'MANAGER'],
  users: ['ADMIN']
};

export function can(action) {
  return Boolean(user) && ALLOWED[action].includes(user.role);
}

export const ROLE_NAMES = {
  RECEPTIONIST: 'Reception', MANAGER: 'Manager', ADMIN: 'Administrator', COACH: 'Coach', MEMBER: 'Member'
};

export const view = document.getElementById('view');

// main.js tells us how to draw the current page again after a change
let redraw = () => {};
export function setRedraw(handler) {
  redraw = handler;
}
export function refreshPage() {
  redraw();
}

/** Text for the invoices a cancellation or a no-show created, e.g. "fees €14.25, refunds €7.14". */
export function describeIssued(invoices) {
  const total = (type) => invoices.filter((i) => i.type === type).reduce((sum, i) => sum + Number(i.amount), 0);
  const parts = [];
  if (total('CANCELLATION_FEE') > 0) parts.push(`fees ${money(total('CANCELLATION_FEE'))}`);
  if (total('REFUND') > 0) parts.push(`refunds ${money(total('REFUND'))}`);
  return parts.length ? `Issued ${parts.join(', ')}.` : 'No fee for anyone.';
}

// ---------- Reservation details (side drawer) ----------

export function openReservationDrawer(reservation) {
  const start = new Date(reservation.startTime);
  const started = start <= new Date();
  const confirmed = reservation.status === 'CONFIRMED';
  const ownLesson = user.role === 'COACH' && reservation.coachName === user.fullName;
  const canMarkAttendance = confirmed && started && (can('attendance') || ownLesson);
  const canCancel = confirmed && !started && (can('cancel') || ownLesson);
  const isPaid = (p) => Number(p.amountPaid) >= Number(p.shareAmount);

  const drawer = openModal({
    drawer: true,
    title: `${reservation.type} #${reservation.id}`,
    subtitle: `${reservation.courtName} · ${longDayLabel(reservation.startTime)} · ${timeLabel(reservation.startTime)}–${timeLabel(reservation.endTime)}`,
    body: html`
      <div class="row wrap">${statusPill(reservation.status)}
        <span class="badge ${typeClass(reservation.type)}"><span class="type-dot"></span>${reservation.type}</span></div>
      <dl class="kv">
        <dt>Court</dt><dd>${reservation.courtName}</dd>
        <dt>When</dt><dd>${longDayLabel(reservation.startTime)}, ${timeLabel(reservation.startTime)}–${timeLabel(reservation.endTime)}</dd>
        ${reservation.coachName ? html`<dt>Coach</dt><dd>${reservation.coachName}</dd>` : ''}
        <dt>Booked by</dt><dd>${reservation.createdBy}</dd>
        <dt>Total price</dt><dd class="num">${money(reservation.totalPrice)}</dd>
        <dt>Players</dt><dd>${reservation.players.length} of ${reservation.maxPlayers}</dd>
      </dl>
      <section class="card">
        <div class="card-head"><h3>${icon('users', 'icon-sm')} Players and their shares</h3>
          <span class="small muted">${reservation.players.filter(isPaid).length} of ${reservation.players.length} paid</span></div>
        ${reservation.players.length === 0 ? html`<div class="card-body small muted">Nobody has joined yet.</div>` : html`
        <table class="table"><tbody>${reservation.players.map((p) => html`<tr>
          <td><div class="person">${avatar(p.fullName, 'avatar-sm')}<div><b>${p.fullName}</b><span class="small muted">${p.memberCode}</span></div></div></td>
          <td class="right num">${money(p.shareAmount)}</td>
          <td class="right">${isPaid(p) ? html`<span class="pill pill-good">Paid</span>`
            : html`<span class="pill pill-warn">${money(Number(p.shareAmount) - Number(p.amountPaid))} due</span>`}</td>
        </tr>`)}</tbody></table>`}
      </section>
      ${canMarkAttendance ? html`<section class="stack" style="gap:10px">
        <div class="alert alert-info">${icon('info')}<div>It has started. Mark what happened: a no-show charges every player 100% of their share.</div></div>
        <div class="row"><button class="btn btn-primary" data-attendance="COMPLETED">${icon('check', 'icon-sm')} Mark completed</button>
          <button class="btn btn-danger" data-attendance="NO_SHOW">${icon('x', 'icon-sm')} No-show</button></div></section>` : ''}
      ${canCancel ? html`<section class="stack" style="gap:10px">
        <p class="small muted">${ownLesson ? 'A coach cancelling their own lesson is always free for the players.'
          : 'Free with 24 hours notice, 50% of each share later. Payments already made are refunded.'}</p>
        <div><button class="btn btn-danger" data-cancel>${icon('x', 'icon-sm')} Cancel reservation</button></div></section>` : ''}
      ${confirmed && !canMarkAttendance && !canCancel ? html`<p class="small muted">${icon('lock', 'icon-sm')}
        Only the reception desk, or the coach of a lesson, can change this reservation.</p>` : ''}`
  });

  drawer.body.querySelectorAll('[data-attendance]').forEach((button) => button.addEventListener('click', async () => {
    const status = button.dataset.attendance;
    if (status === 'NO_SHOW' && !(await confirmDialog({
      title: 'Mark as no-show?', danger: true, confirmLabel: 'Mark no-show',
      message: 'Every player gets a cancellation fee of 100% of their share, and anything they paid is refunded.'
    }))) return;
    await withLoading(button, async () => {
      try {
        await api.patch(`/api/reservations/${reservation.id}/attendance`, { status });
        toast(status === 'COMPLETED' ? 'Marked as completed' : 'Marked as no-show',
          status === 'COMPLETED' ? 'It now counts for coach payouts once it is fully paid.' : 'The no-show fees are on the players\' accounts.');
        drawer.close();
        refreshPage();
      } catch (error) {
        toastError(error);
      }
    });
  }));

  const cancelButton = drawer.body.querySelector('[data-cancel]');
  if (cancelButton) {
    cancelButton.addEventListener('click', async () => {
      if (!(await confirmDialog({
        title: 'Cancel this reservation?', danger: true, confirmLabel: 'Cancel reservation',
        message: 'The cancellation policy is applied to every player and the court becomes free again.'
      }))) return;
      await withLoading(cancelButton, async () => {
        try {
          const invoices = await api.post(`/api/reservations/${reservation.id}/cancel`);
          toast('Reservation cancelled', describeIssued(invoices));
          drawer.close();
          refreshPage();
        } catch (error) {
          toastError(error);
        }
      });
    });
  }
}

// ---------- Recording a payment ----------

export const PAYMENT_METHODS = [
  { value: 'CARD', label: 'Card' }, { value: 'CASH', label: 'Cash' }, { value: 'BANK_TRANSFER', label: 'Bank transfer' }
];

/** Reception records money received for one invoice. It never asks for more than the server would accept. */
export function openPaymentModal(invoice, memberName, onDone) {
  const modal = openModal({
    title: `Record a payment · invoice #${invoice.id}`,
    subtitle: `${memberName} still owes ${money(invoice.outstanding)} of ${money(invoice.amount)}`,
    body: html`<form id="payment-form" novalidate>
      <div data-form-alert style="margin-bottom:10px"></div>
      ${field({ name: 'amount', label: 'Amount received', value: Number(invoice.outstanding).toFixed(2), suffix: '€',
        hint: 'Partial payments are fine. More than is owed is refused by the server.', attrs: 'inputmode="decimal"' })}
      <div class="field"><span class="label">Method</span>${segmentedInput('method', PAYMENT_METHODS, 'CARD')}<span class="field-error"></span></div>
      ${serverCheckToggle()}
    </form>`,
    footer: html`<button class="btn btn-ghost" data-close>Cancel</button><button class="btn btn-primary" id="save-payment">Record payment</button>`
  });
  const form = modal.body.querySelector('#payment-form');
  const save = modal.foot.querySelector('#save-payment');
  const submit = () => withLoading(save, async () => {
    const values = checkForm(form, { amount: ['required', 'money', 'positive'] });
    if (!values) return;
    try {
      const updated = await api.post(`/api/invoices/${invoice.id}/payments`, { amount: jsonValue(values.amount), method: values.method });
      toast('Payment recorded', `${money(values.amount)} on invoice #${invoice.id}. Still owed: ${money(updated.outstanding)}. Saved in the audit log.`);
      modal.close();
      onDone();
    } catch (error) {
      showApiError(form, error);
    }
  });
  save.addEventListener('click', submit);
  form.addEventListener('submit', (event) => {
    event.preventDefault();
    submit();
  });
}

/** One row of invoices with its status pill (staff view of a member account). */
export function invoiceStatusPill(invoice) {
  if (invoice.type === 'REFUND') return html`<span class="pill pill-info">Refund</span>`;
  if (!invoice.payable) return html`<span class="pill">Replaced by fee</span>`;
  if (Number(invoice.outstanding) === 0) return html`<span class="pill pill-good">Paid</span>`;
  if (Number(invoice.paid) > 0) return html`<span class="pill pill-warn">Part paid</span>`;
  return html`<span class="pill pill-warn">Due</span>`;
}

export const INVOICE_TYPES = { CHARGE: 'Charge', CANCELLATION_FEE: 'Cancellation fee', REFUND: 'Refund' };


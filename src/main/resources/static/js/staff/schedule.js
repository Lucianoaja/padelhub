// Schedule: one day, every court and every 90-minute slot. Click a reservation for its details;
// the reception desk can click a free slot to book it for members.
import { api } from '../api.js';
import {
  html, icon, money, longDayLabel, timeLabel, today, addDays, typeClass, toast, openModal, withLoading,
  errorState, skeletonCards, selectField, showFieldErrors, clearErrors
} from '../ui.js';
import { can, view, openReservationDrawer, refreshPage } from './common.js';

let shownDay = today();

export async function renderSchedule() {
  view.innerHTML = html`
    <div class="section-head">
      <div class="row wrap">
        <button class="btn btn-ghost btn-icon btn-sm" data-move="-1" aria-label="Previous day">${icon('left', 'icon-sm')}</button>
        <input class="input" type="date" id="schedule-day" value="${shownDay}" style="width:170px;height:32px">
        <button class="btn btn-ghost btn-icon btn-sm" data-move="1" aria-label="Next day">${icon('right', 'icon-sm')}</button>
        <button class="btn btn-ghost btn-sm" data-today>Today</button>
        <h2 style="margin-left:6px">${longDayLabel(shownDay)}</h2>
      </div>
      <div class="legend">
        <span><i style="background:var(--type-booking)"></i>Court booking</span>
        <span><i style="background:var(--type-private)"></i>Private lesson</span>
        <span><i style="background:var(--type-clinic)"></i>Group clinic</span>
        <span><i class="lg-held"></i>Held</span><span><i class="lg-closed"></i>Closed</span>
      </div>
    </div>
    <div class="row wrap" id="day-summary" style="margin-bottom:14px"></div>
    <div class="card card-pad"><div class="slot-grid-wrap" id="schedule-grid">${skeletonCards(4, 60)}</div></div>
    ${can('book') ? html`<p class="small muted" style="margin-top:10px">${icon('info', 'icon-sm')} Click a free slot to book it for members. Reception has no plan limits.</p>` : ''}`;

  view.querySelectorAll('[data-move]').forEach((button) => button.addEventListener('click', () => {
    shownDay = addDays(shownDay, Number(button.dataset.move));
    renderSchedule();
  }));
  view.querySelector('[data-today]').addEventListener('click', () => {
    shownDay = today();
    renderSchedule();
  });
  view.querySelector('#schedule-day').addEventListener('change', (event) => {
    if (event.target.value) {
      shownDay = event.target.value;
      renderSchedule();
    }
  });

  const holder = view.querySelector('#schedule-grid');
  try {
    const courts = await api.get('/api/courts');
    const [reservations, ...timetables] = await Promise.all([
      api.get(`/api/reservations?date=${shownDay}`),
      ...courts.map((court) => api.get(`/api/courts/${court.id}/slots?date=${shownDay}`))
    ]);
    drawSummary(reservations);
    holder.innerHTML = grid(courts, timetables, reservations);
    holder.addEventListener('click', (event) => {
      const block = event.target.closest('[data-reservation]');
      if (block) {
        openReservationDrawer(reservations.find((r) => r.id === Number(block.dataset.reservation)));
        return;
      }
      const free = event.target.closest('[data-book]');
      if (free) {
        openBookForMembers(courts.find((c) => c.id === Number(free.dataset.court)), free.dataset.book);
      }
    });
  } catch (error) {
    holder.innerHTML = errorState(error);
  }
}

function drawSummary(reservations) {
  const active = reservations.filter((r) => r.status !== 'CANCELLED');
  const count = (type) => active.filter((r) => r.type === type).length;
  const revenue = active.reduce((total, r) => total + Number(r.totalPrice), 0);
  const cancelled = reservations.length - active.length;
  document.getElementById('day-summary').innerHTML = html`
    <span class="pill pill-dark plain">${active.length} reservations</span>
    <span class="pill plain"><i class="type-dot type-booking"></i> ${count('Court booking')} court bookings</span>
    <span class="pill plain"><i class="type-dot type-private"></i> ${count('Private lesson')} private lessons</span>
    <span class="pill plain"><i class="type-dot type-clinic"></i> ${count('Group clinic')} clinics</span>
    <span class="pill pill-good plain">${money(revenue)} booked</span>
    ${cancelled ? html`<span class="pill plain">${cancelled} cancelled</span>` : ''}`;
}

function grid(courts, timetables, reservations) {
  const columns = `76px repeat(${courts.length}, minmax(130px, 1fr))`;
  const header = courts.map((court) => html`<div class="sg-head">${court.name}
    <small>${icon(court.type === 'INDOOR' ? 'roof' : 'sun', 'icon-sm')} ${court.type === 'INDOOR' ? 'Indoor' : 'Outdoor'}
    ${court.bookable ? '' : html` · <span style="color:var(--warn-ink)">${court.status === 'MAINTENANCE' ? 'Maintenance' : 'Weather'}</span>`}</small></div>`);
  const rows = timetables[0].map((time, row) => html`
    <div class="sg-time">${timeLabel(time.startTime)}<small>to ${timeLabel(time.endTime)}</small></div>
    ${courts.map((court, col) => cell(court, timetables[col][row], reservations))}`);
  return html`<div class="slot-grid" style="grid-template-columns:${columns}"><div></div>${header}${rows}</div>`;
}

function cell(court, slot, reservations) {
  const reservation = reservations.find((r) => r.courtId === court.id && r.startTime === slot.startTime && r.status !== 'CANCELLED');
  if (reservation) {
    const paid = reservation.players.filter((p) => Number(p.amountPaid) >= Number(p.shareAmount)).length;
    const statusClass = reservation.status === 'COMPLETED' ? 'done' : reservation.status === 'NO_SHOW' ? 'noshow' : '';
    return html`<button class="slot slot-res ${typeClass(reservation.type)} ${statusClass}" data-reservation="${reservation.id}">
      <b>${reservation.coachName ? reservation.coachName : reservation.players[0] ? reservation.players[0].fullName : reservation.type}</b>
      <span class="meta"><span>${reservation.type === 'Court booking' ? `${reservation.players.length} players` : reservation.type}</span>
        <span>${reservation.status === 'CONFIRMED' ? `${paid}/${reservation.players.length} paid` : reservation.status === 'COMPLETED' ? 'Done' : 'No-show'}</span></span>
    </button>`;
  }
  if (slot.status === 'FREE') {
    return can('book')
      ? html`<button class="slot slot-free" data-book="${slot.startTime}" data-court="${court.id}"><b>Free</b><span class="plus">${icon('plus', 'icon-sm')} Book</span></button>`
      : html`<div class="slot slot-free"><b>Free</b></div>`;
  }
  if (slot.status === 'HELD') {
    return html`<div class="slot slot-held"><b>Held</b><span>until ${timeLabel(slot.heldUntil)}</span></div>`;
  }
  return html`<div class="slot slot-closed"><b>Closed</b><span>${court.bookable ? 'Past' : 'Not bookable'}</span></div>`;
}

// ---------- Reception books a court for members ----------

async function openBookForMembers(court, startTime) {
  const modal = openModal({
    title: `Book ${court.name}`,
    subtitle: `${longDayLabel(startTime)} at ${timeLabel(startTime)} · 1 to 4 players`,
    body: skeletonCards(2, 44)
  });
  let members;
  try {
    members = (await api.get('/api/members')).filter((m) => m.active);
  } catch (error) {
    modal.body.innerHTML = errorState(error);
    return;
  }
  const options = [{ value: '', label: '— nobody —' }, ...members.map((m) => ({ value: m.id, label: `${m.fullName} · ${m.memberCode} · ${m.planName}` }))];
  modal.body.innerHTML = html`<form id="staff-book" novalidate>
    <div data-form-alert style="margin-bottom:10px"></div>
    ${selectField({ name: 'player1', label: 'Player 1 (organiser: their plan discount is used)', options })}
    ${selectField({ name: 'player2', label: 'Player 2', options })}
    ${selectField({ name: 'player3', label: 'Player 3', options })}
    ${selectField({ name: 'player4', label: 'Player 4', options })}
  </form>`;
  modal.setFooter(html`<button class="btn btn-ghost" data-close>Cancel</button><button class="btn btn-primary" id="staff-book-save">Book court</button>`);

  const form = modal.body.querySelector('#staff-book');
  const save = modal.foot.querySelector('#staff-book-save');
  save.addEventListener('click', () => withLoading(save, async () => {
    const chosen = ['player1', 'player2', 'player3', 'player4'].map((name) => form.elements[name].value).filter(Boolean);
    if (!form.elements.player1.value) {
      showFieldErrors(form, { player1: 'Choose who is booking' });
      return;
    }
    clearErrors(form);
    try {
      // The same player twice is checked by the server ("Each player can only appear once")
      const booking = await api.post('/api/bookings', { courtId: court.id, startTime, playerMemberIds: chosen.map(Number) });
      toast('Court booked', `${money(booking.totalPrice)} shared by ${booking.players.length}: ${booking.players.map((p) => `${p.fullName.split(' ')[0]} ${money(p.shareAmount)}`).join(', ')}.`);
      modal.close();
      refreshPage();
    } catch (error) {
      showFieldErrors(form, {}, html`<span class="code">${error.status}</span>${error.message}`);
    }
  }));
}


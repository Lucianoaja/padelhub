// Coach pages: the lessons I teach (mark attendance, cancel) and the payouts the club made to me.
import { api } from '../api.js';
import {
  html, icon, money, dayLabel, timeLabel, dateTimeLabel, relativeDay, avatar, typeClass, typeIcon, statusPill,
  emptyState, errorState, skeletonCards
} from '../ui.js';
import { view, openReservationDrawer } from './common.js';

export async function renderMyLessons() {
  view.innerHTML = html`<div class="stack">${skeletonCards(4, 80)}</div>`;
  let lessons;
  try {
    lessons = await api.get('/api/me/reservations');
  } catch (error) {
    view.innerHTML = errorState(error);
    return;
  }
  const now = new Date();
  const waiting = lessons.filter((l) => l.status === 'CONFIRMED' && new Date(l.startTime) < now);
  const upcoming = lessons.filter((l) => l.status === 'CONFIRMED' && new Date(l.startTime) >= now);
  const finished = lessons.filter((l) => l.status !== 'CONFIRMED').reverse();

  const section = (title, list, emptyText) => html`<section class="card">
    <div class="card-head"><h2>${title}</h2><span class="small muted">${list.length}</span></div>
    ${list.length === 0 ? emptyState('calendar', emptyText) : html`<div class="list">${list.map(lessonRow)}</div>`}
  </section>`;

  view.innerHTML = html`<div class="stack">
    ${waiting.length ? html`<div class="alert alert-warn">${icon('alert')}<div><b>${waiting.length} lesson${waiting.length === 1 ? '' : 's'}</b>
      already started and still need${waiting.length === 1 ? 's' : ''} attendance. Click one to mark it.</div></div>` : ''}
    ${waiting.length ? section('Waiting for attendance', waiting, '') : ''}
    ${section('Upcoming', upcoming, 'No upcoming lessons')}
    ${section('Finished and cancelled', finished, 'Nothing yet')}
  </div>`;

  view.querySelectorAll('[data-reservation]').forEach((row) => row.addEventListener('click', () => {
    openReservationDrawer(lessons.find((l) => l.id === Number(row.dataset.reservation)));
  }));
}

function lessonRow(lesson) {
  return html`<div class="list-item ${typeClass(lesson.type)}" data-reservation="${lesson.id}" style="cursor:pointer">
    <span class="tile-icon" style="width:36px;height:36px;border-radius:10px;display:grid;place-items:center;background:var(--line-2);color:var(--type)">${typeIcon(lesson.type)}</span>
    <div class="grow"><div class="title">${lesson.type} · ${lesson.courtName}</div>
      <div class="sub">${relativeDay(lesson.startTime)}, ${dayLabel(lesson.startTime)} · ${timeLabel(lesson.startTime)}–${timeLabel(lesson.endTime)}
        · ${lesson.players.length} of ${lesson.maxPlayers} players</div></div>
    <div class="avatars">${lesson.players.map((p) => avatar(p.fullName, 'avatar-sm'))}</div>
    <b class="num" style="width:80px;text-align:right">${money(lesson.totalPrice)}</b>
    ${statusPill(lesson.status)}
  </div>`;
}

export async function renderMyPayouts() {
  view.innerHTML = html`<div class="stack">${skeletonCards(1, 120)}${skeletonCards(1, 260)}</div>`;
  let payouts;
  try {
    payouts = await api.get('/api/me/payouts');
  } catch (error) {
    view.innerHTML = errorState(error);
    return;
  }
  const total = payouts.reduce((sum, p) => sum + Number(p.amount), 0);
  view.innerHTML = html`
    <div class="grid grid-3">
      <div class="card tile"><span class="tile-label"><span class="tile-icon">${icon('euro')}</span>Paid to you so far</span>
        <span class="tile-value num">${money(total)}</span><span class="tile-sub">${payouts.length} payout${payouts.length === 1 ? '' : 's'}</span></div>
      <div class="card tile" style="grid-column:span 2"><span class="tile-label"><span class="tile-icon">${icon('info')}</span>How payouts work</span>
        <span class="tile-sub" style="font-size:13.5px">The manager pays a period with a rule chosen at that moment: a percentage of lesson revenue
          or a fee per hour taught. Only lessons that are completed and fully paid count, and each lesson is paid once.</span></div>
    </div>
    <section class="card" style="margin-top:18px">
      <div class="card-head"><h2>${icon('history')} My payouts</h2></div>
      ${payouts.length === 0 ? emptyState('euro', 'No payouts yet') : html`<div class="table-wrap"><table class="table">
        <thead><tr><th>Period</th><th>Rule</th><th>Created</th><th class="right">Amount</th></tr></thead>
        <tbody>${payouts.map((p) => html`<tr><td>${dayLabel(p.periodStart)} to ${dayLabel(p.periodEnd)}</td><td>${p.ruleUsed}</td>
          <td class="muted">${dateTimeLabel(p.createdAt)}</td><td class="right num"><b>${money(p.amount)}</b></td></tr>`)}</tbody>
      </table></div>`}
    </section>`;
}

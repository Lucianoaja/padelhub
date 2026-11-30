// Dashboard: today's numbers, the last and next 7 days, courts, money owed and the latest audited changes.
// All figures are added up here from normal API answers (reservations per day, courts, member accounts).
import { api } from '../api.js';
import {
  html, raw, icon, money, dayLabel, timeLabel, today, addDays, parseDay, avatar, typeClass, emptyState, errorState,
  skeletonCards, relativeDay
} from '../ui.js';
import { can, view, openReservationDrawer } from './common.js';

// The three kinds of reservation always keep the same colour (CSS variables in padelhub.css)
const TYPES = [
  { name: 'Court booking', label: 'Court bookings', colour: 'var(--type-booking)' },
  { name: 'Private lesson', label: 'Private lessons', colour: 'var(--type-private)' },
  { name: 'Group clinic', label: 'Group clinics', colour: 'var(--type-clinic)' }
];
const SLOTS_PER_DAY = 10; // 08:00 to 23:00 in 90-minute slots
const PAST_DAYS = 6;      // the chart shows 6 days back, today and 7 days ahead

const isActive = (reservation) => reservation.status !== 'CANCELLED';
const sum = (list, value) => list.reduce((total, item) => total + Number(value(item)), 0);

export async function renderDashboard() {
  view.innerHTML = html`<div class="grid grid-4">${skeletonCards(4, 120)}</div>
    <div class="grid grid-main-side" style="margin-top:18px">${skeletonCards(2, 300)}</div>`;
  try {
    const days = Array.from({ length: 14 }, (_, i) => addDays(today(), i - PAST_DAYS));
    const [courts, members, ...perDay] = await Promise.all([
      api.get('/api/courts'), api.get('/api/members'), ...days.map((day) => api.get(`/api/reservations?date=${day}`))
    ]);
    const accounts = can('balances')
      ? await Promise.all(members.map((member) => api.get(`/api/members/${member.id}/invoices`))) : null;
    const audit = can('audit') ? await api.get('/api/audit-log') : null;
    draw({ days, courts, members, perDay, accounts, audit });
  } catch (error) {
    view.innerHTML = errorState(error);
  }
}

function draw({ days, courts, members, perDay, accounts, audit }) {
  const todays = perDay[PAST_DAYS].filter(isActive);
  const nextWeek = perDay.slice(PAST_DAYS, PAST_DAYS + 7).flat().filter(isActive);
  const bookableCourts = courts.filter((court) => court.bookable);
  const occupancy = bookableCourts.length ? Math.min(100, Math.round((todays.length / (bookableCourts.length * SLOTS_PER_DAY)) * 100)) : 0;
  const lessonsToday = todays.filter((r) => r.type !== 'Court booking').length;

  view.innerHTML = html`
    <div class="grid grid-4">
      ${kpi('calendar', 'Reservations today', todays.length, `${todays.length - lessonsToday} court bookings · ${lessonsToday} lessons or clinics`)}
      ${kpi('grid', 'Court occupancy today', `${occupancy}%`, `${todays.length} of ${bookableCourts.length * SLOTS_PER_DAY} slots on ${bookableCourts.length} open courts`,
        html`<div class="progress"><span style="width:${occupancy}%"></span></div>`)}
      ${kpi('euro', 'Booked revenue, next 7 days', money(sum(nextWeek, (r) => r.totalPrice)), `${nextWeek.length} reservations from today`)}
      ${accounts
        ? kpi('wallet', 'Owed by members', money(sum(accounts, (a) => a.outstandingBalance)),
            `${accounts.filter((a) => Number(a.outstandingBalance) > 0).length} of ${members.length} members have something to pay`)
        : kpi('users', 'Active members', members.filter((m) => m.active).length, `${members.length} registered in total`)}
    </div>

    <div class="grid grid-main-side" style="margin-top:18px">
      <section class="card">
        <div class="card-head"><div><h2>${icon('chart')} Reservations per day</h2>
          <p class="small muted">Last 6 days, today and the next 7 days. Cancelled ones are left out.</p></div>
          <div class="legend">${TYPES.map((t) => html`<span><i style="background:${t.colour}"></i>${t.label}</span>`)}</div></div>
        <div class="card-body">${columnChart(days, perDay)}</div>
      </section>
      <section class="card">
        <div class="card-head"><div><h2>${icon('court')} Today by court</h2><p class="small muted">Slots taken out of ${SLOTS_PER_DAY}</p></div></div>
        <div class="card-body">${courts.map((court) => courtBar(court, todays))}</div>
      </section>
    </div>

    <div class="grid ${accounts ? 'grid-3' : 'grid-2'}" style="margin-top:18px">
      <section class="card">
        <div class="card-head"><h2>${icon('euro')} Revenue mix</h2><span class="small muted">next 7 days</span></div>
        <div class="card-body">${revenueMix(nextWeek)}</div>
      </section>
      <section class="card">
        <div class="card-head"><h2>${icon('alert')} Needs attention</h2></div>
        ${attentionList(perDay.slice(0, PAST_DAYS + 1).flat(), courts)}
      </section>
      ${accounts ? owedList(accounts) : ''}
    </div>
    ${audit ? html`<div style="margin-top:18px">${latestChanges(audit)}</div>` : ''}`;

  wireChartTooltip();
  const everything = perDay.flat();
  view.querySelectorAll('[data-reservation]').forEach((row) => row.addEventListener('click', () => {
    openReservationDrawer(everything.find((r) => r.id === Number(row.dataset.reservation)));
  }));
}

function kpi(iconName, label, value, sub, extra = '') {
  return html`<div class="card tile">
    <span class="tile-label"><span class="tile-icon">${icon(iconName)}</span>${label}</span>
    <span class="tile-value num">${value}</span>${extra}<span class="tile-sub">${sub}</span>
  </div>`;
}

// ---------- Stacked column chart (plain SVG) ----------

let chartTips = [];

function columnChart(days, perDay) {
  const width = 680;
  const height = 250;
  const left = 30;
  const bottom = 40;
  const top = 14;
  const plotWidth = width - left - 6;
  const plotHeight = height - top - bottom;
  const band = plotWidth / days.length;
  const barWidth = Math.min(24, band * 0.6);

  const counts = perDay.map((list) => TYPES.map((t) => list.filter((r) => isActive(r) && r.type === t.name).length));
  const totals = counts.map((c) => c.reduce((a, b) => a + b, 0));
  const step = Math.max(...totals) <= 5 ? 1 : Math.max(...totals) <= 10 ? 2 : 5;
  const maxValue = Math.max(step * 2, Math.ceil(Math.max(...totals, 1) / step) * step);
  const y = (value) => top + plotHeight - (value / maxValue) * plotHeight;

  chartTips = days.map((day, i) => ({
    title: `${relativeDay(day)} · ${dayLabel(day)}`,
    rows: TYPES.map((t, k) => ({ colour: t.colour, label: t.label, value: counts[i][k] })),
    revenue: sum(perDay[i].filter(isActive), (r) => r.totalPrice)
  }));

  let svg = '';
  for (let tick = 0; tick <= maxValue; tick += step) {
    svg += `<line class="${tick === 0 ? 'base-line' : 'grid-line'}" x1="${left}" x2="${width - 6}" y1="${y(tick)}" y2="${y(tick)}"/>`;
    svg += `<text class="lbl" x="${left - 8}" y="${y(tick) + 4}" text-anchor="end">${tick}</text>`;
  }
  days.forEach((day, i) => {
    const centre = left + band * i + band / 2;
    const x = centre - barWidth / 2;
    const isToday = i === PAST_DAYS;
    if (isToday) {
      svg += `<rect x="${left + band * i + 2}" y="${top - 6}" width="${band - 4}" height="${plotHeight + 6}" rx="8" fill="#eef3ff"/>`;
    }
    // Stack the three types from the baseline up; a 2px gap of white separates the segments
    let base = 0;
    const nonEmpty = counts[i].map((value, k) => ({ value, k })).filter((s) => s.value > 0);
    nonEmpty.forEach((segment, n) => {
      const y0 = y(base);
      const y1 = y(base + segment.value);
      const isTop = n === nonEmpty.length - 1;
      const segTop = y1 + (isTop ? 0 : 2);
      const segHeight = Math.max(1, y0 - segTop);
      const colour = TYPES[segment.k].colour;
      svg += isTop
        ? `<path d="${roundedTop(x, segTop, barWidth, segHeight, 4)}" style="fill:${colour}"/>`
        : `<rect x="${x}" y="${segTop}" width="${barWidth}" height="${segHeight}" style="fill:${colour}"/>`;
      base += segment.value;
    });
    if (totals[i] > 0 && (isToday || totals[i] === Math.max(...totals))) {
      svg += `<text class="val" x="${centre}" y="${y(totals[i]) - 6}" text-anchor="middle">${totals[i]}</text>`;
    }
    const date = parseDay(day);
    const weight = isToday ? ' style="font-weight:700;fill:#0f172a"' : '';
    svg += `<text class="lbl" x="${centre}" y="${height - bottom + 16}" text-anchor="middle"${weight}>${isToday ? 'Today' : date.toLocaleDateString('en-GB', { weekday: 'short' })}</text>`;
    svg += `<text class="lbl" x="${centre}" y="${height - bottom + 30}" text-anchor="middle"${weight}>${date.getDate()}</text>`;
    svg += `<rect class="hit" data-tip="${i}" x="${left + band * i}" y="${top - 6}" width="${band}" height="${plotHeight + bottom}" rx="6"/>`;
  });

  return html`<div class="chart-wrap" id="day-chart">
    <svg viewBox="0 0 ${width} ${height}" role="img" aria-label="Reservations per day for 14 days">${raw(svg)}</svg>
    <div class="chart-tip" id="day-chart-tip"></div>
    <details style="margin-top:8px"><summary class="small muted" style="cursor:pointer">Show as a table</summary>
      <div class="table-wrap"><table class="table" style="margin-top:6px"><thead><tr><th>Day</th>${TYPES.map((t) => html`<th class="right">${t.label}</th>`)}<th class="right">Revenue</th></tr></thead>
      <tbody>${chartTips.map((tip) => html`<tr><td>${tip.title}</td>${tip.rows.map((r) => html`<td class="right num">${r.value}</td>`)}<td class="right num">${money(tip.revenue)}</td></tr>`)}</tbody></table></div>
    </details>
  </div>`;
}

/** A bar with 4px rounded corners at the top and a square bottom on the baseline. */
function roundedTop(x, y, w, h, r) {
  const radius = Math.min(r, h, w / 2);
  return `M${x},${y + h} L${x},${y + radius} Q${x},${y} ${x + radius},${y} L${x + w - radius},${y} `
    + `Q${x + w},${y} ${x + w},${y + radius} L${x + w},${y + h} Z`;
}

function wireChartTooltip() {
  const chart = document.getElementById('day-chart');
  if (!chart) return;
  const tip = document.getElementById('day-chart-tip');
  chart.querySelectorAll('.hit').forEach((hit) => {
    hit.addEventListener('mouseenter', () => {
      const data = chartTips[Number(hit.dataset.tip)];
      tip.innerHTML = html`<b>${data.title}</b>
        ${data.rows.map((row) => html`<div class="tr"><i style="background:${row.colour}"></i>${row.label}: <b>${row.value}</b></div>`)}
        <div class="tr" style="margin-top:3px;opacity:.8">Booked revenue: ${money(data.revenue)}</div>`;
      const box = hit.getBoundingClientRect();
      const parent = chart.getBoundingClientRect();
      tip.style.left = `${box.left - parent.left + box.width / 2}px`;
      tip.style.top = `${box.top - parent.top + 18}px`;
      tip.classList.add('show');
    });
    hit.addEventListener('mouseleave', () => tip.classList.remove('show'));
  });
}

// ---------- Other panels ----------

function courtBar(court, todays) {
  const taken = todays.filter((r) => r.courtId === court.id).length;
  return html`<div class="bar-row">
    <span><b style="font-weight:650">${court.name}</b>${court.bookable ? '' : html`<br><span class="small" style="color:var(--warn-ink)">${court.status === 'MAINTENANCE' ? 'Maintenance' : 'Closed: weather'}</span>`}</span>
    <div class="track" role="img" aria-label="${taken} of ${SLOTS_PER_DAY} slots"><div class="fill" style="width:${(taken / SLOTS_PER_DAY) * 100}%"></div></div>
    <span class="v">${taken} / ${SLOTS_PER_DAY}</span>
  </div>`;
}

function revenueMix(reservations) {
  const total = sum(reservations, (r) => r.totalPrice);
  if (total === 0) return emptyState('euro', 'No revenue booked yet');
  const parts = TYPES.map((t) => ({ ...t, amount: sum(reservations.filter((r) => r.type === t.name), (r) => r.totalPrice) }));
  return html`<div class="tile-value num" style="font-size:26px;font-weight:750;margin-bottom:10px">${money(total)}</div>
    <div class="mix" role="img" aria-label="Revenue by type">${parts.filter((p) => p.amount > 0).map((p) => html`<span style="width:${(p.amount / total) * 100}%;background:${p.colour}"></span>`)}</div>
    <div style="margin-top:14px;display:grid;gap:9px">${parts.map((p) => html`<div class="row-between small">
      <span class="row" style="gap:8px"><i class="type-dot" style="background:${p.colour}"></i>${p.label}</span>
      <span class="num"><b>${money(p.amount)}</b> <span class="muted">· ${Math.round((p.amount / total) * 100)}%</span></span></div>`)}</div>`;
}

function attentionList(pastReservations, courts) {
  const now = new Date();
  const waiting = pastReservations.filter((r) => r.status === 'CONFIRMED' && new Date(r.startTime) < now);
  const closedCourts = courts.filter((court) => !court.bookable);
  if (waiting.length === 0 && closedCourts.length === 0) return emptyState('check', 'All good', 'Nothing is waiting for you.');
  return html`<div class="list">
    ${waiting.map((r) => html`<div class="list-item clickable ${typeClass(r.type)}" data-reservation="${r.id}" style="cursor:pointer">
      <span class="type-dot"></span>
      <div class="grow"><div class="title">${r.type} · ${r.courtName}</div>
        <div class="sub">${relativeDay(r.startTime)} at ${timeLabel(r.startTime)}${r.coachName ? ` with ${r.coachName}` : ''} · attendance not marked</div></div>
      ${icon('right', 'icon-sm')}</div>`)}
    ${closedCourts.map((court) => html`<div class="list-item">
      <span style="color:var(--warn-ink)">${icon(court.status === 'MAINTENANCE' ? 'wrench' : 'cloud')}</span>
      <div class="grow"><div class="title">${court.name} is closed</div><div class="sub">${court.status === 'MAINTENANCE' ? 'Under maintenance' : 'Closed for weather'}: it cannot be booked</div></div>
      <a class="small" href="#courts">Courts</a></div>`)}
  </div>`;
}

function owedList(accounts) {
  const owing = accounts.filter((a) => Number(a.outstandingBalance) > 0)
    .sort((a, b) => Number(b.outstandingBalance) - Number(a.outstandingBalance)).slice(0, 5);
  return html`<section class="card">
    <div class="card-head"><h2>${icon('wallet')} Who owes money</h2><a class="small" href="#members">Members</a></div>
    ${owing.length === 0 ? emptyState('check', 'Nobody owes anything') : html`<div class="list">${owing.map((a) => html`
      <div class="list-item">${avatar(a.fullName, 'avatar-sm')}<div class="grow"><div class="title">${a.fullName}</div><div class="sub">${a.memberCode}</div></div>
        <b class="num">${money(a.outstandingBalance)}</b></div>`)}</div>`}
  </section>`;
}

function latestChanges(audit) {
  return html`<section class="card">
    <div class="card-head"><h2>${icon('history')} Latest changes</h2><a class="small" href="#audit">Audit log</a></div>
    ${audit.length === 0 ? emptyState('history', 'No changes yet') : html`<div class="list">${audit.slice(0, 5).map((row) => html`
      <div class="list-item"><span class="tl-dot" style="width:28px;height:28px">${icon('history', 'icon-sm')}</span>
        <div class="grow"><div class="title">${row.action.replaceAll('_', ' ').toLowerCase().replace(/^./, (c) => c.toUpperCase())}</div>
        <div class="sub">${row.entityType} #${row.entityId} · ${row.username || 'system'} · ${relativeDay(row.timestamp)} ${timeLabel(row.timestamp)}</div></div></div>`)}</div>`}
  </section>`;
}

// Member app: home, booking a court, my games, clinics and wallet.
// Every number on screen comes from the API: prices, shares, balances and fees are worked out by the server.
import { api, requireRole, signOut } from './api.js';
import {
  html, icon, LOGO, money, percent, dayLabel, longDayLabel, timeLabel, dateTimeLabel, relativeDay, hoursUntil,
  greeting, today, addDays, parseDay, avatar, typeClass, typeIcon, statusPill, toast, toastError, openModal,
  withLoading, emptyState, errorState, skeletonCards, showFieldErrors, clearErrors
} from './ui.js';

const user = requireRole('MEMBER');

const state = {
  me: null,            // MemberResponse: my id, member code and plan
  plan: null,          // PlanResponse of my plan
  courts: [],          // CourtResponse[]
  reservations: [],    // ReservationResponse[] I play in, in date order
  account: null,       // AccountResponse: invoices and balance
  clinics: [],         // ClinicResponse[] with free places
  notifications: [],   // NotificationResponse[], newest first
  bookDay: today(),    // the day shown on the booking page
  gamesTab: 'upcoming',
  myHolds: new Map()   // "courtId|startTime" -> expiresAt of the slots I am holding
};

const view = document.getElementById('view');

// ---------- Loading data ----------

async function loadEverything() {
  const [me, plans, courts] = await Promise.all([
    api.get('/api/members/me'), api.get('/api/plans'), api.get('/api/courts')
  ]);
  state.me = me;
  state.plan = plans.find((plan) => plan.id === me.planId);
  state.courts = courts;
  await reloadMyData();
}

/** What changes after booking, joining or cancelling. */
async function reloadMyData() {
  const [reservations, account, clinics, notifications] = await Promise.all([
    api.get('/api/me/reservations'), api.get('/api/me/invoices'),
    api.get('/api/lessons/clinics'), api.get('/api/me/notifications')
  ]);
  state.reservations = reservations;
  state.account = account;
  state.clinics = clinics;
  state.notifications = notifications;
  renderBell();
}

function upcomingGames() {
  const now = new Date();
  return state.reservations.filter((r) => r.status === 'CONFIRMED' && new Date(r.startTime) > now);
}

function myShare(reservation) {
  return reservation.players.find((player) => player.memberId === state.me.id);
}

/** Court bookings I made this calendar month (the plan quota counts these). */
function bookingsThisMonth() {
  const month = today().substring(0, 7);
  return state.reservations.filter((r) => r.type === 'Court booking' && r.createdBy === user.username
    && r.status !== 'CANCELLED' && r.startTime.startsWith(month)).length;
}

function lastBookableDay() {
  return addDays(today(), state.plan.advanceBookingDays);
}

// ---------- Page shell: navigation, user chip and notifications ----------

document.getElementById('logo').innerHTML = LOGO;
document.querySelectorAll('.nav a').forEach((link) => link.insertAdjacentHTML('afterbegin', icon(link.dataset.icon)));
document.getElementById('sign-out').innerHTML = icon('logout');
document.getElementById('sign-out').addEventListener('click', signOut);

function renderUserChip() {
  document.getElementById('user-chip').innerHTML = html`${avatar(state.me.fullName)}
    <div class="who"><b>${state.me.fullName}</b><span>${state.me.memberCode} · ${state.me.planName}</span></div>`;
}

const bell = document.getElementById('bell');
const notifPanel = document.getElementById('notif-panel');

function renderBell() {
  const unread = state.notifications.filter((n) => !n.read).length;
  bell.innerHTML = html`${icon('bell')}${unread ? html`<span class="dot">${unread}</span>` : ''}`;
  notifPanel.innerHTML = html`
    <div class="card-head"><h3>${icon('bell', 'icon-sm')} Notifications</h3><span class="small muted">${unread} unread</span></div>
    ${state.notifications.length === 0
      ? emptyState('bell', 'Nothing yet', 'Reminders arrive the day before you play.')
      : state.notifications.map((n) => html`
        <div class="notif ${n.read ? 'read' : 'unread'}" data-notification="${n.id}">
          <span class="ndot"></span>
          <div><div>${n.message}</div><div class="small muted">${dateTimeLabel(n.sentAt || n.scheduledFor)}</div></div>
        </div>`)}`;
}

bell.addEventListener('click', (event) => {
  event.stopPropagation();
  notifPanel.classList.toggle('hidden');
});
document.addEventListener('click', (event) => {
  if (!notifPanel.contains(event.target)) notifPanel.classList.add('hidden');
});
notifPanel.addEventListener('click', async (event) => {
  event.stopPropagation();
  const item = event.target.closest('.notif.unread');
  if (!item) return;
  try {
    const updated = await api.patch(`/api/me/notifications/${item.dataset.notification}/read`);
    state.notifications = state.notifications.map((n) => (n.id === updated.id ? updated : n));
    renderBell();
    notifPanel.classList.remove('hidden');
  } catch (error) {
    toastError(error);
  }
});

// ---------- Routing between the five pages ----------

const PAGES = { home: renderHome, book: renderBook, games: renderGames, clinics: renderClinics, wallet: renderWallet };

function route() {
  const page = PAGES[window.location.hash.substring(1)] ? window.location.hash.substring(1) : 'home';
  document.querySelectorAll('.nav a').forEach((link) => link.classList.toggle('active', link.hash === `#${page}`));
  view.classList.remove('view');
  void view.offsetWidth; // restart the fade-in animation
  view.classList.add('view');
  PAGES[page]();
  window.scrollTo({ top: 0 });
}

window.addEventListener('hashchange', route);

// ---------- Home ----------

function memberCard() {
  return html`<div class="member-card" aria-label="Member card">
    <div class="mc-top"><span class="row" style="gap:6px"><span style="width:20px;height:20px">${LOGO}</span> PadelHub</span>
      <span class="mc-plan">${state.me.planName}</span></div>
    <div><div class="mc-name">${state.me.fullName}</div><div class="mc-code">${state.me.memberCode}</div></div>
  </div>`;
}

function renderHome() {
  const next = upcomingGames()[0];
  const firstName = state.me.fullName.split(' ')[0];
  const used = bookingsThisMonth();
  const quota = state.plan.monthlyBookingQuota;
  const owed = Number(state.account.outstandingBalance);

  view.innerHTML = html`
    <section class="hero">
      <div class="hero-text">
        <span class="eyebrow">${longDayLabel(new Date())}</span>
        <h1>${greeting()}, ${firstName}</h1>
        <p>${next
          ? `Your next game is ${relativeDay(next.startTime).toLowerCase()} at ${timeLabel(next.startTime)} on ${next.courtName}.`
          : 'You have no games booked. The courts are waiting for you.'}</p>
        <div class="row wrap">
          <a class="btn btn-lime" href="#book">${icon('plus')} Book a court</a>
          <a class="btn btn-ghost" href="#clinics">${icon('users')} Join a clinic</a>
        </div>
      </div>
      ${memberCard()}
    </section>

    <div class="grid grid-3" style="margin-top:18px">
      <a class="card tile" href="#wallet" style="color:inherit;text-decoration:none">
        <span class="tile-label"><span class="tile-icon">${icon('wallet')}</span> Outstanding balance</span>
        <span class="tile-value num">${money(owed)}</span>
        <span class="tile-sub">${owed > 0 ? 'Pay at the reception desk: card, cash or transfer' : 'All paid. Thank you!'}</span>
      </a>
      <div class="card tile">
        <span class="tile-label"><span class="tile-icon">${icon('calendar')}</span> Bookings this month</span>
        <span class="tile-value num">${used} <span class="muted" style="font-size:16px;font-weight:600">of ${quota}</span></span>
        <div class="progress" role="img" aria-label="${used} of ${quota} used"><span style="width:${Math.min(100, (used / quota) * 100)}%"></span></div>
        <span class="tile-sub">Your ${state.plan.name} plan allows ${quota} a month</span>
      </div>
      <div class="card tile">
        <span class="tile-label"><span class="tile-icon">${icon('tag')}</span> Your plan</span>
        <span class="tile-value">${percent(state.plan.discountPercent)} off</span>
        <span class="tile-sub">Book up to ${state.plan.advanceBookingDays} days ahead, so until ${dayLabel(lastBookableDay())}</span>
      </div>
    </div>

    <div class="grid grid-main-side" style="margin-top:18px">
      <section class="card">
        <div class="card-head"><h2>${icon('ball')} Coming up</h2><a href="#games" class="small">All my games</a></div>
        ${upcomingGames().length === 0
          ? emptyState('calendar', 'No games yet', 'Book a court or join a clinic to see it here.')
          : html`<div class="list">${upcomingGames().slice(0, 4).map(upcomingRow)}</div>`}
      </section>
      <section class="card">
        <div class="card-head"><h2>${icon('users')} Open clinics</h2><a href="#clinics" class="small">See all</a></div>
        ${state.clinics.length === 0
          ? emptyState('users', 'No open clinics right now')
          : html`<div class="list">${state.clinics.slice(0, 3).map((clinic) => html`
            <div class="list-item">
              ${avatar(clinic.coachName)}
              <div class="grow"><div class="title">${clinic.coachName} · ${clinic.coachLevel}</div>
                <div class="sub">${dayLabel(clinic.startTime)}, ${timeLabel(clinic.startTime)} · ${clinic.placesLeft} place${clinic.placesLeft === 1 ? '' : 's'} left</div></div>
              <b class="num">${money(clinic.pricePerPlace)}</b>
            </div>`)}</div>`}
      </section>
    </div>`;
}

function upcomingRow(reservation) {
  const share = myShare(reservation);
  return html`<div class="list-item ${typeClass(reservation.type)}">
    <span class="tile-icon" style="width:36px;height:36px;border-radius:10px;display:grid;place-items:center;background:var(--line-2);color:var(--type)">${typeIcon(reservation.type)}</span>
    <div class="grow">
      <div class="title">${reservation.type} · ${reservation.courtName}</div>
      <div class="sub">${relativeDay(reservation.startTime)}, ${dayLabel(reservation.startTime)} · ${timeLabel(reservation.startTime)}–${timeLabel(reservation.endTime)}
        ${reservation.coachName ? ` · with ${reservation.coachName}` : ''}</div>
    </div>
    ${share ? html`<div style="text-align:right"><b class="num">${money(share.shareAmount)}</b>
      <div class="small ${Number(share.amountPaid) >= Number(share.shareAmount) ? '' : 'muted'}">${Number(share.amountPaid) >= Number(share.shareAmount) ? 'Paid' : 'To pay'}</div></div>` : ''}
  </div>`;
}

// ---------- Book a court ----------

function renderBook() {
  const lastDay = lastBookableDay();
  const days = Array.from({ length: 14 }, (_, i) => addDays(today(), i));
  const locked = state.bookDay > lastDay;

  view.innerHTML = html`
    <div class="section-head">
      <div><h1>Book a court</h1>
        <p>Choose a day and a free slot. Every slot lasts 90 minutes. You can bring up to 3 friends and share the price.</p></div>
      <div class="legend">
        <span><i class="lg-free"></i>Free</span><span><i class="lg-held"></i>Held (5 min)</span>
        <span><i class="lg-booked"></i>Booked</span><span><i class="lg-closed"></i>Closed</span><span><i class="lg-mine"></i>Your game</span>
      </div>
    </div>
    <div class="card card-pad" style="margin-bottom:16px">
      <div class="date-strip" role="tablist" aria-label="Day">
        ${days.map((day) => {
          const date = parseDay(day);
          return html`<button class="date-chip ${day === state.bookDay ? 'active' : ''} ${day > lastDay ? 'locked' : ''}"
              data-day="${day}" role="tab" aria-selected="${day === state.bookDay}"
              title="${day > lastDay ? `Your ${state.plan.name} plan books up to ${state.plan.advanceBookingDays} days ahead` : ''}">
            ${day > lastDay ? html`<span class="lock">${icon('lock', 'icon-sm')}</span>` : ''}
            <div class="dow">${day === today() ? 'Today' : date.toLocaleDateString('en-GB', { weekday: 'short' })}</div>
            <div class="dom">${date.getDate()}</div>
            <div class="mon">${date.toLocaleDateString('en-GB', { month: 'short' })}</div>
          </button>`;
        })}
      </div>
    </div>
    ${locked ? html`<div class="alert alert-info" style="margin-bottom:16px">${icon('lock')}
      <div>Your <b>${state.plan.name}</b> plan lets you book up to ${state.plan.advanceBookingDays} days ahead (until ${dayLabel(lastDay)}).
      You can still look at this day; if you try to book, the server will explain why it can't.</div></div>` : ''}
    <div class="card card-pad"><div class="slot-grid-wrap" id="slot-grid">${skeletonCards(3, 60)}</div></div>`;

  view.querySelectorAll('.date-chip').forEach((chip) => chip.addEventListener('click', () => {
    state.bookDay = chip.dataset.day;
    renderBook();
  }));
  loadSlotGrid();
}

async function loadSlotGrid() {
  const holder = document.getElementById('slot-grid');
  const day = state.bookDay;
  try {
    const timetables = await Promise.all(state.courts.map((court) => api.get(`/api/courts/${court.id}/slots?date=${day}`)));
    if (day !== state.bookDay || !document.body.contains(holder)) return; // the user already picked another day
    holder.innerHTML = slotGrid(timetables);
  } catch (error) {
    holder.innerHTML = errorState(error);
  }
}

function slotGrid(timetables) {
  const times = timetables[0]; // every court has the same slot times
  const columns = `76px repeat(${state.courts.length}, minmax(118px, 1fr))`;
  const header = state.courts.map((court) => html`<div class="sg-head">${court.name}
    <small>${icon(court.type === 'INDOOR' ? 'roof' : 'sun', 'icon-sm')} ${court.type === 'INDOOR' ? 'Indoor' : 'Outdoor'} · ${money(court.slotPrice)}</small></div>`);

  const rows = times.map((time, row) => html`
    <div class="sg-time">${timeLabel(time.startTime)}<small>to ${timeLabel(time.endTime)}</small></div>
    ${state.courts.map((court, col) => slotCell(court, timetables[col][row]))}`);

  return html`<div class="slot-grid" style="grid-template-columns:${columns}"><div></div>${header}${rows}</div>`;
}

function slotCell(court, slot) {
  const mine = state.reservations.find((r) => r.courtId === court.id && r.startTime === slot.startTime && r.status !== 'CANCELLED');
  if (mine) {
    return html`<a class="slot slot-mine" href="#games" style="text-decoration:none"><b>Your game</b><span>${mine.type}</span></a>`;
  }
  const data = html`data-court="${court.id}" data-start="${slot.startTime}"`;
  if (slot.status === 'FREE') {
    return html`<button class="slot slot-free" ${data} aria-label="Book ${court.name} at ${timeLabel(slot.startTime)}">
      <b>Free</b><span class="plus">${icon('plus', 'icon-sm')} Book</span></button>`;
  }
  if (slot.status === 'HELD' && state.myHolds.has(`${court.id}|${slot.startTime}`)) {
    return html`<button class="slot slot-held" ${data} title="You are holding this slot. Click to finish the booking.">
      <b>Held for you</b><span>until ${timeLabel(slot.heldUntil)}</span></button>`;
  }
  if (slot.status === 'HELD') {
    return html`<button class="slot slot-held" ${data} title="Someone is booking this slot. Only they can book it until the hold ends.">
      <b>Held</b><span>until ${timeLabel(slot.heldUntil)}</span></button>`;
  }
  if (slot.status === 'BOOKED') {
    return html`<div class="slot slot-booked"><b>Booked</b></div>`;
  }
  const reason = court.status === 'AVAILABLE' ? 'Past' : court.status === 'MAINTENANCE' ? 'Maintenance' : 'Weather';
  return html`<div class="slot slot-closed"><b>Closed</b><span>${reason}</span></div>`;
}

view.addEventListener('click', (event) => {
  const slot = event.target.closest('button.slot[data-court]');
  if (slot) {
    const court = state.courts.find((c) => c.id === Number(slot.dataset.court));
    openBooking(court, slot.dataset.start);
  }
});

/**
 * The booking dialog. Step 1: hold the slot for 5 minutes and ask for the price.
 * Step 2: add friends by member code. Step 3: book; the server returns the real shares.
 */
async function openBooking(court, startTime) {
  const endTime = new Date(new Date(startTime).getTime() + 90 * 60000);
  const friends = []; // MemberCardResponse[]
  let timer = null;

  const modal = openModal({
    title: `Book ${court.name}`,
    subtitle: `${longDayLabel(startTime)} · ${timeLabel(startTime)}–${timeLabel(endTime)}`,
    body: html`<div class="stack">${skeletonCards(1, 40)}${skeletonCards(1, 120)}</div>`,
    onClose: () => clearInterval(timer)
  });

  let hold;
  let quote;
  try {
    hold = await api.post('/api/bookings/holds', { courtId: court.id, startTime });
    quote = await api.get(`/api/bookings/quote?courtId=${court.id}&startTime=${encodeURIComponent(startTime)}`);
  } catch (error) {
    modal.body.innerHTML = html`<div class="alert alert-error shake">${icon('alert')}<div>
      <b>${error.status ? `${error.status} ${error.error}` : 'Not possible'}</b><br>${error.message}</div></div>
      <p class="small muted" style="margin-top:12px">The server checked this request and refused it, so nothing was booked.</p>`;
    modal.setFooter(html`<button class="btn btn-primary" data-close>Choose another slot</button>`);
    loadSlotGrid();
    return;
  }
  state.myHolds.set(`${court.id}|${startTime}`, hold.expiresAt);
  loadSlotGrid(); // the slot now shows as held for everyone else

  const isPeak = Number(quote.timePrice) > Number(quote.courtPrice);
  const discount = Number(quote.timePrice) - Number(quote.totalPrice);
  modal.body.innerHTML = html`
    <div class="row-between wrap" style="margin-bottom:14px">
      <span class="hold-timer" id="hold-timer">${icon('clock', 'icon-sm')} <span>Held for you</span></span>
      <span class="small muted">Nobody else can book it while you decide</span>
    </div>
    <div class="price-steps">
      <div class="step"><span>${court.name} (${court.type === 'INDOOR' ? 'indoor' : 'outdoor'})</span><span class="num">${money(quote.courtPrice)}</span></div>
      <div class="step"><span>${isPeak ? 'Evening peak rate' : 'Daytime rate'}</span><span class="num">${money(quote.timePrice)}</span></div>
      <div class="step"><span>${quote.planName} plan discount (${percent(quote.discountPercent)})</span><span class="num">− ${money(discount)}</span></div>
      <div class="step total"><span>Total for the court</span><span class="num">${money(quote.totalPrice)}</span></div>
    </div>
    <div style="margin-top:18px">
      <div class="row-between"><span class="label">Players</span><span class="small muted" id="player-count"></span></div>
      <div class="row wrap" id="players" style="margin:10px 0 12px"></div>
      <form id="friend-form" novalidate>
        <div class="field" style="margin-bottom:6px">
          <label for="friend-code" class="sr-only">Friend's member code</label>
          <div class="row">
            <input class="input" id="friend-code" name="code" placeholder="Friend's member code, e.g. MEM-0002" autocomplete="off">
            <button class="btn btn-ghost" type="submit" id="add-friend">${icon('plus', 'icon-sm')} Add</button>
          </div>
          <span class="field-error"></span>
        </div>
      </form>
      <p class="small muted">The price is shared between the players, to the cent, and each player gets their own invoice.</p>
    </div>
    <form id="book-form" novalidate><div data-form-alert style="margin-top:12px"></div></form>`;
  modal.setFooter(html`<button class="btn btn-ghost" data-close>Not now</button>
    <button class="btn btn-primary" id="confirm-booking">Book for ${money(quote.totalPrice)}</button>`);

  // Count down the 5-minute hold
  const timerText = modal.body.querySelector('#hold-timer span');
  function tick() {
    const left = Math.max(0, Math.round((new Date(hold.expiresAt) - new Date()) / 1000));
    if (left === 0) {
      timerText.textContent = 'Hold ended: you can still book if the slot is free';
      timerText.parentElement.classList.add('expired');
      clearInterval(timer);
      return;
    }
    timerText.textContent = `Held for you · ${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
  }
  tick();
  timer = setInterval(tick, 1000);

  function renderPlayers() {
    const me = { memberId: state.me.id, memberCode: state.me.memberCode, fullName: state.me.fullName };
    modal.body.querySelector('#players').innerHTML = html`
      <span class="chip">${avatar(me.fullName, 'avatar-sm')} You · ${me.memberCode}</span>
      ${friends.map((friend, i) => html`<span class="chip">${avatar(friend.fullName, 'avatar-sm')} ${friend.fullName} · ${friend.memberCode}
        <button type="button" data-remove="${i}" aria-label="Remove ${friend.fullName}">${icon('x', 'icon-sm')}</button></span>`)}`;
    modal.body.querySelector('#player-count').textContent = `${friends.length + 1} of 4`;
    modal.body.querySelector('#friend-form').classList.toggle('hidden', friends.length >= 3);
  }
  renderPlayers();

  modal.body.querySelector('#players').addEventListener('click', (event) => {
    const remove = event.target.closest('[data-remove]');
    if (remove) {
      friends.splice(Number(remove.dataset.remove), 1);
      renderPlayers();
    }
  });

  const friendForm = modal.body.querySelector('#friend-form');
  friendForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const code = friendForm.code.value.trim().toUpperCase();
    if (!code) {
      showFieldErrors(friendForm, { code: 'Type the code printed on your friend\'s member card' });
      return;
    }
    if (code === state.me.memberCode || friends.some((f) => f.memberCode === code)) {
      showFieldErrors(friendForm, { code: `${code} is already playing` });
      return;
    }
    await withLoading(modal.body.querySelector('#add-friend'), async () => {
      try {
        const friend = await api.get(`/api/members/by-code/${encodeURIComponent(code)}`);
        friends.push(friend);
        friendForm.reset();
        clearErrors(friendForm);
        renderPlayers();
      } catch (error) {
        showFieldErrors(friendForm, { code: error.message });
      }
    });
  });

  const bookForm = modal.body.querySelector('#book-form');
  modal.foot.querySelector('#confirm-booking').addEventListener('click', (event) => withLoading(event.currentTarget, async () => {
    try {
      const booking = await api.post('/api/bookings', {
        courtId: court.id,
        startTime,
        playerMemberIds: [state.me.id, ...friends.map((friend) => friend.memberId)]
      });
      clearInterval(timer);
      showBookingDone(modal, booking);
      await reloadMyData();
      if (document.getElementById('slot-grid')) loadSlotGrid();
    } catch (error) {
      showFieldErrors(bookForm, {}, html`<span class="code">${error.status}</span>${error.message}`);
    }
  }));
}

function showBookingDone(modal, booking) {
  modal.body.innerHTML = html`
    <div class="success-mark">${icon('check')}</div>
    <h2 style="text-align:center">Court booked!</h2>
    <p class="muted" style="text-align:center;margin:4px 0 16px">${booking.courtName} · ${longDayLabel(booking.startTime)} · ${timeLabel(booking.startTime)}–${timeLabel(booking.endTime)}</p>
    <div class="price-steps">
      ${booking.players.map((player) => html`<div class="step"><span class="row">${avatar(player.fullName, 'avatar-sm')} ${player.fullName}
        <span class="muted small">${player.memberCode}</span></span><b class="num">${money(player.shareAmount)}</b></div>`)}
      <div class="step total"><span>Total</span><span class="num">${money(booking.totalPrice)}</span></div>
    </div>
    <p class="small muted" style="margin-top:12px">Each player now has an invoice for their share. Pay at the reception desk by card, cash or transfer.</p>`;
  modal.setFooter(html`<a class="btn btn-ghost" href="#games" data-close>See my games</a><button class="btn btn-primary" data-close>Done</button>`);
}

// ---------- My games ----------

function renderGames() {
  const now = new Date();
  const upcoming = upcomingGames();
  const past = state.reservations.filter((r) => !upcoming.includes(r)).reverse();
  const shown = state.gamesTab === 'upcoming' ? upcoming : past;

  view.innerHTML = html`
    <div class="section-head">
      <div><h1>My games</h1><p>Court bookings, lessons and clinics you play in.</p></div>
      <div class="segmented" role="tablist">
        <button class="${state.gamesTab === 'upcoming' ? 'active' : ''}" data-tab="upcoming">Upcoming (${upcoming.length})</button>
        <button class="${state.gamesTab === 'past' ? 'active' : ''}" data-tab="past">Past and cancelled (${past.length})</button>
      </div>
    </div>
    <div class="stack">
      ${shown.length === 0
        ? html`<div class="card">${emptyState('ball', 'Nothing here', state.gamesTab === 'upcoming' ? 'Book a court to start playing.' : 'Your finished games will appear here.')}</div>`
        : shown.map((reservation) => gameCard(reservation, now))}
    </div>`;

  view.querySelectorAll('[data-tab]').forEach((tab) => tab.addEventListener('click', () => {
    state.gamesTab = tab.dataset.tab;
    renderGames();
  }));
  view.querySelectorAll('[data-cancel]').forEach((button) => button.addEventListener('click', () => {
    openCancel(state.reservations.find((r) => r.id === Number(button.dataset.cancel)));
  }));
}

function gameCard(reservation, now) {
  const start = new Date(reservation.startTime);
  const share = myShare(reservation);
  const paidCount = reservation.players.filter((p) => Number(p.amountPaid) >= Number(p.shareAmount)).length;
  const sharePaid = share && Number(share.amountPaid) >= Number(share.shareAmount);
  const canCancel = reservation.type === 'Court booking' && reservation.createdBy === user.username
    && reservation.status === 'CONFIRMED' && start > now;
  const chargedInFull = reservation.status === 'CONFIRMED' || reservation.status === 'COMPLETED';

  return html`<article class="card res-card ${typeClass(reservation.type)}">
    <div class="res-date">
      <span class="dow">${start.toLocaleDateString('en-GB', { weekday: 'short' })}</span>
      <span class="dom">${start.getDate()}</span>
      <span class="mon">${start.toLocaleDateString('en-GB', { month: 'short' })}</span>
    </div>
    <div class="res-main">
      <div class="res-title"><span class="type-dot"></span><h3>${reservation.type}</h3>${statusPill(reservation.status)}</div>
      <div class="res-facts">
        <span>${icon('clock', 'icon-sm')} ${timeLabel(reservation.startTime)}–${timeLabel(reservation.endTime)}</span>
        <span>${icon('court', 'icon-sm')} ${reservation.courtName}</span>
        ${reservation.coachName ? html`<span>${icon('coach', 'icon-sm')} ${reservation.coachName}</span>` : ''}
        <span>${icon('calendar', 'icon-sm')} ${relativeDay(reservation.startTime)}</span>
      </div>
      <div class="row">
        <div class="avatars">${reservation.players.map((p) => avatar(p.fullName, 'avatar-sm',
          Number(p.amountPaid) >= Number(p.shareAmount) ? html`<span class="paid-tick"></span>` : ''))}</div>
        <span class="small muted">${reservation.players.length} player${reservation.players.length === 1 ? '' : 's'} · ${paidCount} paid</span>
      </div>
    </div>
    <div class="res-side">
      ${share ? html`<span class="small muted">My share</span><span class="amount num">${money(share.shareAmount)}</span>
        ${chargedInFull ? html`<span class="pill ${sharePaid ? 'pill-good' : 'pill-warn'}">${sharePaid ? 'Paid' : `${money(Number(share.shareAmount) - Number(share.amountPaid))} to pay`}</span>`
          : html`<span class="small muted">See the wallet for fees and refunds</span>`}` : ''}
      ${canCancel ? html`<button class="btn btn-danger btn-sm" data-cancel="${reservation.id}">${icon('x', 'icon-sm')} Cancel</button>` : ''}
    </div>
  </article>`;
}

function openCancel(reservation) {
  const hours = hoursUntil(reservation.startTime);
  const free = hours >= 24;
  const when = hours >= 48 ? `${Math.floor(hours / 24)} days` : `${Math.max(1, Math.floor(hours))} hours`;
  const modal = openModal({
    title: 'Cancel this booking?',
    subtitle: `${reservation.courtName} · ${longDayLabel(reservation.startTime)} at ${timeLabel(reservation.startTime)}`,
    body: html`
      <div class="alert ${free ? 'alert-good' : 'alert-warn'}">${icon(free ? 'check' : 'alert')}<div>
        It starts in <b>${when}</b>. ${free
          ? 'Cancelling 24 hours or more before is free, and anything already paid is refunded.'
          : 'Cancelling less than 24 hours before costs 50% of each player\'s share. Anything already paid is refunded and the fee is a separate invoice.'}
        </div></div>
      <p class="small muted" style="margin-top:12px">The club's rule is applied by the server; the result appears in your wallet.</p>
      <form novalidate><div data-form-alert style="margin-top:10px"></div></form>`,
    footer: html`<button class="btn btn-ghost" data-close>Keep my booking</button>
      <button class="btn btn-danger-solid" id="do-cancel">Cancel booking</button>`
  });
  modal.foot.querySelector('#do-cancel').addEventListener('click', (event) => withLoading(event.currentTarget, async () => {
    try {
      const invoices = await api.post(`/api/reservations/${reservation.id}/cancel`);
      modal.close();
      const fees = invoices.filter((i) => i.type === 'CANCELLATION_FEE');
      const refunds = invoices.filter((i) => i.type === 'REFUND');
      const parts = [];
      if (fees.length) parts.push(`fees ${money(fees.reduce((sum, i) => sum + Number(i.amount), 0))}`);
      if (refunds.length) parts.push(`refunds ${money(refunds.reduce((sum, i) => sum + Number(i.amount), 0))}`);
      toast('Booking cancelled', parts.length ? `Issued: ${parts.join(', ')} (all players).` : 'It was free: no fee for anyone.');
      await reloadMyData();
      route();
    } catch (error) {
      showFieldErrors(modal.body.querySelector('form'), {}, html`<span class="code">${error.status}</span>${error.message}`);
    }
  }));
}

// ---------- Clinics ----------

function renderClinics() {
  const myIds = new Set(state.reservations.map((r) => r.id));
  view.innerHTML = html`
    <div class="section-head">
      <div><h1>Group clinics</h1><p>Train with a coach in a group of up to 4. You pay for your place only.</p></div>
    </div>
    ${state.clinics.length === 0
      ? html`<div class="card">${emptyState('users', 'No open clinics right now', 'Coaches publish new clinics every week.')}</div>`
      : html`<div class="grid grid-3">${state.clinics.map((clinic) => clinicCard(clinic, myIds.has(clinic.id)))}</div>`}`;

  view.querySelectorAll('[data-join]').forEach((button) => button.addEventListener('click', () => withLoading(button, async () => {
    const clinic = state.clinics.find((c) => c.id === Number(button.dataset.join));
    try {
      await api.post(`/api/lessons/${clinic.id}/players`, { memberId: state.me.id });
      toast('You joined the clinic', `${dayLabel(clinic.startTime)} at ${timeLabel(clinic.startTime)}. An invoice of ${money(clinic.pricePerPlace)} is in your wallet.`);
      await reloadMyData();
      renderClinics();
    } catch (error) {
      toastError(error, 'Could not join');
    }
  })));
}

function clinicCard(clinic, joined) {
  const total = clinic.placesTaken + clinic.placesLeft;
  return html`<article class="card clinic">
    <div class="coach">${avatar(clinic.coachName, 'avatar-lg')}
      <div><b>${clinic.coachName}</b><div class="small muted">${clinic.coachLevel} coach</div></div>
      <span class="pill pill-lime plain num" style="margin-left:auto">${money(clinic.pricePerPlace)}</span></div>
    <div class="when">
      <span>${icon('calendar', 'icon-sm')} ${dayLabel(clinic.startTime)}</span>
      <span>${icon('clock', 'icon-sm')} ${timeLabel(clinic.startTime)}–${timeLabel(clinic.endTime)}</span>
      <span>${icon('court', 'icon-sm')} ${clinic.courtName}</span>
    </div>
    <div>
      <div class="row-between small" style="margin-bottom:6px"><span class="muted">${clinic.placesTaken} of ${total} places taken</span>
        <b>${clinic.placesLeft} left</b></div>
      <div class="places">${Array.from({ length: total }, (_, i) => html`<i class="${i < clinic.placesTaken ? 'taken' : ''}"></i>`)}</div>
    </div>
    ${joined
      ? html`<span class="pill pill-good" style="align-self:flex-start">You're in</span>`
      : html`<button class="btn btn-dark" data-join="${clinic.id}">Join for ${money(clinic.pricePerPlace)}</button>`}
  </article>`;
}

// ---------- Wallet ----------

const INVOICE_TYPES = { CHARGE: 'Charge', CANCELLATION_FEE: 'Cancellation fee', REFUND: 'Refund' };

function invoiceStatus(invoice) {
  if (invoice.type === 'REFUND') return html`<span class="pill pill-info">Money back</span>`;
  if (!invoice.payable) return html`<span class="pill">Replaced by fee</span>`;
  if (Number(invoice.outstanding) === 0) return html`<span class="pill pill-good">Paid</span>`;
  if (Number(invoice.paid) > 0) return html`<span class="pill pill-warn">Part paid</span>`;
  return html`<span class="pill pill-warn">To pay</span>`;
}

function renderWallet() {
  const account = state.account;
  const payable = Number(account.totalInvoiced);
  const paidPart = payable > 0 ? (Number(account.totalPaid) / payable) * 100 : 100;
  const byId = new Map(state.reservations.map((r) => [r.id, r]));

  view.innerHTML = html`
    <div class="section-head"><div><h1>Wallet</h1>
      <p>Invoices, payments and refunds. An invoice is what you owe; a payment is money you gave; the balance is the difference.</p></div></div>
    <div class="grid grid-main-side">
      <section class="hero" style="flex-direction:column;align-items:stretch;justify-content:center;gap:14px">
        <span class="eyebrow">Outstanding balance</span>
        <div style="font-size:44px;font-weight:800;letter-spacing:-.03em" class="num">${money(account.outstandingBalance)}</div>
        <p>${money(account.totalInvoiced)} invoiced − ${money(account.totalPaid)} paid. Pay at the reception desk.</p>
        <div class="progress" style="background:rgba(255,255,255,.15)" role="img" aria-label="${Math.round(paidPart)}% paid">
          <span style="width:${paidPart}%;background:var(--lime)"></span></div>
      </section>
      <div class="grid" style="grid-template-columns:1fr 1fr">
        <div class="card tile"><span class="tile-label">${icon('receipt', 'icon-sm')} Invoiced</span><span class="tile-value num" style="font-size:22px">${money(account.totalInvoiced)}</span><span class="tile-sub">Charges and fees you must pay</span></div>
        <div class="card tile"><span class="tile-label">${icon('check', 'icon-sm')} Paid</span><span class="tile-value num" style="font-size:22px">${money(account.totalPaid)}</span><span class="tile-sub">Recorded by reception</span></div>
        <div class="card tile"><span class="tile-label">${icon('refresh', 'icon-sm')} Refunded</span><span class="tile-value num" style="font-size:22px">${money(account.totalRefunded)}</span><span class="tile-sub">Money the club gave back</span></div>
        <div class="card tile"><span class="tile-label">${icon('list', 'icon-sm')} Invoices</span><span class="tile-value num" style="font-size:22px">${account.invoices.length}</span><span class="tile-sub">Click one to see its payments</span></div>
      </div>
    </div>
    <section class="card" style="margin-top:18px">
      <div class="card-head"><h2>${icon('receipt')} Invoices</h2></div>
      ${account.invoices.length === 0 ? emptyState('receipt', 'No invoices yet') : html`
      <div class="table-wrap"><table class="table">
        <thead><tr><th>#</th><th>Type</th><th>For</th><th>Issued</th><th class="right">Amount</th><th class="right">Paid</th><th class="right">To pay</th><th>Status</th></tr></thead>
        <tbody>${account.invoices.map((invoice) => {
          const reservation = byId.get(invoice.reservationId);
          return html`<tr class="clickable" data-invoice="${invoice.id}">
            <td class="muted num">${invoice.id}</td>
            <td><span class="badge">${INVOICE_TYPES[invoice.type]}</span></td>
            <td>${reservation ? html`<span class="row" style="gap:7px"><span class="type-dot ${typeClass(reservation.type)}"></span>${reservation.type} · ${dayLabel(reservation.startTime)} ${timeLabel(reservation.startTime)}</span>` : `Reservation ${invoice.reservationId || '-'}`}</td>
            <td class="muted">${dateTimeLabel(invoice.issuedAt)}</td>
            <td class="right num">${invoice.type === 'REFUND' ? '+ ' : ''}${money(invoice.amount)}</td>
            <td class="right num">${money(invoice.paid)}</td>
            <td class="right num"><b>${money(invoice.outstanding)}</b></td>
            <td>${invoiceStatus(invoice)}</td>
          </tr>
          <tr class="hidden" data-payments="${invoice.id}"><td></td><td colspan="7">
            ${invoice.payments.length === 0 ? html`<span class="small muted">No payments on this invoice.</span>`
              : invoice.payments.map((p) => html`<div class="small row" style="padding:3px 0">${icon('card', 'icon-sm')}
                <b class="num">${money(p.amount)}</b> by ${p.method.replace('_', ' ').toLowerCase()} · ${dateTimeLabel(p.paidAt)} · recorded by ${p.recordedBy}</div>`)}
          </td></tr>`;
        })}</tbody>
      </table></div>`}
    </section>`;

  view.querySelectorAll('[data-invoice]').forEach((row) => row.addEventListener('click', () => {
    view.querySelector(`[data-payments="${row.dataset.invoice}"]`).classList.toggle('hidden');
  }));
}

// ---------- Start ----------

async function start() {
  view.innerHTML = html`<div class="stack">${skeletonCards(1, 190)}<div class="grid grid-3">${skeletonCards(3, 120)}</div></div>`;
  try {
    await loadEverything();
    renderUserChip();
    route();
  } catch (error) {
    view.innerHTML = errorState(error);
  }
}

if (user) start();

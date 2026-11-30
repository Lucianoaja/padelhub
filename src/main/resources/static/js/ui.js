// Small helpers shared by every page: safe HTML, icons, money and dates, toasts, modals and form errors.

// ---------- Safe HTML ----------

/** Text that is already safe HTML (built by the html`` tag below). */
class SafeHtml {
  constructor(text) {
    this.text = text;
  }
  toString() {
    return this.text;
  }
}

export function escapeHtml(value) {
  return String(value)
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;');
}

function renderValue(value) {
  if (value instanceof SafeHtml) return value.text;
  if (Array.isArray(value)) return value.map(renderValue).join('');
  if (value === null || value === undefined || value === false) return '';
  return escapeHtml(value);
}

/**
 * Template tag that escapes every ${value}, so a name like "<script>" typed into a form is shown as text
 * and never runs (no cross-site scripting). Nested html`` pieces and arrays of them are kept as HTML.
 */
export function html(strings, ...values) {
  let result = strings[0];
  values.forEach((value, i) => {
    result += renderValue(value) + strings[i + 1];
  });
  return new SafeHtml(result);
}

/** For the few HTML strings we write ourselves, such as the SVG icons below. */
export function raw(text) {
  return new SafeHtml(text);
}

// ---------- Icons (simple 24x24 line drawings) ----------

const ICONS = {
  home: '<path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>',
  calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4M16 3v4"/>',
  grid: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
  ball: '<circle cx="12" cy="12" r="9"/><path d="M5.6 5.6c3.5 3.5 3.5 9.3 0 12.8M18.4 5.6c-3.5 3.5-3.5 9.3 0 12.8"/>',
  racket: '<ellipse cx="10" cy="9" rx="6" ry="6.5"/><path d="M14.3 13.6L20 20M8 7h4M8 10h4"/>',
  users: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c.8-3.6 3.4-5.5 6.5-5.5s5.7 1.9 6.5 5.5"/><circle cx="17" cy="9" r="2.5"/><path d="M16.5 14.6c2.6.2 4.3 1.9 5 4.9"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c1-4.4 4.2-6.5 8-6.5s7 2.1 8 6.5"/>',
  coach: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c.8-3.6 3.4-5.5 6.5-5.5s5.7 1.9 6.5 5.5"/><path d="M15.5 11l2 2 4-4"/>',
  wallet: '<rect x="3" y="6" width="18" height="14" rx="2"/><path d="M3 10h18M16 15h2"/><path d="M6 6l9-3 1.5 3"/>',
  bell: '<path d="M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15z"/><path d="M10 20.5a2 2 0 0 0 4 0"/>',
  logout: '<path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3"/><path d="M10 8l-4 4 4 4M6 12h10"/>',
  court: '<rect x="3" y="4" width="18" height="16" rx="1.5"/><path d="M12 4v16M3 12h18"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  check: '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
  x: '<path d="M6 6l12 12M18 6L6 18"/>',
  alert: '<path d="M12 3.5l9 16H3z"/><path d="M12 10v4M12 17v.3"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8v.3"/>',
  lock: '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  chart: '<path d="M4 20V10M10 20V4M16 20v-7M21 20H3"/>',
  list: '<path d="M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01"/>',
  euro: '<path d="M17 6.5A7 7 0 1 0 17 17.5"/><path d="M4 10h9M4 14h9"/>',
  shield: '<path d="M12 3l8 3v6c0 4.5-3.4 8.2-8 9-4.6-.8-8-4.5-8-9V6z"/><path d="M9 12l2 2 4-4"/>',
  tag: '<path d="M3 12V4h8l10 10-8 8z"/><circle cx="7.5" cy="7.5" r="1.5"/>',
  refresh: '<path d="M20 11a8 8 0 1 0-2.3 5.7"/><path d="M20 4v7h-7"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4"/>',
  left: '<path d="M15 6l-6 6 6 6"/>',
  right: '<path d="M9 6l6 6-6 6"/>',
  arrow: '<path d="M5 12h14M13 6l6 6-6 6"/>',
  trash: '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>',
  edit: '<path d="M4 20h4L19 9l-4-4L4 16z"/><path d="M13.5 6.5l4 4"/>',
  send: '<path d="M21 3L3 10.5l7 3 3 7z"/><path d="M10 13.5L21 3"/>',
  cloud: '<path d="M7 18a4.5 4.5 0 1 1 1-8.9A6 6 0 0 1 19.5 12 3 3 0 0 1 18 18z"/>',
  wrench: '<path d="M14.7 6.3a4 4 0 0 0 5 5l-8.9 8.9a2.1 2.1 0 0 1-3-3z"/><path d="M14.7 6.3L17 4"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  roof: '<path d="M3 11l9-6 9 6"/><path d="M5 10v9h14v-9"/><path d="M12 19v-5"/>',
  card: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="M3 10h18M7 15h4"/>',
  receipt: '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2z"/><path d="M9 8h6M9 12h6"/>',
  sparkle: '<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z"/>',
  history: '<path d="M3 12a9 9 0 1 0 3-6.7"/><path d="M3 4v4h4M12 8v4l3 2"/>'
};

export function icon(name, extraClass = '') {
  return raw(`<svg class="icon ${extraClass}" viewBox="0 0 24 24" aria-hidden="true">${ICONS[name] || ''}</svg>`);
}

/** The PadelHub logo: a padel racket and ball. */
export const LOGO = raw(`<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
  <ellipse cx="10" cy="9" rx="6" ry="6.5"/><path d="M14.3 13.6L19.5 19"/><circle cx="18.5" cy="6" r="2" fill="currentColor" stroke="none"/></svg>`);

// ---------- Money and percentages ----------

const euro = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR' });

/** 28.5 -> "€28.50". The API sends money as numbers with 2 decimals (BigDecimal on the server). */
export function money(value) {
  return euro.format(Number(value || 0));
}

export function percent(value) {
  return `${Number(value).toLocaleString('en-IE', { maximumFractionDigits: 2 })}%`;
}

// ---------- Dates ----------
// The API sends LocalDateTime as "2026-12-01T18:30:00" (no time zone): the browser reads it as local time.

const dayFormat = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short' });
const longDayFormat = new Intl.DateTimeFormat('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });
const timeFormat = new Intl.DateTimeFormat('en-GB', { hour: '2-digit', minute: '2-digit' });

/** "2026-12-01" -> Date at local midnight (new Date("2026-12-01") would read it as UTC). */
export function parseDay(text) {
  const [year, month, day] = text.split('-').map(Number);
  return new Date(year, month - 1, day);
}

export function toDay(date) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function today() {
  return toDay(new Date());
}

export function addDays(dayText, days) {
  const date = parseDay(dayText);
  date.setDate(date.getDate() + days);
  return toDay(date);
}

export function dayLabel(value) {
  const date = typeof value === 'string' && value.length === 10 ? parseDay(value) : new Date(value);
  return dayFormat.format(date);
}

export function longDayLabel(value) {
  const date = typeof value === 'string' && value.length === 10 ? parseDay(value) : new Date(value);
  return longDayFormat.format(date);
}

export function timeLabel(value) {
  return timeFormat.format(new Date(value));
}

export function dateTimeLabel(value) {
  return `${dayLabel(value)}, ${timeLabel(value)}`;
}

/** "Today", "Tomorrow", "Yesterday", "in 3 days", "5 days ago" */
export function relativeDay(value) {
  const dayText = typeof value === 'string' ? value.substring(0, 10) : toDay(value);
  const diff = Math.round((parseDay(dayText) - parseDay(today())) / 86400000);
  if (diff === 0) return 'Today';
  if (diff === 1) return 'Tomorrow';
  if (diff === -1) return 'Yesterday';
  return diff > 0 ? `in ${diff} days` : `${-diff} days ago`;
}

export function hoursUntil(value) {
  return (new Date(value) - new Date()) / 3600000;
}

export function greeting() {
  const hour = new Date().getHours();
  if (hour < 12) return 'Good morning';
  if (hour < 19) return 'Good afternoon';
  return 'Good evening';
}

// ---------- People ----------

const AVATAR_COLOURS = ['#1c3a64', '#2459e0', '#0f766e', '#6d28d9', '#b45309', '#be123c', '#0369a1', '#4d7c0f'];

export function initials(name) {
  return (name || '?').split(' ').filter(Boolean).slice(0, 2).map((word) => word[0].toUpperCase()).join('');
}

export function avatar(name, size = '', extra = '') {
  let hash = 0;
  for (const ch of name || '') hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  const colour = AVATAR_COLOURS[hash % AVATAR_COLOURS.length];
  return html`<span class="avatar ${size}" style="background:${colour}" title="${name}">${initials(name)}${extra}</span>`;
}

// ---------- Reservations ----------

/** The API's type names ("Court booking", "Private lesson", "Group clinic") to a CSS class and an icon. */
export function typeClass(type) {
  if (type === 'Private lesson') return 'type-private';
  if (type === 'Group clinic') return 'type-clinic';
  return 'type-booking';
}

export function typeIcon(type) {
  if (type === 'Private lesson') return icon('coach');
  if (type === 'Group clinic') return icon('users');
  return icon('court');
}

const STATUS_PILLS = {
  CONFIRMED: ['pill-info', 'Confirmed'],
  COMPLETED: ['pill-good', 'Completed'],
  CANCELLED: ['', 'Cancelled'],
  NO_SHOW: ['pill-bad', 'No-show'],
  AVAILABLE: ['pill-good', 'Available'],
  MAINTENANCE: ['pill-warn', 'Maintenance'],
  CLOSED_WEATHER: ['pill-warn', 'Closed: weather']
};

export function statusPill(status) {
  const [cls, label] = STATUS_PILLS[status] || ['', status];
  return html`<span class="pill ${cls}">${label}</span>`;
}

// ---------- Toasts ----------

function toastHost() {
  let host = document.querySelector('.toasts');
  if (!host) {
    host = document.createElement('div');
    host.className = 'toasts';
    host.setAttribute('aria-live', 'polite');
    document.body.appendChild(host);
  }
  return host;
}

/** kind: "good", "bad" or "info". */
export function toast(title, text = '', kind = 'good') {
  const iconName = kind === 'good' ? 'check' : kind === 'bad' ? 'alert' : 'info';
  const element = document.createElement('div');
  element.className = `toast toast-${kind}`;
  element.innerHTML = html`<span class="toast-icon">${icon(iconName, 'icon-sm')}</span>
    <div><b>${title}</b>${text ? html`<span class="toast-text">${text}</span>` : ''}</div>`;
  toastHost().appendChild(element);
  setTimeout(() => {
    element.classList.add('leaving');
    element.addEventListener('animationend', () => element.remove());
  }, kind === 'bad' ? 6500 : 4200);
}

/** Shows an API error as a red toast with its HTTP status, e.g. "409 Conflict". */
export function toastError(error, title = 'That did not work') {
  const status = error.status ? `${error.status} ${error.error} · ` : '';
  toast(title, status + error.message, 'bad');
}

// ---------- Modals and drawers ----------

/**
 * Opens a dialog (or a side drawer) and returns { panel, body, foot, close }.
 * It closes with the X button, the Escape key, a click outside it, or any [data-close] button.
 */
export function openModal({ title, subtitle = '', body = '', footer = '', wide = false, drawer = false, onClose = null }) {
  const backdrop = document.createElement('div');
  backdrop.className = drawer ? 'backdrop drawer-backdrop' : 'backdrop';
  const panelClass = drawer ? 'drawer' : `modal${wide ? ' wide' : ''}`;
  backdrop.innerHTML = html`
    <div class="${panelClass}" role="dialog" aria-modal="true" aria-label="${title}">
      <div class="modal-head">
        <div><h2>${title}</h2>${subtitle ? html`<p>${subtitle}</p>` : ''}</div>
        <button class="close-x" type="button" data-close aria-label="Close">${icon('x', 'icon-sm')}</button>
      </div>
      <div class="${drawer ? 'drawer-body' : 'modal-body'}" data-body>${body}</div>
      <div class="modal-foot ${footer ? '' : 'hidden'}" data-foot>${footer}</div>
    </div>`;
  document.body.appendChild(backdrop);
  const panel = backdrop.firstElementChild;
  let closed = false;

  function close() {
    if (closed) return;
    closed = true;
    document.removeEventListener('keydown', onKey);
    backdrop.classList.add('leaving');
    setTimeout(() => backdrop.remove(), 200);
    if (onClose) onClose();
  }
  function onKey(event) {
    if (event.key === 'Escape') close();
  }
  document.addEventListener('keydown', onKey);
  backdrop.addEventListener('mousedown', (event) => {
    if (event.target === backdrop) close();
  });
  panel.addEventListener('click', (event) => {
    if (event.target.closest('[data-close]')) close();
  });
  setTimeout(() => {
    const first = panel.querySelector('[data-body] input:not([type=hidden]), [data-body] select');
    if (first) first.focus();
  }, 60);

  const foot = panel.querySelector('[data-foot]');
  return {
    panel,
    body: panel.querySelector('[data-body]'),
    foot,
    close,
    setFooter(content) {
      foot.innerHTML = content;
      foot.classList.toggle('hidden', !String(content));
    }
  };
}

/** A yes / no question. Resolves to true when the user confirms. */
export function confirmDialog({ title, message, confirmLabel = 'Confirm', danger = false }) {
  return new Promise((resolve) => {
    let answered = false;
    const modal = openModal({
      title,
      body: html`<p class="muted">${message}</p>`,
      footer: html`<button class="btn btn-ghost" data-close>Keep it</button>
        <button class="btn ${danger ? 'btn-danger-solid' : 'btn-primary'}" data-yes>${confirmLabel}</button>`,
      onClose: () => {
        if (!answered) resolve(false);
      }
    });
    modal.panel.querySelector('[data-yes]').addEventListener('click', () => {
      answered = true;
      resolve(true);
      modal.close();
    });
  });
}

// ---------- Buttons ----------

/** Shows a spinner on the button while the action runs, so nobody clicks twice. */
export async function withLoading(button, action) {
  if (!button) return action();
  button.classList.add('is-loading');
  button.disabled = true;
  try {
    return await action();
  } finally {
    button.classList.remove('is-loading');
    button.disabled = false;
  }
}

// ---------- Forms: two layers of input checks ----------
// 1. The browser checks the format before sending (required, e-mail shape, number with 2 decimals...).
// 2. The server checks again with Bean Validation and the business rules, and its message is shown
//    under the right field. Both layers use the same display, so the user sees one consistent style.

export function readForm(form) {
  const data = {};
  for (const element of form.elements) {
    // Names starting with "_" are switches of the form itself, not data for the API
    if (!element.name || element.disabled || element.name.startsWith('_')) continue;
    data[element.name] = element.value.trim();
  }
  return data;
}

/**
 * A switch for the class demo: send the form without layer 1, so the server's Bean Validation
 * answers instead (400 with every wrong field) and its messages appear under the same fields.
 */
export function serverCheckToggle() {
  return html`<label class="row small muted" style="gap:8px;margin-top:2px;cursor:pointer">
    <input type="checkbox" name="_skipChecks"> Skip the browser checks (to see the server's own validation)</label>`;
}

export function clearErrors(form) {
  form.querySelectorAll('.field.has-error').forEach((field) => field.classList.remove('has-error'));
  const alertBox = form.querySelector('[data-form-alert]');
  if (alertBox) alertBox.innerHTML = '';
}

/** errors = { fieldName: "message" }. Unknown fields go to the alert at the top of the form. */
export function showFieldErrors(form, errors, generalMessage = '') {
  clearErrors(form);
  const leftOver = [];
  for (const [name, message] of Object.entries(errors)) {
    const input = form.querySelector(`[name="${name}"]`);
    const field = input ? input.closest('.field') : null;
    if (field) {
      field.classList.add('has-error');
      field.querySelector('.field-error').innerHTML = html`${icon('alert', 'icon-sm')}<span>${message}</span>`;
    } else {
      leftOver.push(`${name}: ${message}`);
    }
  }
  const alertText = generalMessage || leftOver.join('; ');
  const alertBox = form.querySelector('[data-form-alert]');
  if (alertText && alertBox) {
    alertBox.innerHTML = html`<div class="alert alert-error shake">${icon('alert')}<div>${alertText}</div></div>`;
  }
  const firstBad = form.querySelector('.field.has-error .input, .field.has-error .select');
  if (firstBad) firstBad.focus();
}

/** Shows an ApiError on a form: field messages under their fields, anything else in the alert. */
export function showApiError(form, error) {
  const hasFieldErrors = Object.keys(error.fieldErrors).length > 0;
  const general = hasFieldErrors ? '' : html`<span class="code">${error.status || ''}</span>${error.message}`;
  showFieldErrors(form, error.fieldErrors, general);
}

/** The browser-side checks. rules = { email: ['required', 'email'], password: ['required', ['min', 6]] } */
export function checkForm(form, rules) {
  const values = readForm(form);
  if (form.elements._skipChecks && form.elements._skipChecks.checked) {
    clearErrors(form);
    return values;
  }
  const errors = {};
  for (const [name, checks] of Object.entries(rules)) {
    const value = values[name] ?? '';
    for (const check of checks) {
      const [rule, limit] = Array.isArray(check) ? check : [check];
      let message = '';
      if (rule === 'required' && value === '') message = 'This field is required';
      else if (value === '') continue;
      else if (rule === 'email' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) message = 'Enter an e-mail like name@club.com';
      else if (rule === 'min' && value.length < limit) message = `Use at least ${limit} characters`;
      else if (rule === 'max' && value.length > limit) message = `Use at most ${limit} characters`;
      else if (rule === 'money' && !/^\d{1,8}(\.\d{1,2})?$/.test(value)) message = 'Enter an amount like 22.80 (at most 2 decimals)';
      else if (rule === 'positive' && !(Number(value) > 0)) message = 'Must be more than 0';
      else if (rule === 'integer' && !/^\d+$/.test(value)) message = 'Enter a whole number';
      if (message) {
        errors[name] = message;
        break;
      }
    }
  }
  if (Object.keys(errors).length > 0) {
    showFieldErrors(form, errors);
    return null;
  }
  clearErrors(form);
  return values;
}

/** One labelled input with a place for its error message. */
export function field({ name, label, type = 'text', value = '', placeholder = '', hint = '', suffix = '', attrs = '' }) {
  const input = html`<input class="input" id="f-${name}" name="${name}" type="${type}" value="${value}"
      placeholder="${placeholder}" ${raw(attrs)}>`;
  return html`<div class="field">
    <label for="f-${name}">${label}</label>
    ${suffix ? html`<div class="input-group">${input}<span class="suffix">${suffix}</span></div>` : input}
    ${hint ? html`<span class="hint">${hint}</span>` : ''}
    <span class="field-error"></span>
  </div>`;
}

export function selectField({ name, label, options, value = '', hint = '' }) {
  return html`<div class="field">
    <label for="f-${name}">${label}</label>
    <select class="select" id="f-${name}" name="${name}">
      ${options.map((option) => html`<option value="${option.value}" ${String(option.value) === String(value) ? raw('selected') : ''}>${option.label}</option>`)}
    </select>
    ${hint ? html`<span class="hint">${hint}</span>` : ''}
    <span class="field-error"></span>
  </div>`;
}

/**
 * A choice between a few values (e.g. CASH / CARD / BANK_TRANSFER) that looks like a toggle.
 * The chosen value is kept in a hidden input, so readForm() reads it like any other field.
 */
export function segmentedInput(name, options, value) {
  return html`<input type="hidden" name="${name}" value="${value}">
    <div class="segmented block" data-segmented="${name}">
      ${options.map((option) => html`<button type="button" data-value="${option.value}"
        class="${String(option.value) === String(value) ? 'active' : ''}">${option.label}</button>`)}
    </div>`;
}

document.addEventListener('click', (event) => {
  const button = event.target.closest('[data-segmented] button');
  if (!button) return;
  const group = button.parentElement;
  group.querySelectorAll('button').forEach((other) => other.classList.toggle('active', other === button));
  const input = group.previousElementSibling;
  input.value = button.dataset.value;
  input.dispatchEvent(new Event('change', { bubbles: true }));
});

/**
 * What to put in the JSON for a typed value: a number when it looks like one, otherwise the text itself,
 * so that "abc" reaches the server and comes back as "'abc' is not a valid value for 'amount'".
 */
export function jsonValue(text) {
  if (text === '') return null;
  return /^-?\d+(\.\d+)?$/.test(text) ? Number(text) : text;
}

// ---------- Empty and loading states ----------

export function emptyState(iconName, title, text = '') {
  return html`<div class="empty"><div class="empty-icon">${icon(iconName, 'icon-lg')}</div><b>${title}</b>${text ? html`<span>${text}</span>` : ''}</div>`;
}

export function errorState(error) {
  return html`<div class="alert alert-error">${icon('alert')}<div><span class="code">${error.status || ''}</span>${error.message}</div></div>`;
}

export function skeletonCards(count, height = 110) {
  return html`${Array.from({ length: count }, () => html`<div class="skeleton" style="height:${height}px;border-radius:14px"></div>`)}`;
}

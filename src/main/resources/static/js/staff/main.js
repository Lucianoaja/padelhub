// Staff console: the sidebar, the top bar and switching between pages.
// Each page lives in its own file and exports one render function.
import { api, signOut } from '../api.js';
import { html, icon, LOGO, avatar, toast, toastError, withLoading } from '../ui.js';
import { user, can, view, setRedraw, ROLE_NAMES } from './common.js';
import { renderDashboard } from './dashboard.js';
import { renderSchedule } from './schedule.js';
import { renderMembers } from './members.js';
import { renderCourts } from './courts.js';
import { renderPlans } from './plans.js';
import { renderPayouts } from './payouts.js';
import { renderAudit } from './audit.js';
import { renderUsers } from './users.js';
import { renderMyLessons, renderMyPayouts } from './coach.js';

const STAFF = ['RECEPTIONIST', 'MANAGER', 'ADMIN'];

const PAGES = [
  { id: 'dashboard', group: 'Club', label: 'Dashboard', icon: 'chart', roles: STAFF, render: renderDashboard,
    subtitle: 'How the club is doing today and this week' },
  { id: 'schedule', group: 'Club', label: 'Schedule', icon: 'grid', roles: STAFF, render: renderSchedule,
    subtitle: 'Every court, every slot of the day' },
  { id: 'members', group: 'Club', label: 'Members', icon: 'users', roles: STAFF, render: renderMembers,
    subtitle: 'Profiles, plans and accounts' },
  { id: 'courts', group: 'Setup', label: 'Courts and prices', icon: 'court', roles: STAFF, render: renderCourts,
    subtitle: 'Indoor and outdoor courts, base prices and status' },
  { id: 'plans', group: 'Setup', label: 'Membership plans', icon: 'tag', roles: STAFF, render: renderPlans,
    subtitle: 'Fees, discounts, booking window and monthly quota' },
  { id: 'payouts', group: 'Money', label: 'Coach payouts', icon: 'euro', roles: ['MANAGER'], render: renderPayouts,
    subtitle: 'Pay coaches for completed, fully paid lessons' },
  { id: 'audit', group: 'Money', label: 'Audit log', icon: 'history', roles: ['MANAGER'], render: renderAudit,
    subtitle: 'Who changed prices, plans, payments, refunds, fees and payouts' },
  { id: 'users', group: 'Admin', label: 'Users and roles', icon: 'shield', roles: ['ADMIN'], render: renderUsers,
    subtitle: 'Staff logins, roles and coaches' },
  { id: 'lessons', group: 'Coaching', label: 'My lessons', icon: 'calendar', roles: ['COACH'], render: renderMyLessons,
    subtitle: 'The lessons and clinics you teach' },
  { id: 'mypayouts', group: 'Coaching', label: 'My payouts', icon: 'euro', roles: ['COACH'], render: renderMyPayouts,
    subtitle: 'What the club has paid you' }
];

const FIRST_PAGE = { MANAGER: 'dashboard', RECEPTIONIST: 'schedule', ADMIN: 'users', COACH: 'lessons' };

const myPages = user ? PAGES.filter((page) => page.roles.includes(user.role)) : [];

function drawShell() {
  document.getElementById('logo').innerHTML = LOGO;
  document.getElementById('role-card').innerHTML = html`${avatar(user.fullName)}
    <div><b>${user.fullName}</b><span>${ROLE_NAMES[user.role].toUpperCase()}</span></div>`;

  let lastGroup = '';
  document.getElementById('side-nav').innerHTML = html`${myPages.map((page) => {
    const groupTitle = page.group !== lastGroup ? html`<div class="group">${page.group}</div>` : '';
    lastGroup = page.group;
    return html`${groupTitle}<a href="#${page.id}" data-page="${page.id}">${icon(page.icon)} ${page.label}</a>`;
  })}`;

  document.getElementById('top-actions').innerHTML = html`
    ${can('reminders') ? html`<button class="btn btn-ghost btn-sm" id="run-reminders" title="Remind every player of a reservation in the next 24 hours (never twice)">
      ${icon('send', 'icon-sm')} Run reminders</button>` : ''}
    <button class="btn btn-ghost btn-sm" id="sign-out">${icon('logout', 'icon-sm')} Sign out</button>`;

  document.getElementById('sign-out').addEventListener('click', signOut);
  const reminders = document.getElementById('run-reminders');
  if (reminders) {
    reminders.addEventListener('click', () => withLoading(reminders, async () => {
      try {
        const result = await api.post('/api/notifications/reminders');
        toast('Reminder job finished', result.playersReminded === 0
          ? 'Nobody needed a reminder: everyone playing in the next 24 hours was already reminded.'
          : `${result.playersReminded} player${result.playersReminded === 1 ? '' : 's'} reminded in the app and by (mock) e-mail.`);
      } catch (error) {
        toastError(error);
      }
    }));
  }
}

function currentPage() {
  const id = window.location.hash.substring(1);
  return myPages.find((page) => page.id === id) || myPages.find((page) => page.id === FIRST_PAGE[user.role]);
}

function route() {
  const page = currentPage();
  document.querySelectorAll('[data-page]').forEach((link) => link.classList.toggle('active', link.dataset.page === page.id));
  document.getElementById('page-title').textContent = page.label;
  document.getElementById('crumbs').textContent = page.subtitle;
  document.title = `PadelHub · ${page.label}`;
  view.classList.remove('view');
  void view.offsetWidth; // restart the fade-in animation
  view.classList.add('view');
  page.render();
}

// requireRole (in common.js) already sent members and signed-out visitors back to the sign-in page
if (user) {
  drawShell();
  setRedraw(() => currentPage().render());
  window.addEventListener('hashchange', route);
  route();
}

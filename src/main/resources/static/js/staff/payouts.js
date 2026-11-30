// Coach payouts (manager): choose a coach, a period and a rule. The server builds the rule object
// (PercentageCommission or HourlyFeeCommission, two classes behind the CommissionRule interface)
// and adds up only the COMPLETED and fully paid lessons of that period.
import { api } from '../api.js';
import {
  html, icon, money, dayLabel, dateTimeLabel, today, addDays, avatar, toast, withLoading, emptyState, errorState,
  skeletonCards, field, selectField, checkForm, showApiError, serverCheckToggle, segmentedInput, jsonValue
} from '../ui.js';
import { view, refreshPage } from './common.js';

const RULES = [{ value: 'PERCENTAGE', label: '% of lesson revenue' }, { value: 'HOURLY_FEE', label: 'Fee per hour taught' }];

export async function renderPayouts() {
  view.innerHTML = html`<div class="grid grid-main-side">${skeletonCards(1, 420)}${skeletonCards(1, 420)}</div>`;
  try {
    const coaches = await api.get('/api/coaches');
    const history = (await Promise.all(coaches.map((coach) => api.get(`/api/coaches/${coach.id}/payouts`)))).flat()
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    draw(coaches, history);
  } catch (error) {
    view.innerHTML = errorState(error);
  }
}

function draw(coaches, history) {
  view.innerHTML = html`
    <div class="grid grid-main-side">
      <section class="card">
        <div class="card-head"><div><h2>${icon('euro')} New payout</h2>
          <p class="small muted">Only lessons that are COMPLETED and fully paid count, and each lesson is paid once.</p></div></div>
        <div class="card-body">
          <form id="payout-form" novalidate>
            <div data-form-alert style="margin-bottom:10px"></div>
            ${selectField({ name: 'coachId', label: 'Coach', options: coaches.map((c) => ({ value: c.id, label: `${c.fullName} · ${c.level} · ${money(c.hourlyRate)}/h` })) })}
            <div class="form-row">
              ${field({ name: 'periodStart', label: 'From', type: 'date', value: addDays(today(), -30) })}
              ${field({ name: 'periodEnd', label: 'To', type: 'date', value: today() })}
            </div>
            <div class="field"><span class="label">Rule</span>${segmentedInput('ruleType', RULES, 'PERCENTAGE')}<span class="field-error"></span></div>
            ${field({ name: 'rate', label: 'Rate', value: '60', suffix: '%', attrs: 'inputmode="decimal"' })}
            <div class="alert alert-info" id="rule-explained" style="margin-bottom:12px"></div>
            ${serverCheckToggle()}
            <button class="btn btn-primary" id="create-payout" type="submit" style="margin-top:14px">${icon('check', 'icon-sm')} Create payout</button>
          </form>
        </div>
      </section>
      <div class="stack">
        <section class="card">
          <div class="card-head"><h2>${icon('coach')} Coaches</h2></div>
          <div class="list">${coaches.map((c) => html`<div class="list-item">${avatar(c.fullName)}
            <div class="grow"><div class="title">${c.fullName}</div><div class="sub">${c.level} · ${money(c.hourlyRate)} per hour</div></div>
            ${c.active ? html`<span class="pill pill-good">Active</span>` : html`<span class="pill">Inactive</span>`}</div>`)}</div>
        </section>
        <section class="card">
          <div class="card-head"><h2>${icon('history')} Payout history</h2><span class="small muted">${history.length} payout${history.length === 1 ? '' : 's'}</span></div>
          ${history.length === 0 ? emptyState('euro', 'No payouts yet', 'Create the first one with the form.') : html`
          <div class="list">${history.map((p) => html`<div class="list-item">
            <div class="grow"><div class="title">${p.coachName} · ${money(p.amount)}</div>
              <div class="sub">${dayLabel(p.periodStart)} to ${dayLabel(p.periodEnd)} · ${p.ruleUsed} · ${dateTimeLabel(p.createdAt)}</div></div></div>`)}</div>`}
        </section>
      </div>
    </div>`;

  const form = view.querySelector('#payout-form');
  const explain = () => {
    const percentRule = form.elements.ruleType.value === 'PERCENTAGE';
    form.querySelector('[name="rate"]').closest('.input-group').querySelector('.suffix').textContent = percentRule ? '%' : '€/h';
    const rate = form.elements.rate.value || '…';
    view.querySelector('#rule-explained').innerHTML = html`${icon('info')}<div>${percentRule
      ? `The coach gets ${rate}% of what each lesson brought in (a 45.00 lesson at 60% pays 27.00).`
      : `The coach gets ${rate} € for every hour taught (a 90-minute lesson at 20 €/h pays 30.00).`}</div>`;
  };
  explain();
  form.addEventListener('change', explain);
  form.addEventListener('input', explain);

  form.addEventListener('submit', (event) => {
    event.preventDefault();
    withLoading(view.querySelector('#create-payout'), async () => {
      // Format checks only: the 0-100 range belongs to PercentageCommission, so the server checks it
      const values = checkForm(form, { coachId: ['required'], periodStart: ['required'], periodEnd: ['required'], rate: ['required', 'money'] });
      if (!values) return;
      try {
        const payout = await api.post('/api/payouts', {
          coachId: Number(values.coachId), periodStart: values.periodStart, periodEnd: values.periodEnd,
          ruleType: values.ruleType, rate: jsonValue(values.rate)
        });
        toast('Payout created', `${payout.coachName}: ${money(payout.amount)} (${payout.ruleUsed}). Saved in the audit log.`);
        refreshPage();
      } catch (error) {
        // Put the rule's and the period's own messages under their fields
        if (error.status === 400 && /commission|hourly fee/i.test(error.message)) error.fieldErrors.rate = error.message;
        if (error.status === 400 && error.message.startsWith('The period ends')) error.fieldErrors.periodEnd = error.message;
        showApiError(form, error);
      }
    });
  });
}

const find = selector => document.querySelector(selector);
const back = find('#back');
const headline = find('#headline');
const route = find('#route');
const reward = find('#reward');
const footer = find('#route-footer');
const hint = find('#hint');
const action = find('#action');
let current;
let labels;
let routeRequest = false;

function displayText(element, value) {
  if (element.textContent !== value) element.textContent = value;
}

function showStop(id, stop, active, complete) {
  const row = find(`#${id}`);
  row.classList.toggle('active', active);
  row.classList.toggle('complete', complete);
  if (active) row.setAttribute('aria-current', 'step');
  else row.removeAttribute('aria-current');
  displayText(row.querySelector('.coords'), stop.coords);
  displayText(row.querySelector('.world'), stop.world);
}

function show(next) {
  if (!next?.stage) return;
  current = next;
  displayText(headline, next.headline);
  route.hidden = !next.pickup;
  reward.hidden = route.hidden;
  if (!route.hidden) {
    const pickupDone = next.stage === 'dropoff' || next.stage === 'complete';
    showStop('pickup', next.pickup, !pickupDone, pickupDone);
    showStop('dropoff', next.dropoff, next.stage === 'dropoff', next.stage === 'complete');
    displayText(find('#reward-item'), next.reward);
  }
  footer.hidden = !next.action || (typeof boardMode === 'string' && boardMode !== 'admin');
  displayText(action, next.action || '');
  action.disabled = !next.ready;
  hint.hidden = !next.action;
  displayText(hint, next.hint || '');
}

window.slateDeliveryRender = (config, palette, state) => {
  if (labels !== config) {
    labels = config;
    document.documentElement.lang = config.lang;
    find('#title').textContent = config.title;
    find('#pickup h3').textContent = config.pickup;
    find('#dropoff h3').textContent = config.dropoff;
    find('#reward-label').textContent = config.reward;
    back.setAttribute('aria-label', config.back);
  }
  for (const [name, value] of Object.entries(palette)) {
    document.documentElement.style.setProperty(`--${name}`, value);
  }
  if (current !== state) show(state);
  if (typeof configureBoard === 'function') configureBoard(config);
};

back.addEventListener('click', () => {
  if (typeof boardBack !== 'function' || !boardBack()) parent.slateDeliveryAction(window, 'back');
});
action.addEventListener('click', async () => {
  if (action.disabled || !current || routeRequest) return;
  routeRequest = true;
  try {
    await parent.slateDeliveryAction(window, current.stage);
  } finally {
    routeRequest = false;
  }
});

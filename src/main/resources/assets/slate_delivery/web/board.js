const boardPage = find('#board-page');
const boardTabs = find('#board-tabs');
const boardFooter = find('#board-footer');
const boardNotice = find('#board-notice');
const serverRoute = find('#server-route');
const words = {
  en: {
    board:'Board', mine:'My orders', claims:'Pickups', history:'History', server:'Server route', new:'New listing',
    empty_history:'Completed and cancelled listings will appear here.', completed:'Completed', cancelled:'Cancelled', closed_at:'Closed', counterpart:'Other player',
    cancel_locked:'The courier has the parcel. The delivery is protected for 30 minutes from pickup.',
    cancel_unlock:'Cancellation available after',
    delivery:'Delivery', parcel_delivery:'Parcel delivery', buy:'Buying', sell:'Selling', all:'All', goods:'Cargo', wanted:'Wanted item',
    selling:'Item for sale', payment:'Payment', reward:'Courier reward', from:'Pickup', to:'Drop-off',
    here:'Use my position', coordinates:'X · Y · Z', note:'Description (optional)',
    select:'Choose from inventory', choose:'Choose item', search:'Item or mod name', modded:'Modded',
    no_items:'No items found.', select_item:'Choose both items before publishing.', empty:'No listings yet.',
    previous:'Previous page', next:'Next page', close:'Close', order_type:'Listing type', dimension:'Dimension',
    inspect:'Inspect', item_details:'Item details', item_gone:'Item details are unavailable.',
    no_details:'No additional attributes.', make_offer:'Make an offer', offer_payment:'Your offered payment',
    offers:'Offers', offer:'Offer', send_offer:'Send offer', accept_offer:'Accept offer', decline_offer:'Decline', withdraw_offer:'Withdraw offer',
    incoming_offers:'Incoming offers', message_author:'Message author', chat_unavailable:'The author’s Messenger chat is unavailable.',
    offer_reserved:'The offered stack is reserved until the seller responds or you withdraw it.',
    offer_accept_confirm:'Accept this offer and exchange the items?', offer_decline_confirm:'Decline this offer and return the reserved payment?',
    offer_withdraw_confirm:'Withdraw your offer and return the payment to Pickups?', offer_exists:'You already have an offer on this listing.',
    offer_limit:'The limit for open offers has been reached.', offer_ok:'Offer sent. You can follow it under My orders.',
    accept_offer_ok:'Offer accepted. Your items are in Pickups.', decline_offer_ok:'Offer declined.',
    withdraw_offer_ok:'Offer withdrawn. Your items are in Pickups.',
    empty_mine:'Your listings and accepted deliveries will appear here.', empty_claims:'Nothing to pick up yet.',
    loading:'Loading listings…', publish:'Publish listing', count:'Quantity', review:'Review listing',
    escrow:'The listed items from your inventory are reserved when you publish.',
    both:'The cargo and reward are reserved when you publish. After delivery, collect the cargo from Pickups.',
    standard:'Item requests match the standard item without custom modifications.',
    accept_delivery:'Accept delivery', accept_buy:'Sell to this player', accept_sell:'Buy item', accept:'Accept',
    cancel:'Cancel listing', abandon:'Give up delivery', pickup:'Collect parcel', deliver:'Hand over parcel',
    claim:'Collect', cancel_confirm:'Cancel this listing and return the reserved items to Pickups?',
    abandon_confirm:'Give up the delivery and make it available to other couriers?',
    confirm:'Confirm', keep:'Go back',
    assigned:'Courier assigned', open:'Open', carrying:'In transit', creator:'Posted by',
    reach_pickup:'Move closer to pickup.', reach_dropoff:'Parcel collected. Head to drop-off.', ready_dropoff:'Parcel collected. Ready to hand over.',
    create_ok:'Listing published.', cancel_ok:'Listing cancelled. Reserved items are in Pickups.',
    accept_ok:'Delivery accepted.', traded_ok:'Trade complete. Your items are in Pickups.',
    pickup_ok:'Parcel collected.', deliver_ok:'Delivered. Your reward is in Pickups.',
    claim_ok:'Items added to your inventory.', abandon_ok:'Delivery returned to the board.',
    gone:'This listing or pickup is no longer available.', not_yours:'This action is unavailable for your role.',
    missing_items:'You do not have the selected items or their quantity has changed.', invalid_item:'Check the item and quantity.',
    invalid_stop:'Enter valid coordinates for each stop.', same_stop:'Pick two different stops.',
    board_full:'The board is full.', too_many:'You can have up to eight open listings.',
    taken:'This listing has already been accepted.', busy:'Finish or give up your current delivery first.',
    too_far:'You are too far from the stop.', carrying_error:'You already have the parcel.',
    inventory_full:'Make room in your inventory first.', no_parcel:'Return to pickup for a replacement parcel.',
    invalid:'Check the listing details.', unavailable:'The server did not respond.',
    overworld:'Overworld', the_nether:'Nether', the_end:'The End'
  },
  ru: {
    board:'Лента', mine:'Мои заказы', claims:'Выдача', history:'История', server:'Заказ сервера', new:'Новое объявление',
    empty_history:'Здесь появятся завершённые и отменённые объявления.', completed:'Завершён', cancelled:'Отменён', closed_at:'Закрыт', counterpart:'Второй игрок',
    cancel_locked:'Посылка у курьера. Отмена заблокирована на 30 минут с момента выдачи.',
    cancel_unlock:'Отмена доступна после',
    delivery:'Доставка', parcel_delivery:'Доставка посылки', buy:'Куплю', sell:'Продам', all:'Все', goods:'Груз', wanted:'Искомый предмет',
    selling:'Предмет на продажу', payment:'Оплата', reward:'Награда курьеру', from:'Откуда забрать', to:'Куда отнести',
    here:'Моя позиция', coordinates:'X · Y · Z', note:'Описание (необязательно)',
    select:'Выбрать из инвентаря', choose:'Выбрать предмет', search:'Название предмета или мода', modded:'Модовые',
    no_items:'Предметы не найдены.', select_item:'Выбери оба предмета перед публикацией.', empty:'Пока нет объявлений.',
    previous:'Предыдущая страница', next:'Следующая страница', close:'Закрыть', order_type:'Тип объявления', dimension:'Измерение',
    inspect:'Осмотреть', item_details:'Предмет', item_gone:'Свойства предмета недоступны.',
    no_details:'Дополнительных свойств нет.', make_offer:'Предложить свою цену', offer_payment:'Твоя оплата',
    offers:'Предложения', offer:'Предложение', send_offer:'Отправить предложение', accept_offer:'Принять предложение', decline_offer:'Отклонить', withdraw_offer:'Отозвать предложение',
    incoming_offers:'Входящие предложения', message_author:'Написать автору', chat_unavailable:'Чат с автором недоступен.',
    offer_reserved:'Сервер резервирует оплату до ответа продавца или отзыва предложения.',
    offer_accept_confirm:'Принять предложение и обменять предметы?', offer_decline_confirm:'Отклонить предложение и вернуть оплату покупателю?',
    offer_withdraw_confirm:'Отозвать предложение и вернуть оплату в выдачу?', offer_exists:'Ты уже отправил предложение по этому объявлению.',
    offer_limit:'Достигнут лимит открытых предложений.', offer_ok:'Предложение отправлено. Его можно найти в «Моих заказах».',
    accept_offer_ok:'Предложение принято. Предметы в выдаче.', decline_offer_ok:'Предложение отклонено.',
    withdraw_offer_ok:'Предложение отозвано. Предметы в выдаче.',
    empty_mine:'Здесь появятся твои объявления и принятые доставки.', empty_claims:'Пока нечего забирать.',
    loading:'Загрузка объявлений…', publish:'Опубликовать', count:'Количество', review:'Проверить условия',
    escrow:'При публикации предметы из инвентаря резервируются.',
    both:'Груз и награда резервируются. После сдачи груз появится в разделе «Выдача».',
    standard:'Запрос принимает обычный предмет без изменённых свойств.',
    accept_delivery:'Взять доставку', accept_buy:'Продать игроку', accept_sell:'Купить предмет', accept:'Принять',
    cancel:'Отменить объявление', abandon:'Отказаться от доставки', pickup:'Забрать посылку', deliver:'Сдать посылку',
    claim:'Забрать', cancel_confirm:'Отменить объявление и вернуть зарезервированные предметы в выдачу?',
    abandon_confirm:'Отказаться от доставки и вернуть её в ленту?',
    confirm:'Подтвердить', keep:'Назад',
    assigned:'Курьер назначен', open:'Открыт', carrying:'В пути', creator:'Автор',
    reach_pickup:'Подойди к точке выдачи.', reach_dropoff:'Посылка получена. Дойди до точки сдачи.', ready_dropoff:'Посылка получена. Можно сдавать.',
    create_ok:'Объявление опубликовано.', cancel_ok:'Объявление отменено. Предметы в выдаче.',
    accept_ok:'Доставка принята.', traded_ok:'Обмен завершён. Предметы в выдаче.',
    pickup_ok:'Посылка получена.', deliver_ok:'Посылка сдана. Награда в выдаче.',
    claim_ok:'Предметы добавлены в инвентарь.', abandon_ok:'Заказ возвращён в ленту.',
    gone:'Это объявление или выдача больше недоступны.', not_yours:'Для тебя это действие недоступно.',
    missing_items:'Нужных предметов нет в инвентаре или их количество изменилось.', invalid_item:'Проверь предмет и количество.',
    invalid_stop:'Проверь координаты и измерение каждой точки.', same_stop:'Выбери две разные точки.',
    board_full:'Лента заполнена.', too_many:'Можно открыть до восьми объявлений.',
    taken:'Это объявление уже приняли.', busy:'Сначала закончи текущую доставку или откажись от неё.',
    too_far:'Ты слишком далеко от точки.', carrying_error:'Посылка уже у тебя.',
    inventory_full:'Освободи место в инвентаре.', no_parcel:'Вернись к точке выдачи за новой посылкой.',
    invalid:'Проверь условия объявления.', unavailable:'Сервер не ответил.',
    overworld:'Верхний мир', the_nether:'Нижний мир', the_end:'Край'
  }
};

let boardMode = 'admin';
let boardConfig;
let boardWords = words.en;
let boardData;
let boardOpen = false;
let boardFilter = 'all';
let returnTab = 'board';
let selectedOrder;
let confirmation;
let offerDraft;
let draftId;
let sequence = 0;
let pending;
let openChoice;
let choiceId = 0;
let courierDetail;

const line = (tag, value, className = '') => {
  const element = document.createElement(tag);
  element.textContent = value;
  if (className) element.className = className;
  return element;
};
const control = (label, run, className = '') => {
  const button = line('button', label, className);
  button.type = 'button';
  button.addEventListener('click', run);
  return button;
};
const w = key => boardWords[key] ?? key;
const itemLabel = item => `${item.count} × ${item.name}`;

function configureBoard(config) {
  if (boardConfig?.lang === config.lang && boardConfig?.boardAvailable === config.boardAvailable) {
    boardConfig = config;
    return;
  }
  boardConfig = config;
  boardWords = config.lang.startsWith('ru') ? words.ru : words.en;
  serverRoute.setAttribute('aria-label', w('server'));
  serverRoute.title = w('server');
  navigate(config.boardAvailable ? 'board' : 'admin');
}

window.slateDeliveryBoardOpen = visible => {
  boardOpen = visible;
  if (visible && boardConfig?.boardAvailable) refreshBoard();
  if (!visible) {
    inspectionSequence = null;
    if (inspection.open) inspection.close();
    openChoice?.close();
  }
};

function navigate(mode) {
  openChoice?.close();
  inspectionSequence = null;
  boardMode = mode;
  confirmation = null;
  offerDraft = false;
  boardPage.scrollTop = 0;
  notice('');
  renderBoard();
  if (mode !== 'admin') refreshBoard();
}

function boardBack() {
  if (inspection.open) { inspection.close(); return true }
  if (picker.open) { picker.close(); return true }
  if (openChoice) { openChoice.close(); return true }
  if (offerDraft) { offerDraft = false; renderBoard(); return true }
  if (!boardConfig?.boardAvailable || boardMode === 'board') return false;
  navigate(boardMode === 'detail' || boardMode === 'new' ? returnTab : 'board');
  return true;
}

window.slateDeliveryBack = boardBack;

serverRoute.addEventListener('click', () => navigate('admin'));

function notice(value) {
  boardNotice.hidden = !value;
  boardNotice.textContent = value;
}

function refreshBoard() {
  if (!boardOpen || boardMode === 'admin' || pending) return;
  parent.slateDeliveryBoard(window, { op:'view' });
}

setInterval(refreshBoard, 2200);

function submitBoard(op, fields) {
  if (pending) return;
  const next = { op, sequence:++sequence, ...fields };
  pending = next;
  notice('');
  parent.slateDeliveryBoard(window, next).then(reply => {
    if (!reply.sent && pending === next) fail();
  });
  setTimeout(() => { if (pending === next) fail() }, 5000);
}

function fail() {
  pending = null;
  if (!refreshCourierDetail(w('unavailable'))) notice(w('unavailable'));
}

window.slateDeliveryBoardUpdate = next => {
  const old = boardData;
  boardData = next;
  if (pending && pending.sequence === next.sequence) {
    const op = pending.op;
    pending = null;
    const status = next.status;
    if (op === 'contact' && next.contact) {
      if (!parent.slateDeliveryOpenMessages(window, next.contact)) notice(w('chat_unavailable'));
      return;
    }
    if (status === 'create' || status === 'offer') navigate('mine');
    else if (['traded', 'deliver', 'cancel', 'accept_offer', 'withdraw_offer'].includes(status)) navigate('claims');
    else if (status === 'abandon') navigate('board');
    else {
      const message = status === 'carrying' && op === 'pickup' ? w('carrying_error') : w(status);
      if (refreshCourierDetail(['accept', 'pickup'].includes(status) ? '' : message)) return;
      if (boardMode !== 'new' && !offerDraft) renderBoard();
    }
    notice(status === 'carrying' && op === 'pickup' ? w('carrying_error')
      : w(Object.hasOwn(boardWords, `${status}_ok`) ? `${status}_ok` : status));
    return;
  }
  if (boardMode === 'new' || boardMode === 'admin' || confirmation || offerDraft || inspection.open) return;
  if (refreshCourierDetail()) return;
  if (!old || JSON.stringify([old.orders, old.claims, old.archive]) !== JSON.stringify([next.orders, next.claims, next.archive])) renderBoard();
};

function renderBoard() {
  courierDetail = null;
  const admin = boardMode === 'admin';
  const tabs = ['board', 'mine', 'history', 'claims'].includes(boardMode);
  find('#route-page').hidden = !admin;
  footer.hidden = !admin || !current?.action;
  boardTabs.hidden = !tabs;
  boardPage.hidden = admin;
  boardPage.classList.toggle('board-detail', boardMode === 'detail');
  boardFooter.hidden = admin;
  serverRoute.hidden = !tabs;
  find('#title').textContent = boardMode === 'new' ? w('new') : boardConfig?.title || '';
  if (admin) return;
  const atTop = boardPage.scrollTop;
  boardTabs.replaceChildren();
  boardPage.replaceChildren();
  boardFooter.replaceChildren();
  if (tabs) {
    for (const tab of ['board', 'mine', 'history', 'claims']) {
      const count = tab === 'claims' ? boardData?.claims.length : 0;
      const button = control(count ? `${w(tab)} · ${count}` : w(tab), () => navigate(tab));
      button.setAttribute('aria-pressed', String(boardMode === tab));
      boardTabs.append(button);
    }
  }
  if (boardMode === 'new') renderForm();
  else if (!boardData) boardPage.append(line('p', w('loading'), 'board-empty'));
  else if (boardMode === 'detail') renderDetail();
  else if (boardMode === 'claims') renderClaims();
  else if (boardMode === 'history') renderHistory();
  else renderListings();
  boardPage.scrollTop = atTop;
  boardFooter.hidden = !boardFooter.childElementCount;
}

function showOrder(order) {
  selectedOrder = order.id;
  returnTab = boardMode;
  navigate('detail');
}

function renderListings() {
  const mine = boardMode === 'mine';
  if (!mine) {
    const offers = boardData.orders.filter(order => order.mine && offerCount(order));
    if (offers.length) {
      const notices = line('section', '', 'board-offer-notices');
      notices.append(line('h2', w('incoming_offers')));
      for (const order of offers) {
        const row = control('', () => showOrder(order), 'board-offer-notice');
        row.append(line('strong', order.note || itemLabel(order.goods)),
          line('small', `${w('offers')} · ${offerCount(order)}`, 'board-muted'));
        notices.append(row);
      }
      boardPage.append(notices);
    }
    const filters = line('div', '', 'board-filters');
    for (const type of ['all', 'delivery', 'buy', 'sell']) {
      const button = control(w(type), () => { boardFilter = type; renderBoard() });
      button.setAttribute('aria-pressed', String(type === boardFilter));
      filters.append(button);
    }
    boardPage.append(filters);
  }
  const list = boardData.orders.filter(order => mine ? order.mine || order.courier || offerCount(order) > 0
    : !order.mine && !order.courier && (boardFilter === 'all' || order.kind === boardFilter));
  if (!list.length) boardPage.append(line('p', w(mine ? 'empty_mine' : 'empty'), 'board-empty'));
  for (const order of list) {
    const card = control('', () => showOrder(order), `board-card ${order.kind}`);
    card.append(line('small', w(order.kind), 'board-type'), line('strong', itemLabel(order.goods)),
      line('span', itemLabel(order.payment), 'board-muted'));
    if (order.note) card.append(line('span', order.note, 'board-note'));
    if (mine && order.assigned) card.append(line('small', w(order.next === 'deliver' ? 'carrying' : 'assigned'), 'board-type'));
    if (mine && offerCount(order)) card.append(line('small', `${w('offers')} · ${offerCount(order)}`, 'board-type'));
    boardPage.append(card);
  }
  boardFooter.append(control(w('new'), () => {
    returnTab = boardMode;
    draftId = newId();
    navigate('new');
  }, 'board-primary'));
}

function newId() {
  if (crypto.randomUUID) return crypto.randomUUID();
  const bytes = crypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 15) | 64;
  bytes[8] = (bytes[8] & 63) | 128;
  const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('');
  return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-');
}

function renderClaims() {
  if (!boardData.claims.length) boardPage.append(line('p', w('empty_claims'), 'board-empty'));
  for (const item of boardData.claims) {
    const row = line('div', '', 'board-claim');
    row.append(line('strong', itemLabel(item)), control(w('claim'), () => submitBoard('claim', { id:item.id }), 'board-secondary'));
    boardPage.append(row);
  }
}

function dateLabel(time, options) {
  const locale = boardWords === words.ru ? 'ru' : 'en';
  return new Intl.DateTimeFormat(locale, options).format(time);
}

function renderHistory() {
  const archive = boardData.archive ?? [];
  if (!archive.length) boardPage.append(line('p', w('empty_history'), 'board-empty'));
  for (const order of archive) {
    const card = control('', () => showOrder(order), `board-card ${order.kind}`);
    const date = dateLabel(order.closedAt, { dateStyle:'short' });
    card.append(line('small', `${w(order.kind)} · ${w(order.outcome)}`, 'board-type'), line('strong', itemLabel(order.goods)),
      line('span', `${itemLabel(order.payment)} · ${date}`, 'board-muted'));
    if (order.note) card.append(line('span', order.note, 'board-note'));
    boardPage.append(card);
  }
}

function worldLabel(dimension) {
  const id = dimension.replace(/^minecraft:/, '');
  return w(id) === id ? dimension : w(id);
}

function pair(label, value) {
  const row = line('div', '', 'board-pair');
  row.append(line('span', label, 'board-muted'), line('strong', value));
  return row;
}

const offerCount = order => order.offers?.length ?? 0;

function courierRoute(order) { return order.kind === 'delivery' && !order.mine; }

function refreshCourierDetail(message) {
  const detail = courierDetail;
  if (boardMode !== 'detail' || !detail || detail.id !== selectedOrder) return false;
  const order = boardData?.orders.find(row => row.id === detail.id);
  if (!order || !courierRoute(order)) return false;
  const stage = order.courier ? order.next : 'accept';
  const ready = stage === 'accept' || order.ready;
  if (message !== undefined || detail.stage !== stage || detail.ready !== ready) detail.message = message || '';
  detail.stage = stage;
  detail.ready = ready;
  const nextStop = stage === 'deliver' ? 'to' : 'from';
  for (const [stop, row] of Object.entries(detail.stops)) {
    row.classList.toggle('active', stop === nextStop);
    if (stop === nextStop) row.setAttribute('aria-current', 'step');
    else row.removeAttribute('aria-current');
  }
  const label = w(stage === 'accept' ? 'accept_delivery' : stage);
  if (detail.action.textContent !== label) detail.action.textContent = label;
  detail.action.disabled = !ready;
  detail.abandon.hidden = stage === 'accept';
  const guidance = stage === 'deliver' ? w(ready ? 'ready_dropoff' : 'reach_dropoff')
    : stage === 'pickup' && !ready ? w('reach_pickup') : '';
  const hint = detail.message || guidance;
  if (detail.hint.textContent !== hint) detail.hint.textContent = hint;
  detail.hint.hidden = !hint;
  detail.meta.hidden = detail.hint.hidden && detail.abandon.hidden;
  return true;
}

function itemPair(label, item, id, type) {
  const row = line('div', '', 'board-item');
  const summary = line('div', '', 'board-item-summary');
  summary.append(line('span', label, 'board-muted'), line('strong', itemLabel(item)));
  const button = control(w('inspect'), () => inspectItem(id, type), 'board-secondary inspect-item');
  button.setAttribute('aria-label', `${w('inspect')}: ${item.name}`);
  row.append(summary, button);
  return row;
}

function renderDetail() {
  const order = boardData.orders.find(entry => entry.id === selectedOrder)
    ?? boardData.archive?.find(entry => entry.id === selectedOrder);
  if (!order) { boardPage.append(line('p', w('gone'), 'board-empty')); return }
  const title = order.note.trim() || w(order.kind === 'delivery' ? 'parcel_delivery' : order.kind);
  const heading = line('div', '', 'board-detail-heading');
  heading.append(line('h2', title));
  const author = line('div', '', 'board-author');
  const byline = line('span', '', 'board-byline');
  byline.append(line('span', w('creator'), 'board-muted'), ' ', line('strong', order.author));
  author.append(byline);
  if (!order.mine && boardConfig.chatAvailable) {
    author.append(control(w('message_author'), () => submitBoard('contact', {id: order.id}),
      'board-secondary board-message-author'));
  }
  heading.append(author);
  boardPage.append(heading);
  if (order.outcome) {
    const date = dateLabel(order.closedAt, { dateStyle:'short', timeStyle:'short' });
    boardPage.append(pair(w('closed_at'), `${w(order.outcome)} · ${date}`));
    if (order.mine && order.counterpart) boardPage.append(pair(w('counterpart'), order.counterpart));
  }
  const items = line('div', '', 'board-detail-items');
  items.append(itemPair(w(order.kind === 'delivery' ? 'goods' : order.kind === 'buy' ? 'wanted' : 'selling'), order.goods, order.id, 'goods'),
    itemPair(w(order.kind === 'delivery' ? 'reward' : 'payment'), order.payment, order.id, 'payment'));
  boardPage.append(items);
  const stops = {};
  if (order.from && order.to) {
    const route = line('ol', '', 'board-detail-route');
    for (const stop of ['from', 'to']) {
      const position = order[stop];
      const row = line('li', '', 'board-stop');
      const place = line('div', '', 'board-stop-place');
      place.append(line('span', w(stop)), line('small', worldLabel(position.dimension), 'board-muted'));
      row.append(place, line('strong', `${position.x} · ${position.y} · ${position.z}`));
      stops[stop] = row;
      route.append(row);
    }
    boardPage.append(route);
  }
  if (order.outcome) return;
  const act = (op, id = order.id) => submitBoard(op, { id });
  const review = (op, label, id = order.id) => { confirmation = { op, label, id }; renderBoard() };
  if (confirmation) {
    boardFooter.append(line('p', confirmation.label, 'board-muted'),
      control(w('confirm'), () => { const { op, id } = confirmation; confirmation = null; act(op, id) }, 'board-primary'),
      control(w('keep'), () => { confirmation = null; renderBoard() }, 'board-secondary'));
    return;
  }
  if (offerDraft) {
    const form = document.createElement('form');
    const offered = itemField(w('offer_payment'), true);
    form.append(offered.block, line('p', w('offer_reserved'), 'board-muted'));
    form.addEventListener('submit', event => {
      event.preventDefault();
      const payment = offered.value();
      if (!payment) { notice(w('select')); return }
      submitBoard('offer', { id:order.id, payment });
    });
    boardPage.append(form);
    boardFooter.append(control(w('send_offer'), () => form.requestSubmit(), 'board-primary'),
      control(w('keep'), () => { offerDraft = false; renderBoard() }, 'board-secondary'));
    return;
  }
  if (offerCount(order)) {
    boardPage.append(line('h3', w('offers'), 'offers-heading'));
    for (const offer of order.offers) {
      const card = line('section', '', 'offer-card');
      card.append(itemPair(order.mine ? offer.bidder : w('offer'), offer.payment, offer.id, 'offer'));
      const actions = line('div', '', 'offer-actions');
      if (order.mine) actions.append(control(w('accept_offer'), () => review('accept_offer', w('offer_accept_confirm'), offer.id), 'board-secondary'),
        control(w('decline_offer'), () => review('decline_offer', w('offer_decline_confirm'), offer.id), 'board-secondary'));
      else actions.append(control(w('withdraw_offer'), () => review('withdraw_offer', w('offer_withdraw_confirm'), offer.id), 'board-secondary'));
      card.append(actions);
      boardPage.append(card);
    }
  }
  if (order.mine) {
    if (order.cancelAfter) {
      const date = dateLabel(order.cancelAfter, { timeStyle:'short' });
      boardFooter.append(line('p', `${w('cancel_unlock')} ${date}`, 'board-muted'));
    }
    const cancel = control(w('cancel'), () => review('cancel', w('cancel_confirm')), 'board-secondary');
    cancel.disabled = Boolean(order.cancelAfter);
    boardFooter.append(cancel);
  }
  else if (courierRoute(order)) {
    const hint = line('p', '', 'board-muted courier-guidance');
    hint.setAttribute('role', 'status');
    const button = control('', () => act(courierDetail.stage), 'board-primary');
    const abandon = control(w('abandon'), () => review('abandon', w('abandon_confirm')), 'board-secondary');
    const meta = line('div', '', 'courier-meta');
    meta.append(hint, abandon);
    courierDetail = { id:order.id, stops, hint, action:button, abandon, meta };
    boardFooter.append(meta, button);
    refreshCourierDetail();
  } else {
    const label = w(`accept_${order.kind}`);
    boardFooter.append(control(label, () => review('accept', `${label} · ${itemLabel(order.goods)} / ${itemLabel(order.payment)}`), 'board-primary'));
    if (order.kind === 'sell' && !offerCount(order)) boardFooter.append(control(w('make_offer'), () => {
      offerDraft = true;
      renderBoard();
      boardPage.querySelector('form')?.scrollIntoView({ block:'nearest' });
    }, 'board-secondary'));
  }
}

function field(label, input) {
  const wrapper = line('label', '', 'board-field');
  wrapper.append(line('span', label), input);
  return wrapper;
}

document.addEventListener('pointerdown', event => {
  if (openChoice && !openChoice.block.contains(event.target)) openChoice.close();
});

function choiceField(label, choices, initial, changed = () => {}) {
  const block = line('div', '', 'board-choice');
  const trigger = control('', () => list.hidden ? show() : close(), 'board-choice-trigger');
  const list = line('div', '', 'board-choice-list');
  list.id = `delivery-choice-${++choiceId}`;
  list.hidden = true;
  list.setAttribute('role', 'listbox');
  list.setAttribute('aria-label', label);
  trigger.setAttribute('role', 'combobox');
  trigger.setAttribute('aria-haspopup', 'listbox');
  trigger.setAttribute('aria-controls', list.id);
  trigger.setAttribute('aria-expanded', 'false');

  let selected = Math.max(0, choices.findIndex(entry => entry.value === initial));
  let active = selected;
  const options = choices.map((entry, index) => {
    const option = line('div', entry.label, 'board-choice-option');
    option.id = `${list.id}-${index}`;
    option.dataset.value = entry.value;
    option.setAttribute('role', 'option');
    option.addEventListener('click', () => select(index));
    return option;
  });
  list.append(...options);
  block.append(trigger, list);

  function update() {
    trigger.textContent = choices[selected].label;
    trigger.dataset.value = choices[selected].value;
    trigger.setAttribute('aria-label', `${label}: ${choices[selected].label}`);
    for (const [index, option] of options.entries()) option.setAttribute('aria-selected', String(index === selected));
  }

  function highlight(index) {
    options[active].removeAttribute('data-active');
    active = Math.max(0, Math.min(options.length - 1, index));
    options[active].setAttribute('data-active', '');
    trigger.setAttribute('aria-activedescendant', options[active].id);
    options[active].scrollIntoView({ block:'nearest' });
  }

  function show(index = selected) {
    openChoice?.close();
    openChoice = { block, close };
    list.hidden = false;
    trigger.setAttribute('aria-expanded', 'true');
    highlight(index);
  }

  function close() {
    list.hidden = true;
    trigger.setAttribute('aria-expanded', 'false');
    trigger.removeAttribute('aria-activedescendant');
    options[active].removeAttribute('data-active');
    if (openChoice?.block === block) openChoice = null;
  }

  function select(index) {
    const different = index !== selected;
    selected = index;
    close();
    update();
    trigger.focus({ preventScroll:true });
    if (different) changed();
  }

  trigger.addEventListener('blur', close);
  for (const option of options) option.addEventListener('mousedown', event => event.preventDefault());
  trigger.addEventListener('keydown', event => {
    switch (event.key) {
      case 'ArrowDown':
      case 'ArrowUp': {
        const step = event.key === 'ArrowDown' ? 1 : -1;
        if (list.hidden) show(selected);
        else highlight(active + step);
        break;
      }
      case 'Home':
      case 'End':
        if (list.hidden) return;
        highlight(event.key === 'Home' ? 0 : options.length - 1);
        break;
      case 'Enter':
      case ' ':
        if (list.hidden) show();
        else select(active);
        break;
      case 'Escape':
        if (list.hidden) return;
        close();
        break;
      default: return;
    }
    event.preventDefault();
  });
  update();
  return {
    block,
    value: () => choices[selected].value,
    set: value => {
      const index = choices.findIndex(entry => entry.value === value);
      if (index >= 0) { selected = index; update() }
    }
  };
}

function quantity() {
  const input = document.createElement('input');
  input.type = 'number';
  input.min = '1';
  input.max = '99';
  input.value = '1';
  input.required = true;
  return input;
}

function itemField(label, escrow) {
  const block = line('fieldset', '', 'board-fieldset');
  block.append(line('legend', label));
  const count = quantity();
  let chosen;
  const choose = control(w(escrow ? 'select' : 'choose'), () => {
    openPicker(label, escrow, item => {
      chosen = item;
      choose.replaceChildren(itemTile(item, escrow));
      count.max = escrow ? Math.min(item.count, item.max) : item.max;
      if (count.valueAsNumber > Number(count.max)) count.value = count.max;
    });
  }, 'choose-item');
  choose.setAttribute('aria-label', label);
  block.append(choose, field(w('count'), count));
  return { block, value: () => {
    if (!chosen) return null;
    const identity = escrow ? { slot:chosen.slot, fingerprint:chosen.fingerprint } : { item:chosen.item };
    return { ...identity, count:count.valueAsNumber };
  } };
}

const picker = find('#item-picker');
const inspection = find('#item-details');
const inspectBody = find('#inspect-body');
const pickerSearch = find('#picker-search');
const pickerResults = find('#picker-results');
const pickerPages = find('.picker-pages');
const pickerFilters = [...picker.querySelectorAll('[data-modded]')];
const pickerPrev = find('#picker-prev');
const pickerNext = find('#picker-next');
let choosing;
let pickerRequest = 0;
let searchTimer;
let inspectionSequence = null;

function inspectItem(id, item) {
  const ticket = ++sequence;
  inspectionSequence = ticket;
  const failed = () => {
    if (inspectionSequence === ticket) {
      inspectionSequence = null;
      notice(w('item_gone'));
    }
  };
  parent.slateDeliveryBoard(window, { op:'inspect', id, item, sequence:ticket }).then(reply => {
    if (!reply.sent) failed();
  }, failed);
  setTimeout(failed, 3000);
}

window.slateDeliveryInspection = async result => {
  if (result.sequence !== inspectionSequence) return;
  if (!result.name) {
    inspectionSequence = null;
    notice(w('item_gone'));
    return;
  }
  const contents = document.createDocumentFragment();
  contents.append(itemTile({ name:result.name, mod:'', count:result.count, icon:result.icon }, result.count > 1));
  if (!result.lines?.length) contents.append(line('p', w('no_details'), 'board-muted'));
  for (const segments of result.lines || []) {
    const row = line('p', '', 'inspect-line');
    for (const segment of segments) {
      const span = line('span', segment.text);
      if (segment.bold) span.style.fontWeight = '700';
      if (segment.italic) span.style.fontStyle = 'italic';
      if (segment.underlined) span.style.textDecoration = 'underline';
      if (Number.isInteger(segment.color) && segment.color >= 0 && segment.color <= 0xffffff) {
        span.style.setProperty('--tooltip-color', `#${segment.color.toString(16).padStart(6, '0')}`);
      }
      row.append(span);
    }
    contents.append(row);
  }
  const icon = contents.querySelector('img');
  if (icon) await icon.decode().catch(() => icon.remove());
  if (result.sequence !== inspectionSequence) return;
  inspectionSequence = null;
  find('#inspect-title').textContent = w('item_details');
  find('#inspect-close').setAttribute('aria-label', w('close'));
  inspectBody.replaceChildren(contents);
  if (!inspection.open) inspection.showModal();
  inspectBody.scrollTop = 0;
};

find('#inspect-close').addEventListener('click', () => inspection.close());
inspection.addEventListener('close', () => {
  if (!inspection.open && inspectionSequence === null && boardMode === 'detail' && !offerDraft) renderBoard();
});

function itemTile(item, owned) {
  const row = line('span', '', 'item-tile');
  const icon = line('span', '', 'item-tile-icon');
  if (item.icon) {
    const image = document.createElement('img');
    image.alt = '';
    image.src = item.icon;
    icon.append(image);
  } else {
    icon.classList.add('item-tile-missing');
    icon.textContent = item.name.slice(0, 1);
  }
  const name = line('span', '', 'item-tile-name');
  name.append(line('strong', item.name));
  if (item.mod) name.append(line('small', item.mod));
  row.append(icon, name);
  if (owned) row.append(line('small', `×${item.count}`, 'item-quantity'));
  return row;
}

function openPicker(label, inventory, select) {
  choosing = { inventory, select, page:0, modded:false };
  find('#picker-title').textContent = label;
  find('#picker-close').setAttribute('aria-label', w('close'));
  pickerPrev.setAttribute('aria-label', w('previous'));
  pickerNext.setAttribute('aria-label', w('next'));
  pickerFilters[0].textContent = w('all');
  pickerFilters[1].textContent = w('modded');
  pickerSearch.value = '';
  pickerSearch.placeholder = w('search');
  pickerSearch.setAttribute('aria-label', w('search'));
  pickerResults.replaceChildren();
  pickerPages.hidden = true;
  picker.showModal();
  pickerSearch.focus();
  loadItems();
}

async function loadItems() {
  if (!choosing || !picker.open) return;
  const request = ++pickerRequest;
  const filter = { term:pickerSearch.value, page:choosing.page, inventory:choosing.inventory, modded:choosing.modded };
  for (const button of pickerFilters) button.setAttribute('aria-pressed', String((button.dataset.modded === 'true') === filter.modded));
  const result = await parent.slateDeliveryItems(window, filter);
  if (request !== pickerRequest || !picker.open) return;
  const rows = Array.isArray(result.rows) ? result.rows : [];
  pickerResults.replaceChildren();
  if (!rows.length) pickerResults.append(line('p', w('no_items'), 'board-empty'));
  for (const item of rows) {
    const button = control('', () => {
      choosing.select(item);
      picker.close();
    }, 'picker-option');
    button.title = item.item;
    button.append(itemTile(item, choosing.inventory));
    pickerResults.append(button);
  }
  pickerResults.scrollTop = 0;
  pickerPages.hidden = !result.pages || result.pages <= 1;
  pickerPrev.disabled = choosing.page === 0;
  pickerNext.disabled = choosing.page + 1 >= result.pages;
  find('#picker-page').textContent = `${choosing.page + 1} / ${result.pages || 1}`;
}

find('#picker-close').addEventListener('click', () => picker.close());
picker.addEventListener('close', () => { choosing = null; ++pickerRequest; clearTimeout(searchTimer) });
pickerSearch.addEventListener('input', () => {
  choosing.page = 0;
  ++pickerRequest;
  clearTimeout(searchTimer);
  searchTimer = setTimeout(loadItems, 120);
});
for (const button of pickerFilters) button.addEventListener('click', () => {
  choosing.modded = button.dataset.modded === 'true';
  choosing.page = 0;
  loadItems();
});
pickerPrev.addEventListener('click', () => { --choosing.page; loadItems() });
pickerNext.addEventListener('click', () => { ++choosing.page; loadItems() });

pickerSearch.addEventListener('keydown', event => {
  if (event.key === 'Enter' && pickerResults.querySelector('.picker-option')) {
    event.preventDefault();
    pickerResults.querySelector('.picker-option').click();
  }
});

function stopField(label, initial) {
  const block = line('fieldset', '', 'board-fieldset');
  block.append(line('legend', label));
  const dimension = choiceField(`${label} · ${w('dimension')}`,
    boardData.worlds.map(world => ({ value:world, label:worldLabel(world) })), boardData.position.dimension);
  const positions = line('div', '', 'board-coordinates');
  const axes = ['x', 'y', 'z'].map(axis => {
    const input = document.createElement('input');
    input.type = 'number';
    input.required = true;
    input.placeholder = axis.toUpperCase();
    input.setAttribute('aria-label', `${label} ${input.placeholder}`);
    positions.append(input);
    return [axis, input];
  });
  const set = point => {
    dimension.set(point.dimension);
    for (const [axis, input] of axes) input.value = point[axis];
  };
  if (initial) set(initial);
  block.append(dimension.block, positions, control(w('here'), () => set(boardData.position), 'board-secondary'));
  return { block, value: () => ({ dimension:dimension.value(), ...Object.fromEntries(axes.map(([axis, input]) => [axis, input.valueAsNumber])) }) };
}

function renderForm() {
  if (!boardData) return;
  const form = document.createElement('form');
  const kind = choiceField(w('order_type'), ['delivery', 'buy', 'sell'].map(type => ({ value:type, label:w(type) })),
    'delivery', () => updateTerms());
  const terms = line('div', '', 'board-terms');
  const note = document.createElement('input');
  note.maxLength = 100;
  note.placeholder = w('note');
  note.setAttribute('aria-label', w('note'));
  let read;
  const updateTerms = () => {
    const type = kind.value();
    const goods = itemField(w(type === 'buy' ? 'wanted' : type === 'sell' ? 'selling' : 'goods'), type !== 'buy');
    const payment = itemField(w(type === 'delivery' ? 'reward' : 'payment'), type !== 'sell');
    terms.replaceChildren(goods.block, payment.block);
    let from, to;
    if (type === 'delivery') {
      from = stopField(w('from'), boardData.position);
      to = stopField(w('to'));
      terms.append(from.block, to.block);
    } else terms.append(line('p', w('standard'), 'board-muted'));
    terms.append(line('p', w(type === 'delivery' ? 'both' : 'escrow'), 'board-muted'));
    read = () => ({ id:draftId, kind:type.toUpperCase(), goods:goods.value(), payment:payment.value(),
      note:note.value.trim(), ...(from ? { from:from.value(), to:to.value() } : {}) });
  };
  form.append(kind.block, note, terms);
  form.addEventListener('submit', event => {
    event.preventDefault();
    const listing = read();
    if (!listing.goods || !listing.payment) notice(w('select_item'));
    else submitBoard('create', listing);
  });
  updateTerms();
  boardPage.append(form);
  boardFooter.append(control(w('publish'), () => form.requestSubmit(), 'board-primary'));
}

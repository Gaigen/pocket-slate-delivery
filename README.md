# Pocket Slate Delivery

A player marketplace and parcel delivery app for Pocket Slate. Post a delivery, buy or sell items, and make offers using items as payment. [Русская версия](#русская-версия)

## Install

Install the matching **Minecraft 1.21.1** Delivery build on the client and server. Both need **Java 21** and **Pocket Slate 0.1.0-chromium.35+**.

| Loader | Requirements |
| --- | --- |
| Fabric | Fabric Loader 0.16.14+, Fabric API 0.116.12+ for Minecraft 1.21.1 |
| NeoForge | NeoForge 21.1.215+ |

Install Inlay Web 0.1.0-probe.24+ and set up Chromium on clients to use the player marketplace. The native phone UI supports the server route.

## Player listings

Open **Delivery → Board → New listing**. Choose **Delivery** to set a pickup, drop-off, cargo and reward. Choose **Buying** to reserve payment for a requested item, or **Selling** to list an item from your inventory. Use the item picker to browse by name or mod. Use **Inspect** to see the listed item's properties.

The picker includes registered items from mods. Each side of a trade can specify up to one stack. Items selected from your inventory keep their properties, including enchantments and durability. Catalog requests match the standard item.

Buyers can offer a stack from their inventory on a selling listing. The server reserves it until the seller accepts or declines it, the buyer withdraws it, or the listing closes. Collect goods, payments and refunds from **Pickups**. **History → Closed listings** shows up to 32 completed and cancelled listings per participant, including the agreed price after negotiation. The world archive keeps up to 512 closed listings.

If the server also runs a compatible Pocket Slate Bank, choose **Bank coins** as the payment method or reward type. For **Selling**, set the quantity and the price per item. Matching inventory items are reserved at publication. Each buyer chooses how many to buy, and the seller is paid for that batch. Cancelling returns the unsold stock to **Pickups**. For **Delivery**, the courier receives the reserved reward after handing over the parcel.

For **Buying**, enter the total quantity and the price per item, with up to two decimal places. For example, 1,000 planks at 0.05 coins each reserve 50 coins. Each seller can supply any quantity up to the number still wanted and the stock in their inventory. The seller gets paid for those items, the buyer collects them in **Pickups**, and the listing stays open for the remainder. Cancelling refunds the unused reserve. Payment works when the other player is offline.

**Pickups** collects as much of a batch as fits in the inventory and keeps the remaining items for later. Non-stackable items such as swords go into separate slots. Stackable items use their normal stack sizes.

**History → Activity** records each new purchase, sale, completed delivery and listing cancellation, including each partial fill. Open an entry to see its quantities and payment, collect its remaining pickups or open its receipt in a compatible Bank build. Past listings remain available under **Closed listings**.

The Delivery icon counts pending offers on your listings and unread activity. Updates are saved while you are offline. Use **Mark all read** in Activity to clear its unread count. Open **Incoming offers** on the board to go straight to the listing that received an offer. With **Pocket Slate Messenger 0.1.1+** installed on the client and server, **Message author** opens a conversation from the listing.

Couriers use the app to collect and hand over parcels within four blocks of each stop. The owner can cancel before pickup. After pickup, the owner can cancel once 30 minutes have elapsed. A courier can give up a route to return it to the board. A replacement parcel keeps the original pickup time and invalidates the previous parcel.

## Server setup

Player listings work as soon as the server starts. An operator with permission level 2 or higher can add a server route with the following commands.

1. `/slatedelivery pickup` at the pickup point.
2. `/slatedelivery dropoff` at the drop-off point.
3. `/slatedelivery reward minecraft:emerald 3` to set the item and quantity. The default reward is three emeralds. The quantity is limited to one stack.

The route stores the position and dimension of each stop. Active server jobs keep the route and reward that the player accepted. Server route settings live in `<world>/data/slate_delivery.dat`. Listings, offers, history and pending pickups live in `<world>/data/slate_delivery_board.dat`. The cancellation window and marketplace limits are fixed in this release.

Open **Server route** in Delivery, accept the job, then use the app to collect and hand over the parcel within four blocks of each stop. On handover, the reward replaces the parcel in your inventory.

## Build

Run the Gradle wrapper in the Delivery source directory with JDK 21. Pass the dependency JARs for the loader you are building.

```powershell
.\gradlew.bat "-PphoneJar=C:/mods/pocket-slate-0.1.0-chromium.35+1.21.1-fabric.jar" "-PinlayJar=C:/mods/inlay-web-0.1.0-probe.24+1.21.1-fabric.jar" build
.\gradlew.bat -p ports/neoforge "-PphoneJar=C:/mods/pocket-slate-0.1.0-chromium.35+1.21.1-neoforge.jar" "-PinlayJar=C:/mods/inlay-web-0.1.0-probe.24+1.21.1-neoforge.jar" build
```

Find the Fabric JAR in `build/libs/` and the NeoForge JAR in `ports/neoforge/build/libs/`.

## Русская версия

Доска объявлений игроков и маршрут сервера в приложении «Доставка». На клиенте и сервере нужны Minecraft 1.21.1, Java 21 и Pocket Slate 0.1.0-chromium.35+. Подходят Fabric Loader 0.16.14+ с Fabric API 0.116.12+ и NeoForge 21.1.215+.

Доска объявлений использует Inlay Web 0.1.0-probe.24+ и настроенный Chromium на клиенте. Она открывается прямо в лаунчере Pocket Slate и использует тему телефона. На сервере достаточно основных зависимостей. Со стандартным рендером Pocket Slate доступен игровой экран маршрута сервера.

## Объявления игроков

- **Доставка.** Автор задаёт точки выдачи и сдачи, выбирает груз и награду из инвентаря. Курьер берёт заказ, забирает опечатанную посылку у первой точки и сдаёт у второй. Получить посылку и сдать её можно в радиусе четырёх блоков. Груз появляется в «Выдаче» автора, награда — в «Выдаче» курьера. Потерянную посылку можно переоформить у первой точки. Предыдущая посылка после этого теряет силу.
- **Куплю.** Автор указывает, какой предмет ищет и чем платит. Оплата резервируется сразу. Другой игрок может обменять требуемый предмет на оплату.
- **Продам.** Автор резервирует предмет из инвентаря и указывает, какой предмет хочет получить взамен. При подтверждении обмена обе стороны получают предметы в раздел «Выдача».

Если на сервере установлена совместимая сборка Pocket Slate Bank, в типе оплаты или награды можно выбрать **Монеты банка**. В объявлении «Продам» покупатель подтверждает сумму, а продавец получает монеты даже вне сети. В «Доставке» награда резервируется при публикации и выплачивается курьеру после сдачи посылки. Товар и груз попадают в «Выдачу» получателя. Встречные предложения используют предметы.

В «Куплю» укажи общий объём и цену за один предмет с точностью до сотых монеты. Например, на 1000 досок по 0,05 монеты банк зарезервирует 50 монет. Разные продавцы могут сдавать их частями в пределах остатка заказа и своего инвентаря. Покупатель забирает каждую партию в «Выдаче», а при отмене получает назад неизрасходованные монеты.

В «Продам» за монеты тоже можно задать объём и цену за штуку. Покупатели выкупают остаток частями. При отмене продавец забирает непроданный товар в «Выдаче». Из «Выдачи» можно забрать столько предметов, сколько помещается сейчас. Например, если у покупателя 100 мечей и 8 свободных слотов, он получит 8 мечей по одному в слот, а остальные 92 останутся в «Выдаче».

Раздел «Мои заказы» показывает опубликованные и принятые объявления. При отмене автор забирает резерв через «Выдачу». До получения посылки автор может отменить доставку сразу. После выдачи сервер даёт курьеру 30 минут на доставку, прежде чем автор сможет отозвать груз. Курьер может отказаться в любой момент, чтобы заказ снова появился в ленте. Замена потерянной посылки сохраняет время первой выдачи. Если автор отменяет доставку по истечении срока, оставшаяся посылка становится недействительной.

«История» показывает участнику до 32 последних завершённых и отменённых объявлений из архива мира. Архив хранит до 512 записей и сохраняет итоговый статус, товар, оплату и маршрут. При принятии встречного предложения в истории видна согласованная оплата. Предметы и выдача хранятся на сервере, в том числе для игроков вне сети.

Поддерживаются зарегистрированные предметы модов. На одну сторону сделки можно указать до одной стопки. Запрос товара или оплаты по ID принимает стандартный экземпляр предмета, а предметы из инвентаря сохраняют свои свойства.

Предметы выбираются из инвентаря или каталога в телефоне. Каталог показывает название, мод и доступную иконку, поддерживает поиск по названию предмета или мода и отдельный фильтр «Модовые». При выборе из инвентаря видно количество в каждой стопке.

Кнопка «Осмотреть» показывает подсказку выставленного экземпляра предмета, включая видимые в Minecraft чары, атрибуты, описание и его прочность. У объявления «Продам» покупатель может предложить одну другую стопку из своего инвентаря. Сервер резервирует её до решения продавца или отзыва. При принятии предложения предметы обеих сторон переходят в выдачу, остальные предложения возвращаются их авторам. Отклонение, отзыв, обычная покупка и отмена объявления также возвращают соответствующую оплату в выдачу.

На иконке «Доставка» видно число открытых встречных предложений по вашим объявлениям. Строка в разделе «Входящие предложения» открывает соответствующее объявление. Если на клиенте и сервере установлен Pocket Slate Messenger 0.1.1+, кнопка «Написать автору» открывает переписку из объявления.

### Маршрут сервера и данные мира

Администратор задаёт точки прямо в мире. Команды сохраняют координаты и измерение того места, где он стоит.

1. Встаньте в точке выдачи и выполните `/slatedelivery pickup`.
2. Перейдите в точку сдачи и выполните `/slatedelivery dropoff`.
3. Задайте награду, например `/slatedelivery reward minecraft:emerald 3`. По умолчанию выдаются три изумруда. Количество ограничено размером стопки предмета.

Игрок открывает «Доставку» в Pocket Slate, берёт заказ, забирает посылку и сдаёт её через приложение. Выдача и сдача доступны в пределах четырёх блоков от соответствующей точки. При сдаче награда занимает ячейку посылки. Если посылка потерялась, игрок может получить новую в точке выдачи. Старая посылка после этого теряет силу. Точки и награда фиксируются в момент принятия заказа. Прогресс хранится вместе с данными игрока.

Доска игроков доступна сразу после запуска сервера. Настройки серверного маршрута хранятся в `<мир>/data/slate_delivery.dat`, объявления, предложения, история и выдача — в `<мир>/data/slate_delivery_board.dat`. Срок защиты доставки и лимиты доски фиксированы в этой версии.

Команды сборки с JDK 21 и путь к артефакту указаны в [разделе Build](#build).

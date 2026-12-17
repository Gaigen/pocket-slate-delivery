# Pocket Slate Delivery

Run a player marketplace from the Pocket Slate phone. Post pickup and drop-off jobs, trade vanilla and modded items, and manage each purchase from listing to pickup.

[Download the build with Bank integration](https://github.com/Gaigen/pocket-slate-delivery/actions/runs/49930338119#artifacts) · [Install](#install) · [Set up Inlay Web](#set-up-inlay-web) · [Server setup](#server-setup) · [Add-on map](https://github.com/Gaigen/pocket-slate/blob/main/docs/add-ons/README.md#add-on-map)

![Delivery history in Minecraft showing separate batches with quantities and payments](docs/delivery.png)

## What you can do

| Listing | How it works |
| --- | --- |
| **Delivery** | Choose the cargo, two stops and a reward. A courier accepts the route, collects the parcel and hands it over in the world. |
| **Buying** | Specify what you want and reserve payment. With Bank coins, multiple players can sell you parts of the total quantity. |
| **Selling** | List items from your inventory. Buyers can offer a stack of their own items or buy a batch when the price is in Bank coins. |

## Install

Install the matching **Minecraft 1.21.1** Delivery build on the client and server with **Java 21** and [Pocket Slate 0.1.0-chromium.35+](https://github.com/Gaigen/pocket-slate/releases/tag/v0.1.0-chromium.35).

| Loader | Requirements |
| --- | --- |
| Fabric | Fabric Loader 0.16.14+, Fabric API 0.116.12+ for Minecraft 1.21.1 |
| NeoForge | NeoForge 21.1.215+ |

The [first public release](https://github.com/Gaigen/pocket-slate-delivery/releases/tag/v0.1.0) includes player listings, parcel routes and item trades. For coin payments, per-batch history and linked Bank receipts, download the ZIP from [GitHub Actions](https://github.com/Gaigen/pocket-slate-delivery/actions/runs/49930338119#artifacts) and extract the JAR for your loader.

### Set up Inlay Web

1. Put the matching [Inlay Web 0.1.0-probe.24+ JAR for 1.21.1](https://github.com/Gaigen/inlay-web/releases/tag/v0.1.0-probe.24) in each player's client `mods` folder. Inlay Web supplies the marketplace interface. The basic phone interface can open **Server route**.
2. On Windows x64, open the Pocket Slate phone and select **Download Chromium** if prompted. When setup finishes, reopen the phone and select **Delivery**. The client can reuse the Chromium runtime already installed for Bank or Messages. [Manual setup and other platforms](https://github.com/Gaigen/inlay-web#native-runtime-distribution)

## Player listings

Open **Delivery → Board → New listing**. Choose **Delivery** to set a pickup, drop-off, cargo and reward. Choose **Buying** to reserve payment for a requested item, or **Selling** to list an item from your inventory. Use the item picker to browse by name or mod. Use **Inspect** to see the listed item's properties.

The picker includes registered items from mods. Search by item or mod name, or use the **Modded** filter. When you create an item-for-item listing, you can specify up to one stack on each side. Items selected from your inventory keep their properties, including enchantments and durability. Catalog requests match the standard item.

Buyers can offer a stack from their inventory on a selling listing. The server reserves it until the seller accepts or declines it, the buyer withdraws it, or the listing closes. Collect goods, payments and refunds from **Pickups**. **History → Closed listings** shows up to 32 completed and cancelled listings per participant, including the agreed price after negotiation. The world archive keeps up to 512 closed listings.

With [Pocket Slate Bank](https://github.com/Gaigen/pocket-slate-bank/releases/tag/v0.1.0) installed, choose **Bank coins** as the payment method or reward type. For **Selling**, set the quantity and the price per item. Matching inventory items are reserved at publication. Each buyer chooses how many to buy, and the seller is paid for that batch. Cancelling returns the unsold stock to **Pickups**. For **Delivery**, the courier receives the reserved reward after handing over the parcel.

For **Buying**, enter the total quantity and the price per item, with up to two decimal places. For example, 1,000 planks at 0.05 coins each reserve 50 coins. Each seller can supply any quantity up to the number still wanted and the stock in their inventory. The seller gets paid for those items, the buyer collects them in **Pickups**, and the listing stays open for the remainder. Cancelling refunds the unused reserve. Payment works when the other player is offline.

**Pickups** collects as much of a batch as fits in the inventory and keeps the remaining items for later. Non-stackable items such as swords go into separate slots. Stackable items use their normal stack sizes.

**History → Activity** records each new purchase, sale, completed delivery and listing cancellation, including each partial fill. Open an entry to see its quantities and payment, collect its remaining pickups or open its receipt in a compatible Bank build. Past listings remain available under **Closed listings**.

The Delivery icon counts pending offers on your listings and unread activity. Updates are saved while you are offline. Use **Mark all read** in Activity to clear its unread count. Open **Incoming offers** on the board to go straight to the listing that received an offer. With [Pocket Slate Messenger 0.1.1+](https://github.com/Gaigen/pocket-slate-messenger/releases/tag/v0.1.1) installed on the client and server, **Message author** opens a conversation from the listing.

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

# Isolated Tech Guide

Isolated Tech is an app for Windows and Linux that keeps all your EVE Online characters in one place. It reads your data through EVE's official API, saves it on your computer and keeps it for as long as you keep the app, even after EVE stops showing it.

The app was called EVE Farm until version 1.0.51. If you have that version, see [Coming from EVE Farm](#coming-from-eve-farm).

This guide walks through every part of the app. Menu and button names are written exactly as they appear in the app, for example **File > Characters...**.

## Contents

1. [Getting started](#getting-started)
2. [Characters](#characters)
3. [Updating your data](#updating-your-data)
4. [The tabs](#the-tabs)
   - [Values](#values): [Values](#values-1), [Tracker](#tracker), [Forecast](#forecast), [Assets](#assets)
   - [Wallet](#wallet): [Journal](#journal), [Transactions](#transactions), [Market Orders](#market-orders), [Contracts](#contracts)
   - [LP Store](#lp-store)
   - [NPC Kills](#npc-kills)
   - [Abyss](#abyss)
   - [Map](#map)
   - [Industry](#industry): [Calculator](#calculator), [What to Build](#what-to-build), [Jobs](#jobs), [Blueprints](#blueprints), [Mining](#mining)
   - [Standings](#standings): [Standings](#standings-1), [Agents](#agents)
   - [Skills](#skills)
5. [Working with tables](#working-with-tables)
6. [Settings](#settings)
7. [Copy EVE Settings](#copy-eve-settings)
8. [Backups and restoring](#backups-and-restoring)
9. [App updates](#app-updates)
10. [Tray icon and notifications](#tray-icon-and-notifications)
11. [Your data and privacy](#your-data-and-privacy)
12. [Trademarks](#trademarks)

## Getting started

1. Download Isolated Tech from the [latest release](https://github.com/alexandruconea/isolated-tech/releases/latest):
   - **Windows:** `IsolatedTech-<version>-win64.zip`. Unzip it anywhere, for example `C:\Games\IsolatedTech`, and run `IsolatedTech.exe`.
   - **Linux:** `IsolatedTech-<version>-linux-x64.tar.gz`. Extract it anywhere and run `IsolatedTech/bin/IsolatedTech`; `IsolatedTech/add-to-menu.sh` adds it to your applications menu. Your EVE logins are protected with a key kept in your desktop keyring, so Isolated Tech needs `libsecret` and a keyring such as GNOME Keyring or KWallet (on Ubuntu, Debian or Mint: `sudo apt install libsecret-1-0 gnome-keyring`).

   Java is included, so there is nothing else to install.
2. The first time, the **Characters** window opens by itself. Click **Add Character...** and log in with your EVE account in the browser.
3. Open **Update > Update...** and click **Update** to load everything for the first time.

Only one copy of Isolated Tech runs at a time. Starting it again brings the open window to the front.

### Coming from EVE Farm

EVE Farm (version 1.0.51 and older) can't install Isolated Tech by itself, so download it once:

1. In EVE Farm, make a backup with **Options > Backup Data...**, then close it. If it is in the tray, right-click its icon and choose **Exit**.
2. Download Isolated Tech and unpack it, as described above.
3. Run it. Your characters, logins and history are already there, because both use the same data. EVE Farm can't open that data anymore afterwards.
4. Shortcuts to `EVEFarm.exe` still start the old app, so make new ones. On Linux, run `IsolatedTech/add-to-menu.sh` to replace the entry in your applications menu.
5. You can now delete the old `EVEFarm` folder. **Don't delete the `.evefarm` folder in your user folder: that is your data**, and it keeps its old name.

## Characters

Open **File > Characters...** to manage your characters.

- **Add Character...** opens EVE's login page in your browser. Log in, pick the character and approve the permissions. Isolated Tech never sees your password. You can add as many characters as you like, from any number of accounts. **Cancel Login** stops a login you don't want to finish.
- **Also read the corporation**, next to **Add Character...**, also asks EVE for your corporation's data when you log in. Most of it EVE only gives to a character with a corporation role: **Director** (the CEO counts as one) for the assets, the blueprints and the names of the hangars and wallets, **Accountant** or **Junior Accountant** for the wallets with their journal and transactions, **Accountant** or **Trader** for the market orders and **Factory Manager** for the industry jobs. The corporation's contracts need no role. A Director can read all of it. For a character you already have, tick it and add the character again. The box is ticked at first and stays as you leave it, so adding a character again keeps its corporation. The **Corporation** column shows each character's corporation and the roles Isolated Tech can use; **Not asked** means the character was added without it.
- **Set as Main** marks your main character. It is listed first and is selected first in the Values and LP Store tabs, and it has a star next to its name.
- **Industry** and **Selling**, under the list, choose which character does what. The **Industry** character builds and invents: the Industry calculator starts with its skills. The **Selling** character sells what you make: its sales tax and broker fee count in Industry (the Result and the Markets tab), in LP Store and in LP Sales. **Main character** leaves the job to your main character. The **Used For** column shows who does what.
- **Remove** removes a character. Its login and its current assets, orders, contracts and jobs are removed. Its history (journal, transactions, Tracker, NPC kills and officers) is kept.
- **Copy EVE Settings...** copies window positions and other in-game settings between characters. See [Copy EVE Settings](#copy-eve-settings).

Each character shows their EVE portrait in this list and in the **Character**, **Owner** and **Wallet** columns of the tables. Isolated Tech downloads the portraits when it starts and when you add a character, and keeps them on your computer.

If a character changes owner (it was sold or transferred to another account), Isolated Tech refuses to log it in again under the new owner. Remove it and add it again to keep tracking it. Its history so far is kept.

If EVE no longer accepts a character's login, for example after you revoked Isolated Tech's access to the account, its updates fail with a message that asks you to add it again, and Isolated Tech stops sending that login to EVE until you do. Click **Add Character...** and log in with that character. Its history is kept.

When a new version of Isolated Tech needs a new permission from EVE, the release notes say so, and characters added before that version must be added again.

## Updating your data

The round button at the right end of the top bar updates everything that can be updated, for all your characters. Hover it to see what it will update and how long the rest has to wait. It is gray when everything was updated recently, and it spins while an update runs.

To choose what to update, open **Update > Update...**:

- Tick what you want to update and click **Update**. The window closes and the update runs in the background while the round button spins. Click **Now** next to a single line to update only that line.
- **All** ticks or clears every line.
- **All Characters** updates every character. **First Character** updates only the first one.

| Line | What it fetches | Can run again after |
| --- | --- | --- |
| Market Prices | Item prices from your price provider | 1 hour |
| Assets | Every item your characters own, where it is and what it's worth | 1 hour |
| Market Orders | Your open orders, plus the orders that closed since the last update | 20 minutes |
| Journal | Your wallet journal | 1 hour |
| Transactions | Your market buys and sells | 1 hour |
| Contracts | Your contracts | 1 hour |
| Industry Jobs | Your industry jobs | 1 hour |
| Blueprints | Your blueprints, with their ME, TE and runs | 1 hour |
| Corporation | The wallets, journal, transactions, assets, market orders, contracts, industry jobs and blueprints of your corporations, for the characters added with **Also read the corporation**, and the day's Tracker snapshot of each corporation | 1 hour |
| Tracker Snapshot | Wallet, net worth and skill points, saved as one point in the Tracker chart | 1 hour |
| Loyalty Points | Your LP with every corporation | 1 hour |
| NPC Kills | Reads your Gamelogs for new NPC kills | 1 hour |
| Mining Ledger | What your characters mined | 10 minutes |
| Standings | Your standing with factions, NPC corporations and agents | 1 hour |
| Skills | Your skills, attributes and implants, for the skill planner | 5 minutes |

While a line is waiting, its **Now** button shows the time left. The waits follow EVE's own cache times, so updating sooner wouldn't bring new data.

Some things happen by themselves:

- when Isolated Tech starts, it updates the assets and skills and takes a Tracker snapshot of every character. If EVE's servers can't be reached for some of them, for example while your internet connection comes back after sleep, it tries those again every 5 minutes for an hour;
- the LP of every character is read once an hour, as soon as EVE renews it, for **LP per Day** in the LP Store tab;
- market prices refresh once a day;
- the Gamelogs are scanned for new kills every 10 minutes;
- logins are kept alive in the background, so you don't have to log in again.

During EVE's daily downtime the servers don't answer. The update says so; try again after the downtime.

## The tabs

The tabs sit in the top bar, between **File** and the **Update**, **Options** and **Help** menus: **Values**, **Wallet**, **LP Store**, **NPC Kills**, **Abyss**, **Map**, **Industry**, **Standings** and **Skills**. When the window is too narrow for their names, they show only their icons; hover one to see its name. A tab with an arrow next to its name holds several pages: click it to open the page you used last there and a list of its pages, with the one you are on in bold, then pick another page from the list or click anywhere else to stay.

You can hide tabs you don't use and change their order in **Options > Show Tabs...**: tick a tab to show it, also the pages of **Values**, **Wallet**, **Industry** and **Standings** (ticking or clearing one of these shows or hides all its pages), and use **Move Up** and **Move Down** to reorder. To hide a tab quickly, right-click it and choose **Close Tab**; it comes back when you tick it again in **Show Tabs...**.

To keep the screens tidy, the explanations sit behind the mouse: hover a tab, a field, a button or a line of the Industry Result to read what it does.

Long lists, such as characters, corporations, factions, systems and columns, can be filtered: open the list or just start typing, and it keeps only the lines with every word you typed, in any order. Use the arrow keys and Enter, or click, to pick a line. Backspace removes the last letter, and Esc closes the list without changing anything.

Fields that expect a set format, such as a date or an ISK amount, show an example in gray while they are empty. A value Isolated Tech can't read gets a red border as you type, and if you save it anyway, a short note under the field says what to write. The decimals of a number can follow a point or a comma: `1.5` and `1,5` are the same.

In the windows the app opens, such as **Settings**, Enter presses the main button and Esc closes the window, like **Cancel** or **Close**.

Isolated Tech completes the names it knows while you type. Type `Capital A` in a search, and the rest of a name that starts like that, such as `Capital Armor Plates`, appears in gray after what you typed. **Tab**, the right arrow, **End** or Enter write it, and Esc hides it. If you ignore it and go on typing, nothing changes: the gray part doesn't count until you take it. This works in the searches and the filters of every table, for items, ships, blueprints, skills and belts, and for the systems in the **Map** and the **Calculator**. When you leave **From:**, **To:** or **System:** with a name typed halfway, the whole name is written for you. Amounts, dates, notes and names you make up yourself aren't completed.

### Values

What your characters are worth: **Values** for today, **Tracker** for how it changed, **Forecast** for where it is heading and **Assets** for everything they own.

#### Values

A quick look at what your characters are worth. The first card is the **Grand Total** of all characters; the second is the character chosen in **Character:**.

At the top of each card is the total, and under it every part of it, with a bar and a percentage for its share of the total:

- **Wallet Balance**: ISK in the wallet;
- **Assets**: the value of everything the character owns;
- **Implants**, **Escrows**, **Manufacturing**, **Contract Collateral**, **Contracts**, **Skill Points** and **LP Value**: the same as in the **Tracker**, below. Each shows only when one of the cards has some;
- **Sell Orders**: the value of the items on your open sell orders. Orders you placed for your corporation belong to the corporation and don't count here.

The values come from the latest Tracker snapshot of each character. Hover a line to read what it counts. The cards list the same lines in the same order, so you can compare them side by side.

Below are:

- **Earned Today**: the ISK from missions and the LP earned today, counted as in **LP Store > Report**, and next to it both together, with the LP at your **Set ISK/LP Target...**. It isn't one of the parts of the total;
- **Best Asset**, **Best Ship** and **Best Module**: the most valuable item of each kind, with its value.

If you added a character with **Also read the corporation**, a third card shows a corporation: the ISK in all its wallets, its assets, its open sell orders and its most valuable items. **Corporation:** at the top picks which one, when you have more than one. The corporation's ISK and items belong to the corporation, so the **Grand Total** leaves them out at first; tick **Add the corporations to the Grand Total**, next to it, to count them all.

#### Tracker

A chart of your net worth over time. Each point is a snapshot, taken when Isolated Tech starts and when you run **Tracker Snapshot** in the Update window.

- **Quick Date** picks a range: 1 Day, 1 Week, 2 Weeks, 1 Month, 3 Months, 6 Months, 1 Year or 2 Years. For any other range, set **From** and **To** and click **Show**.
- **All Profiles** shows all characters together. Clear it and pick characters in the **Characters** list to see only some of them.
- **Series** lists the lines in the chart. Clear a series to hide it and tick it to show it again, or click its name under the chart. **Total** adds up only the series that are shown:
  - Total, Wallet Balance, Assets, Sell Orders;
  - Implants (the implants in every clone: the one you are in and all your jump clones, so jumping between clones doesn't move the total);
  - Escrows (ISK held for your buy orders) and Escrows To Cover (ISK still needed for them);
  - Manufacturing (the value of what your running manufacturing and reaction jobs will produce, counting every unit a run makes once **Industry > Calculator** has downloaded EVE's blueprint data);
  - Contracts (the price and reward of the contracts you issued that are still open, not those issued for your corporation or offered to you by others) and Contract Collateral (the collateral of your open courier contracts and of the courier contracts you are carrying);
  - Skill Points and LP Value.
- Hover the chart to see the values at a date. Scroll to zoom, drag to move, and double-click to show everything again.
- **Skill Point Filters...** chooses, per character, whether its skill points count in the total. The value counted is what you would get by extracting the skill points above 5,000,000: the number of 500,000 SP extractions times the price of a Large Skill Injector minus the price of a Skill Extractor. **Extra SP kept** raises that floor if you never want to extract below a certain amount.
- **LP Value** is the LP you hold with your favorite corporation in the LP Store tab, times your **Set ISK/LP Target...**, the same as **Estimated Value** in the LP Store. It goes up when you earn LP and down when you spend it, not with the market. A snapshot keeps the target it was taken with.
- **Manage Snapshots...** lists every snapshot. Select some and click **Delete Selected** to remove wrong points. You can also right-click a point in the chart and choose **Delete Snapshot**.
- **Corporations**, under **Characters**, adds your corporations to the chart. It shows once a corporation has a snapshot, when a character was added with **Also read the corporation**. A corporation has one snapshot a day: each **Update > Corporation**, and each time Isolated Tech reads the corporations by itself, replaces that day's snapshot with a newer one. Until the next snapshot, the chart keeps the corporation's last value. A corporation snapshot has the ISK in all its wallets, its assets, its open sell orders, the escrow of its buy orders, what its running jobs will make, its open contracts and the collateral of its couriers. It has no implants, skill points or LP. A corporation Isolated Tech hasn't read for a day gets no new snapshots. Clear the corporations you don't want in the list to see only your characters.

#### Forecast

Where your ISK is heading. The chart shows the days so far, the expected value ahead as a dashed line and a band around it of what is likely. Above it, Isolated Tech says where you end up and how sure that is.

- **View:** a view keeps all the choices below together, so you can switch between, for example, *Main to the end of the year* and *All alts, 90 days, goal 500b*. Every change is kept in the view you are on. **New...** starts a new view from the one you are on; **Rename...** and **Delete** change it.
- **Characters:** your favorite character (**Set as Main**), all characters, a group or one character. **Groups...** makes groups of characters, such as your mission alts or your miners.
- A corporation that has Tracker snapshots can be chosen there too: on its own, in a group, or with **All characters and corporations**. **All characters** leaves the corporations out. What it owns comes from its daily snapshot. What it earned comes from its own wallets: **Missions** and **Bounties** are the corporation tax on them, **Market** is its trades less their fees, and **Industry** its finished jobs. It earns no mining, LP or Abyss. When a character takes ISK out of the corporation wallet, the ISK isn't counted as lost by the corporation or as earned by the character.
- **Adds up:** what the forecast adds up. **Edit...** makes combinations of what you own, from the Tracker snapshots (Wallet Balance, Assets, Sell Orders, LP Value and the others), and of what you earned, day by day:
  - **Missions**: rewards, time bonuses and the bounties of mission NPCs; **Bounties**: bounties far from any mission turn-in, such as ratting. Both are counted as in **LP Store > Report**.
  - **Market**: what you sold on the market less what you bought, the broker fees and the sales tax. Items from the LP store that you recorded in **LP Store > Purchases** count under **LP Sales** instead.
  - **Industry**: what your finished manufacturing and reaction jobs made, at today's prices.
  - **Mining**: the value of what was mined, as in **Industry > Mining**; **LP Earned**: the LP earned, at your **Set ISK/LP Target...**; **Abyss**: the profit of your Abyss runs.
  - **LP Sales**: what items from the LP store sold for, less the ISK you paid in the store and their LP at your **Set ISK/LP Target...**. It is only what they made beyond **LP Earned**, so the same ISK isn't counted twice, and it is below zero when you sold under your target. It uses the purchases in **LP Store > Purchases**; items from the LP store you didn't record there count under Market.

  What you earned is added up from where the chart starts. ISK you earned also ends up in Wallet Balance or Assets, so ticking both counts it twice. **Net Worth**, **Wallet + LP**, **Wallet + LP + Mining** and **Everything Earned** are there to start with.
- **Until:** 30, 90 or 180 days ahead, the end of the year, or a **Date** you type as year-month-day, up to two years ahead.
- **Trend from:** the last 14, 30, 60 or 90 days. Fewer days follow a new pace sooner; more days are steadier.
- **Goal:** an amount to reach, such as `100b`, `2.5t` or `750,000,000`. The chart shows it as a line, and the text says around when you get there, between which days it is likely, and how much a day it takes to get there by the end of the forecast.

**Where it comes from**, under the chart, shows what each source brought in a day for the chosen characters over the same days, and in all. A ✓ marks the sources the forecast adds up.

How it is worked out:

- The pace is what a usual day of the chosen days brought in. A day far out of the ordinary, such as one big sale or purchase, counts only as much as a busy day, so it doesn't bend the forecast.
- The band comes from replaying the real days in a thousand different orders: 8 in 10 times the result falls inside it. The further ahead, the wider it gets.
- When the combination has Wallet Balance, ISK moved from or to a corporation wallet and donations between characters don't count as produced, so moving ISK around doesn't change the forecast.
- What a character or corporation already had when you added it doesn't count as produced either; only what it makes from then on does.
- The forecast needs at least 3 days of data. Hover the chart to see the value of a day.

#### Assets

Everything your characters own, station by station, with the most valuable one first. Each station, structure or system shows its picture and its name, how many items you have there, and their volume and value added up.

- Click a station to see the items in it: owner, group, category, quantity, the ship a module is fitted to, volume, unit price, total value and ISK per m3. Click it again, or press Space, to close it. **Expand all** and **Collapse all** open and close all of them.
- When you search or filter, only the stations with matching items stay, already open. The line at the bottom says how much ISK was found and in how many places.
- Click **Total Value** or **Total Volume** in the header to put the stations in that order too. Any other column only sorts the items inside each station.
- Right-click a station and choose **Copy Location** to copy its name. The **Location** column, hidden at first, writes it on every line.
- EVE only tells the name of a player structure to characters that can dock there, and never names a customs office. Isolated Tech asks with each of your characters. When none of them may know the name, the place is called after its system, such as **Perimeter - Private Structure**, or **J123456 - Private Structure** in a wormhole. The system comes from your corporations' assets, from Adam4EVE's public list of structures or, for planetary goods, from the taxes you pay for your planets. When nothing tells the system, you see **Private Structure** and its number.
- **Show:** chooses what you see. **Current assets** is the list from the last update. Isolated Tech also saves your whole asset list as it was at the end of each month, so you can pick a past month to see what you owned then.
- The total value of everything in the list is at the bottom.
- Blueprint copies have **(Blueprint Copy)** after their name and count as 0 ISK, as copies can't be sold on the market.
- Your corporations' items are listed too, when a character was added with **Also read the corporation**: **Owner** shows the corporation's logo and name, and **Flag** the hangar with its name, such as **Hangar 3: Ore**.

### Wallet

Where your ISK came from and went: **Journal**, **Transactions**, **Market Orders** and **Contracts**.

#### Journal

Your wallet journal: date, type, amount, balance, description and the two parties of every entry. EVE only shows the last 30 days; Isolated Tech keeps every entry it has seen. The two parties show a portrait for characters and agents and a logo for corporations, alliances and factions; the pictures load as the rows come into view. Your corporations' wallets are listed too: **Wallet** shows the corporation and which of its wallets, such as **Master Wallet**.

#### Transactions

Your market purchases and sales: date, item, group, quantity, price, total, buy or sell, client and location. Isolated Tech keeps every transaction it has seen. The trades of your corporations' wallets are listed too, with the corporation and the wallet in **Wallet**.

#### Market Orders

Your buy and sell orders with price, quantity, location, issue and expiry date, status and range.

- **Show closed orders** adds the orders that were filled, cancelled or expired. EVE only shows those for 90 days; Isolated Tech keeps them.
- **Outbid** says whether someone else has a better price than you at the same station: a cheaper sell order or a higher buy order. Orders of your own characters don't count. Isolated Tech checks every 15 minutes while it runs, so the column fills in about a minute after it starts. **Competitor Price** (hidden at first) shows that best price.
- **Broker's Fee** and **Broker's Fee %** show what you paid to place the order: the broker's fee in your wallet journal from the second the order was issued. They stay empty when the journal has no fee from that second, for example for orders placed before Isolated Tech saved your journal.
- Hidden columns (right-click a column header and choose **Choose Columns...** to show them): **Market Sell Min**, **Market Buy Max**, **Market Price**, **Market Margin %** and **Market Profit +**, which compare your price with the market.
- Your corporations' orders are listed too, when a character with **Accountant** or **Trader** was added with **Also read the corporation**: **Owner** shows the corporation's logo, its name and the wallet that pays for the order. An order you placed for the corporation is listed once, as the corporation's. **Outbid** and **Broker's Fee** stay empty for them.

#### Contracts

Your contracts: type, status, title, issuer, assignee, acceptor, price, reward, collateral, volume, start and end location and dates. Finished contracts are kept.

Your corporations' contracts are listed too, when a character was added with **Also read the corporation**, with the corporation in **Owner**. EVE shows the corporation's contracts of the last 30 days and those still in progress. A contract you made for the corporation is listed once, as the corporation's.

Click the **Info** icon at the start of a row to see what's in the contract. The window lists the items included and, for item exchanges, the items asked for in return, each with its price and an **Estimated value** of the whole contract. Contracts that expired long ago may no longer show their items in EVE.

### LP Store

What your loyalty points are worth in each corporation's LP store, what you bought there, how much LP you earn each day and what your missions bring in. It has four pages: **Offers**, **Purchases**, **LP per Day** and **Report**.

In **Offers**:

1. Pick a **Character:** and a **Corporation:**. **Your LP** at the bottom shows the character's LP with that corporation.
2. Click **Show Offers** to load and price the store.

For each offer you see the item, quantity, LP cost, ISK cost, the other items it requires and what they cost, and the market prices. When the offer is a blueprint, Isolated Tech prices the item it builds and adds the build materials and their cost.

- **ISK/LP (Sell)** and **ISK/LP (Buy)**: the ISK you make per LP, selling at the lowest sell price or to the highest buy order, after the ISK cost and the other costs.
- **Profit (Sell)** and **Profit (Buy)**: the ISK you make on the whole offer.
- **Net ISK/LP** and **Net Profit**: the same after the fees your selling character pays when selling in Jita 4-4 (choose it in **Characters**; until you do, it is your main character). Selling with a sell order pays the sales tax and the broker fee; selling to buy orders pays only the sales tax. The sales tax is 7.5% less 11% for each level of Accounting. The broker fee is 3% less 0.3% for each level of Broker Relations, less 0.03% for each point of standing with the Caldari State and 0.02% for each point with the Caldari Navy, and at least 100 ISK. The line under the table shows the character and the fees used. Skills Isolated Tech has not read yet count as level IV.
- With **CCP** as your **Price provider** (see [Settings](#settings)), every price here is CCP's average over all of EVE, the same for selling and buying, and it can be far from the prices in Jita 4-4. A red line under the table says so. For Jita 4-4 prices choose **Fuzzwork** in **Options > Settings...**, then click **Show Offers** again.
- **Sold per Day**: how many units people buy from sell orders per day in The Forge, the region of Jita, over the last 30 days. EVE's market history doesn't say which side each sale was on, so Isolated Tech estimates it from each day's average, lowest and highest price; sales into buy orders are left out. It is refreshed once a day. For a blueprint, it is the item the blueprint builds. Check it before you buy an offer, so you don't end up with items nobody buys.
- **Days to Sell**: the units of the offer divided by **Sold per Day**, that is how many days of sales the whole offer equals. **No sales** means nobody bought from sell orders in the last 30 days. You share the market with other sellers, so expect it to take longer.
- **For Sale** (hidden at first): how many units are for sale in Jita 4-4 right now, with Fuzzwork prices.
- **Set ISK/LP Target...** sets the ISK per LP you aim for. ISK/LP cells at or above it turn green, those below it turn red. **Estimated Value** at the bottom is your LP times that target, and the Tracker's **LP Value** uses it too.
- **Favorite** remembers the corporation. It opens first next time, and the Tracker uses it for **LP Value**.
- Right-click an **Other Requirements** or **Build Materials** cell and choose **Copy** to copy the items of the selected offers as a list you can paste into EVE's multibuy window.
- Right-click an offer and choose **Buy Several Times...** to see what it costs and makes when you buy it more than once. The table counts every item at the lowest sell price, or at CCP's average price with **CCP** as your **Price provider**, but the cheapest sell order may not have enough, and the next ones cost more. This window reads the orders in Jita 4-4 for that offer only, and buys each item from the cheapest sell order up, for all the offers together. Set **Times**:
  - **What you buy in Jita 4-4** lists the other requirements and build materials: how many you need, how many are for sale, the **Average Price** you really pay, and how much more than at the lowest price that is (**Above Lowest**).
  - **What you get** shows the **Profit** and **ISK/LP** of all the offers, before and after the fees of the **Net** columns, when you list everything at the lowest sell price (**Sell order**) or sell it right away to the buy orders (**Buy orders**). The buy orders are taken best price first, every order whose range reaches Jita 4-4: those in Jita 4-4, those elsewhere in Jita or within their range of jumps from Jita, and those with region range in The Forge. A buy order with a minimum volume takes only that many or more at once.
  - A red line tells you when Jita 4-4 hasn't enough of an item or the buy orders don't take everything. Profit is then left empty.
  - **Your LP is enough for** says how many times the character's LP buys the offer. **Refresh** reads the orders again.
- **LP History...** shows every change in your LP that Isolated Tech has seen, per character and corporation.
- **Record Purchase...** saves what you bought from the selected offer, so **Purchases** can tell you when selling it pays.

**Purchases** is what you bought in LP stores and what it is worth now, so you know when you can sell without losing ISK. Buy the same item at different ISK/LP over time and each purchase is kept apart.

To record a purchase:

- In **Offers**, select the offer and click **Record Purchase...**. Set **Times bought**, check **Bought on** and click **Save**. The LP and ISK come from the offer. **Other cost per offer** is what the required items and build materials cost now; change it if you paid a different amount.
- Or click **Review Payments...** here. It lists the payments to LP stores in your wallet journal that are not recorded yet, with the offers of that store whose ISK cost fits the amount paid. The offer that best fits what you listed, sold and have of each item in the 30 days after the payment comes first, and **Find** narrows the list by name. Pick the offer, click **Record...** and save. **Ignore** hides a payment for good. Offers with no ISK cost leave no payment in the journal, so record those from **Offers**. When payments are waiting, the button shows how many.
- A purchase you recorded from **Offers** is matched to its payment by itself: same character, same store and the same ISK, paid within a week of the **Bought on** date. It isn't listed again, and its **Bought on** becomes the exact time of the payment.
- **Target ISK/LP** starts as the **ISK/LP (Sell)** the LP Store showed when you recorded the purchase. When the offer showed no ISK/LP above 0, it starts as your **Set ISK/LP Target...** value instead. Set it to what you want to make, or to 0 for no target.

The top table has one row per item, with its icon. The bottom table shows each purchase of the item you select, or every purchase when none is selected.

- **Left**: the units you still have: what you bought, less what you sold and used.
- **Avg Cost**: what one unit cost you in ISK: the ISK paid and the other items. The LP is not counted.
- **Break-even**: the lowest sell price that gets that ISK back after the sales tax and broker fee. Below it you lose ISK.
- **Target Price**: the sell price at which the purchase makes its **Target ISK/LP**, counted the way **Offers** counts ISK/LP.
- **Sell Now**: the lowest sell price right now. It is green at or above the Target Price, yellow between the Break-even and the Target Price, and red below the Break-even.
- **If Sold Now**: what you would make on what is left, selling at Sell Now after the tax and fee, against what it cost you in ISK. The tax and fee are those of your selling character in Jita 4-4 when you chose one in **Characters**, and otherwise those of the character that bought the item. **Realized** is the same for what you already sold.
- **Sold per Day** and **Days to Sell** work as in **Offers**, for the units you have left.
- **ISK/LP Now** (bottom table): the ISK/LP the purchase makes at today's lowest sell price.
- The bottom table also has **Corporation**, **Offers**, **Used**, **LP Spent**, **ISK Spent** and **Other Cost**, hidden at first. Right-click a header and choose **Choose Columns...** to show them.

Your market sales come from **Update**: each sale of the item by any of your characters counts against the oldest purchase made before it. Sales of the same item that did not come from an LP store count too. Used some units yourself? Select the purchase, click **Edit...** and set **Units used**. **Show sold** also lists what you have sold or used up. The sales tax and the broker fee are those of the character who made the purchase, worked out as for the **Net** columns of **Offers**: from its Accounting and Broker Relations skills and its standings with the Caldari State and the Caldari Navy (skills Isolated Tech has not read yet count as level IV).

**LP per Day** is a calendar of the last year, one square per day, like the contributions chart on GitHub. The darker the square, the more LP your characters earned that day.

- Pick a **Character:** and a **Corporation:** to see only theirs.
- Hover a day to see its LP, where it came from and what it is worth at your ISK/LP target. Click it to list it under the calendar.
- The line under the calendar adds up the last 7 and 30 days and shows your best day.
- EVE only shows how much LP you have, not when you earned it, and it renews that number once an hour. Isolated Tech reads it as soon as EVE has new data, counts what went up since the read before, and puts it at the time EVE's data is from. Reading more often wouldn't bring anything new, so **Update** doesn't read it again before EVE renews it either. The line under the summary says how fresh your LP is and when the next read is; hover **Your LP** in **Offers** to see the same.
- LP you earned while Isolated Tech was closed shows on the day it reads it next, with a mark in the corner of the square, and the hover tip says since when. LP you spend between two reads isn't seen.
- Squares with only an outline are days before Isolated Tech started saving your LP.

**Report** adds up the LP you earned and the ISK your missions brought in over a day, a week, a month, 3 or 6 months, a year or all the time Isolated Tech has data for.

- Pick **Day**, **Week**, **Month**, **3 Months**, **6 Months** or **Year**, then use the arrows on each side of the dates to go to the one before or after. **Today** goes back to the one you are in. Weeks start on the first day of the week of your computer's settings, as in **LP per Day**. **3 Months** are the quarters of the year (January to March, April to June, and so on), **6 Months** its halves (January to June and July to December).
- **All Time** adds up everything, from the first day Isolated Tech has ISK or LP for to today.
- Pick a **Character:** to see only theirs.
- The first card shows the total: **ISK and LP together**, or **ISK from missions** when you have no ISK/LP target. Under it are the missions you completed and what one brought in on average. A mission that pays only a time bonus counts too. The two cards below split the total into ISK and LP.
- **ISK from missions** is the mission rewards, the time bonuses and the bounties of the NPCs you killed in missions, after corporation tax:
  - **Bounties for mission NPCs**: NPCs that only spawn in missions, such as burners.
  - **Other bounties near a turn-in**: other NPCs, such as those of level 5 missions, when EVE paid their bounty up to 30 minutes after or an hour before a mission turn-in of the same character. EVE pays bounties every 20 minutes, so the last kills of a mission are often paid just after you turn it in.
  - **Not counted: other bounties** are bounties far from any turn-in, such as ratting. They are shown, but not added to the mission ISK.
- **LP earned** is the LP your characters earned with each corporation, counted as in **LP per Day**. **Worth at** values it at your **Set ISK/LP Target...**, and **ISK and LP together** adds it to the mission ISK.
- **By day** lists each day of the report, and **By agent** below it each agent you ran missions for. For **3 Months** the days are added up **By week**, and for **6 Months**, **Year** and **All Time** **By month**; **Save Report...** still lists every day. Drag the bar between them to make one taller; Isolated Tech remembers where you leave it. A bounty counts for the agent of the turn-in closest to it; mission NPC bounties far from any turn-in are listed as **No turn-in nearby**.
- **By agent** shows each agent's portrait, and the corporation and faction they work for with their logos. Click an agent, a corporation or a faction to see it in **Standings**: the faction or corporation is picked on the left, and an agent on the right, under their corporation. With **All characters**, it shows the character with the best standing. The corporation and faction come from the agent list of **Standings > Agents**, which Isolated Tech downloads by itself the first time it needs it.
- **Save Report...** saves the report as a text file.
- The ISK comes from your wallet journal, so run **Update** with **Journal** ticked first. EVE shows only the last 30 days of the journal, and Isolated Tech keeps it from then on. LP is counted only since Isolated Tech started saving it. A note under the cards, and in **Save Report...**, says when that was.

### NPC Kills

Everything Isolated Tech learns from your Gamelogs: the combat logs EVE writes on your computer. It finds them by itself; if not, set the folder in **Options > Settings...**. New kills show up within 10 minutes.

It has three pages.

**All Kills** counts your kills by date, faction, ship type and system.

- Choose the dates (**Quick Date**, or **From** and **To** and then **Show**), the characters (**All Profiles** or the **Characters** list), **Faction**, **System** and **Ship Types**.
- **Export PDF...** saves a kills report with the totals, active days, and the kills per ship type, system and date.

**Officers** lists every officer NPC your characters met in asteroid belts.

- Each row shows when and where it was seen, which characters fought it, whether it was killed, the escort kills and the officer bounty.
- **Journal** shows whether the bounty was confirmed by your wallet journal. Run **Update > Journal** within 30 days of the kill, or EVE's journal will no longer show it.
- Select an officer to see its whole spawn, the belt it was in, and your notes.
- **Drops** records what it dropped. Click **Add...**, search for the item, set the quantity and check the price; Isolated Tech suggests the market price, and you can type the price you actually sold it for.
- **Scan Gamelogs** checks the logs right away instead of waiting. The first scan also downloads EVE's NPC list, which needs the internet.

**Spawns** groups the NPCs you fought into spawns: when and where, how long the fight took, how many NPCs were killed, the bounty and which characters fought them. Select a spawn to see each NPC with the damage dealt and taken. **Save as .txt...** saves the spawns shown in the list to a text file, each with its NPCs; use the filter to choose which spawns go in.

Every 1,000 NPCs your characters kill in asteroid belts, Isolated Tech shows a notification.

### Abyss

Tracks your Abyssal Deadspace runs with a timer that starts and stops by itself, counts the loot and works out your profit per hour.

**Tracking runs**

1. Pick the **Character:** that runs the filament.
2. Set the **Filament:** (tier and weather) and the **Fleet:** (1 Cruiser, 2 Destroyers or 3 Frigates). These are remembered.
3. Click **Start Tracking**, then take the filament in EVE.

Isolated Tech checks where the character is every 10 seconds. When it enters the Abyss the timer starts; when it leaves, the run is saved with its time and ship. If the character comes back in a capsule, the run is saved as lost. The fleet is set from the ship you fly when Isolated Tech recognizes its class. Click **Stop Tracking** when you are done.

**Counting the loot**

Isolated Tech counts loot from what you copy in EVE. In EVE, open your cargo hold, press Ctrl+A, then Ctrl+C.

- Before the run, copy your cargo. Isolated Tech takes it as the **cargo before** the next run. **Paste Cargo Before** uses what is on the clipboard if you copied it earlier.
- After the run, copy your cargo again. Isolated Tech takes it as the **cargo after**, and the difference is the loot. It is priced and saved with the run.
- **Open the run window after each run** opens the run so you can check the loot.
- In the run window, right-click an item that isn't loot (your own ammo, for example) and choose **Always Ignore**. **Ignored Items...** lists those items, and **Stop Ignoring** brings one back.

While tracking, Isolated Tech reads the clipboard every second, but only a list of EVE items is used. Anything else is ignored and never saved.

**Runs and statistics**

- The runs table shows each run: start, time, tier, weather, fleet, ship, result, loot, filament cost, profit, ISK per hour and notes.
- **Add Run...** adds a run by hand. **Edit...**, or a double-click on a run, opens it to change it, for example to paste the cargo, fix the time or add notes. **Delete** removes it.
- The filament cost counts one filament per ship in the fleet, at the market price.
- **Statistics** sums up your runs: runs, ships lost, loot, filaments, profit, average profit, average time and ISK per hour. **Group by:** groups them by Tier, Filament or Fleet.

**Voice**

It reads your characters' Gamelogs and speaks with Windows' own voice. On Linux it uses speech-dispatcher (`spd-say`) or espeak-ng; if neither is installed, the Abyss tab says so. It only plays a sound; it never sends anything or acts in the game.

- **Say who gets aggro** says a character's name as soon as NPCs start shooting at it.
- **Volume** sets how loud it is.

### Map

All of New Eden on one map: who holds each system, where ships are being lost, where your assets and your characters are, and the way from one system to another. The first time you open the tab, Isolated Tech downloads the systems, the stargates and the NPC stations with their services (about 5 MB, refreshed once a month). After that the map opens at once, even without internet.

**Finding your way**

- Drag the map to move it, and turn the mouse wheel to zoom in where the pointer is; a double-click on an empty place zooms in there too. The buttons in the corner zoom in, zoom out and show the whole map. After a click on the map, the arrow keys, **+**, **-** and **Home** do the same.
- Type a system, a constellation or a region in the search field and press Enter, or pick it from the list. The map flies there.
- The two arrows before the search field take you back to where you were on the map, and forward again, with the system, the region, the route or the jumps you had open there. **Alt+Left** and **Alt+Right**, or the side buttons of the mouse, do the same. If you closed a system by mistake, going back opens it again.
- Point at a system to see what Isolated Tech knows about it and where its stargates lead. Click it, and the map zooms in on it and opens it in the **System** tab on the right. A click on an empty place closes it.
- Right-click a system to make it your destination in the game, to plan a route or jumps from it or to it, to avoid it on routes, to copy its name, or to open it on zKillboard or Dotlan.

Wormhole systems aren't on the map, because no stargate leads to them. **Thera and Turnur**, below, shows the shortcuts through two well-known ones.

**Show:** chooses what the colors mean:

- **Security**: the security status of each system;
- **Sovereignty**: the alliance or faction that holds each system;
- **Ship jumps**, **Ship and pod kills** and **NPC kills**: what happened in each system in the last hour. The larger the dot and the stronger its color, the more of it. EVE counts these once an hour and doesn't show older ones; the line under the map says until when they count;
- **Incursions**: the systems under a Sansha incursion, with its influence and its staging system;
- **Faction warfare**: who occupies each system and how contested it is;
- **My assets**: what your characters and your corporations own in each system, as in **Values > Assets**;
- **My NPC kills**: the NPCs your characters killed in each system, as in **NPC Kills**.

The line under the name of a region is its total, or who holds most of it. The **Ranking** tab on the right lists the systems, holders or regions with the most; click one to fly there.

To make the tabs on the right wider, drag the edge between them and the map. Isolated Tech remembers how wide you leave them.

**My characters** puts the portraits of your characters on the map. While it is ticked and the map or its overlay is open, Isolated Tech asks EVE once a minute where they are. It is off until you tick it.

**Thera and Turnur** shows on the map the wormholes that lead out of these two systems, which players use as shortcuts through New Eden. It is off until you tick it. To plan a way through them, tick **Thera** or **Turnur** in the **Route** tab.

- A ring marks every system with such a wormhole: violet for Thera, orange for Turnur, and both when it is connected to both. Click the system, or point at it, and dashed lines in the same colors show where you can get from there. The **System** tab says which signature to warp to, the largest kind of ship that fits through and about how many hours the wormhole still stays open, and lists the systems at the other end.
- A wormhole can close early, when many ships have gone through it.
- The wormholes come from the players of EvE-Scout. Isolated Tech reads them every 5 minutes, only while this box or one of the two in the **Route** tab is ticked and the map or its overlay is open. **Jump** doesn't use them.

**Follow:** makes the map move along with one character. Choose who, and the map flies to them and shows their portrait; when they go through a stargate, jump or are moved in any other way, the map goes there too. If the system they were in is open in the **System** tab, the new one opens in its place.

- Isolated Tech asks EVE every 5 seconds where that character is, only while the map or its overlay is open, so the map is at most a few seconds behind the game.
- You can still move the map and open other systems; it goes back to the character at their next jump.
- Wormholes and the Abyss aren't on the map. While the character is there, the line under the map says so, and the map waits.
- Your choice is remembered for the next time. Choose **(nobody)** to stop.

**Overlay** keeps the map above every other window, so you see it while you play, like the map in Diablo or Path of Exile. It stays around the character you chose under **Follow:** and moves on when they jump. The mouse goes through it, so you click the game behind it as usual.

- **Alt+M** hides the overlay and shows it again. **Alt+Shift+M** switches between the large map in the middle of the screen and a small one at the side. Both work while the game is in front.
- The text above your character names the system you are in, says how far your destination is and which system comes next, and warns you in red when ships were lost there or on your way in the last hour. The destination is the last one you sent to the game from Isolated Tech, or the end of the route in the **Route** tab. One you set in the game itself isn't shown, because EVE doesn't tell Isolated Tech.
- Stargates that are very long on the map, mostly those to another region, are short dashed lines here, and the systems behind them stand next to the gate. What has no room there is left out. A line that would still be too long shows only its ends, with the name of the system each one leads to.
- Isolated Tech can be minimized or in the tray meanwhile. Your other characters are on the overlay too: EVE is asked once a minute where they are, unless you turn them off in its settings.
- In EVE, choose **Fixed Window** or **Window Mode** as the display mode. In **Full Screen** the game can cover the overlay.

The gear next to **Overlay** opens its settings. The overlay stays visible while they are open, so you see every change at once:

- **Show it:** always, or only while EVE is in front.
- **Shortcuts:** click a field and press the new keys; **Backspace** leaves it without keys. A warning sign means that another program already uses them.
- **Map:** choose a place from the list, or use **X** and **Y** to put the middle of the map anywhere, from the left edge of the screen to the right one and from the top to the bottom. What goes over the edge of the screen is cut off. The width, the height, the zoom, the opacity and the dark ground are here too.
- **Text:** the system, its region, your way and the warnings. **With the map** keeps the text just above your character, where no system is in its way. With any other place, or with its own **X** and **Y**, it stays there wherever the map is. **Size** is only for this text.
- **Move by Hand:** drag the map and the text with the mouse and click **Done**. The edges of the map resize it. The wheel zooms the map, or changes the size of the text when the mouse is over it.
- The small and the large overlay each keep their own map and text settings.
- **What it shows:** how many jumps around you, what the colors mean, which systems are named and what stands under the names: nothing, the numbers behind the colors or the jumps from you. The lines of the text, your other characters, the names of the next regions and the systems your routes avoid can each be turned off. **Clear** forgets your destination if you changed your mind; the route in the game stays as it is.
- **Danger:** from how many ships lost in the last hour a system glows red and you are warned.
- **Look:** the size of the names and of the systems, edges that fade out and a thin frame.

The overlay is only a window above the game: it doesn't read or change anything in EVE.

**System** shows the system you clicked: who holds it and when it can be attacked, what happened there in the last hour, what you own there, its stargates and its NPC stations. **Jump range** puts a ring around the systems a capital ship can jump to from there with Jump Drive Calibration V: 6 light-years for a Supercarrier or a Titan, 7 for a Carrier, a Dreadnought or a Force Auxiliary, 7.5 for a Command Carrier, 8 for a Black Ops or a Lancer Dreadnought and 10 for a Jump Freighter or a Rorqual. High-sec, Pochven and Zarzakh are left out, because no cynosural field can be lit there. The colors stay those you chose under **Show:**. While the rings are on, a button above the map says from which system; click it to turn them off.

The **NPC stations** of the system are at the end of the **System** tab, in the order of its planets and moons. Each has its picture, the planet or the moon it is at and how many agents it has. Click a station to open it, and click it again to close it:

- the corporation and the faction it belongs to, and what your assets there are worth;
- its services, such as the repair shop, the clone bay, the market, manufacturing or the LP store;
- its agents, each with their portrait, division, kind of missions and level, and whether they are a locator agent.

Point at a station to read its full name, and right-click a station or an agent to copy the name. Double-click an agent to see them in **Standings > Agents**. To go the other way, from an agent to their station, click the pin before the station there.

**Set Destination** gives a system to the autopilot in EVE, in place of the route it has there, and **Add Waypoint** adds it after the others. Both are on the **System** tab and in the right-click menu of a system:

- If you have several characters, a list opens and you pick the one who gets it. With a single character it is sent right away. The character has to be in the game: if they aren't, nothing happens, and EVE doesn't tell Isolated Tech.
- To go to a station, open it and click **Set Destination to This Station**, or right-click it.
- A character added before version 1.3.0 must be added again (**File > Characters... > Add Character...**) so Isolated Tech may set its destination.

**Route** finds the way between two systems through the stargates, and through the wormholes of Thera and Turnur if you want:

- Type **From:** and **To:**, or click **Route From** and **Route To** on a system. **Shorter**, **Safer** and **Less secure** choose the way like the autopilot in EVE does.
- Each step shows the security of the system or, in red, how many ships were lost there in the last hour. Click a step to fly there.
- **Also use:** lets the way go through the wormholes of **Thera**, of **Turnur** or of both, wherever they make it better. Under the number of jumps you see how many it would take through stargates only, or that no wormhole helps. Both are off until you tick them, and the way on the overlay follows them too.
- A part of the way through a wormhole is dashed on the map. The steps name the signature to warp to and the largest kind of ship that fits: check it before you leave, because a route doesn't know what you fly. Thera has no stargates and isn't on the map, so it only appears among the steps, and it counts as a jump. **Safer** accepts Thera and Turnur once you tick them, but still stays in high security space everywhere else it can.
- **Avoid on Routes**, on a system or in its right-click menu, keeps it out of every route. The **Avoid** button above the map shows how many systems you avoid and opens their list: type a system to add it, click one to fly there, click its **×** to allow it again, or **Avoid Nothing** to allow them all.
- **Set in Game** sends the route to the autopilot in EVE system by system, for the character you pick, so it flies exactly the way you see here. It doesn't fly through wormholes: go through them yourself.
- A route can start or end in Zarzakh but never goes through it, because EVE doesn't let you leave through another stargate right after you arrive.

**Jump** plans the way of a ship with a jump drive, from one cynosural field to the next:

- Type **From:** and **To:**, or click **Jump From** and **Jump To** on a system. While only the start is chosen, the map puts a ring around every system the ship can jump to from there; click one to go there.
- **Ship:** lists every ship that can jump. Isolated Tech downloads them from EVE the first time you open the tab, and once a month after that.
- Under the ship, choose the character who flies it. Next to each name you see how far they jump with that ship, or that they can't fly it yet. The squares are their levels in Jump Drive Calibration, Jump Fuel Conservation and, for a jump freighter, Jump Freighters, as of the last **Update > Skills**. Click a square to try another level: the plan then uses the skills under **Set by hand**, and your character's stay as they are.
- **Options** chooses where to stop: in any system, in systems with an NPC station if possible, or only in those. A jump freighter or a Rorqual can also fit Jump Drive Economizers, the modules for the low slots that save isotopes: choose which ones and click the squares for how many, or leave them at **None**. In **Fatigue now**, type the minutes of jump fatigue you already have, as EVE shows them.

Isolated Tech finds the way with the fewest jumps, without the systems you avoid on routes, and shows its distance, the isotopes it burns with their volume and price, how long you wait between the jumps and the jump fatigue at the end. **Copy** copies the stops as text.

Often there are other good ways, so the tab lists up to three, the best one first. The others stop somewhere else and need at most one more jump or four more stargates. Each row shows its jumps, how long you wait between them, what the isotopes cost, the regions or the systems it goes through and, in red, how many ships were lost at its stops in the last hour. The map draws the others as faint lines. Point at a row or at a line to compare them, and click it to take that way. The plan stays on it while you change the ship, the skills or the options, until you choose another start or destination.

Each stop on the list says how long the jump cooldown keeps you there, how many NPC stations it has and, in red, how many ships were lost there in the last hour. Click a stop, on the list or on the map, to open it:

- **Stop somewhere else** lists the other systems you could stop in, and the map puts a ring around all of them. Click one, on the list or on the map, and the plan goes through it.
- **Pin** keeps the stop, whatever ship and options you choose next. **Avoid** leaves the system out of your jumps and your routes.

**Through:** adds a stop of your own, and so does **Jump Through Here** in the right-click menu of the map.

Isolated Tech keeps to EVE's rules:

- no cynosural field can be lit in high-sec, Pochven or Zarzakh, so no jump ends there. You can still jump out of high-sec and Pochven;
- a jump freighter or a Black Ops can still go to high-sec: the plan jumps close to it and lists the stargates for the rest of the way. One jump counts as much as four stargates, so a short way may need no jump at all. Other ships with a jump drive aren't allowed in high-sec;
- while a system is under a Sansha incursion, only a Black Ops can jump there.

EVE doesn't show which systems an alliance has jammed with its own structures, so check your stops in null-sec before you jump.

### Industry

What you build and mine: the **Calculator**, **What to Build** with the blueprints you have, your industry **Jobs**, your **Blueprints** and your **Mining**.

#### Calculator

Works out what it costs to build an item and what you make selling it. The first time you open the tab, Isolated Tech downloads EVE's blueprint and solar system data (about 27 MB, refreshed once a month). If a refresh fails, it keeps using the data it has and says from when that is.

1. Click **Choose...** and search for what you want to build, for example `Jaguar`.
2. Pick the **Character:** whose skills build and invent it (your **Industry** character from **Characters** at first), the number of **Runs:**, and the blueprint's **ME:** and **TE:**. When your characters or your corporations have the blueprint, Isolated Tech fills in the ME and TE of the best one (the highest ME, then TE, an original before a copy) and names it under **Runs**, such as `Isolated Tech [ISOTE]: original, ME 10, TE 20`; you can still change them. If you have a copy of an item you would otherwise invent, the note under the settings says so: clear **Include invention** to build from it. The blueprints are those of the last **Update > Blueprints** and **Corporation**.
3. Type the **System:** you build in. As you type, Isolated Tech suggests matching systems with their security and region; pick one with the arrow keys and Enter, or click it. Isolated Tech then shows the system's security and its manufacturing cost index, refreshed every hour.
4. Choose where you build: an NPC station, or a Raitaru, Azbel or Sotiyo, and the structure's **Facility tax %**. Click **Rigs** to fit up to three rigs, as in the game: M-Set rigs in a Raitaru, L-Set in an Azbel and XL-Set in a Sotiyo, such as Basic Small Ship ME II, Advanced Component TE I, Equipment Efficiency II or the Thukker rigs. Under each rig you see what it takes off the materials and the time in your system and which items it covers. A rig counts only for those items, the components you build in the chain too, and you can't fit two of a kind, such as the T1 and the T2. The bonus grows 1.9 times in low-sec and 2.1 times in null-sec and wormholes, as in the game. The button then says how many rigs are fitted and how many of them count for the item, such as `3 fitted, 2 used`; hover it for their names. Each structure keeps its own rigs. **Reactions in** chooses the Athanor or Tatara that runs the reactions when you build the chain from them, with its reactor rigs: Composite, Hybrid or Biochemical Reactor ME and TE in an Athanor, Reactor Efficiency in a Tatara, which also takes 25% off the reaction time. Reactor rigs count 1.1 times in null-sec.
5. **Selling** names your selling character from **Characters**, whose fees count. The **Sales tax** comes from its Accounting skill: 7.5% less 11% for each level. The **Broker fee %** is its fee in Jita 4-4: 3% less 0.3% for each level of Broker Relations, less 0.03% for each point of standing with the Caldari State and 0.02% for each point with the Caldari Navy. If you sell somewhere else, type your fee, for example in a player structure the owner's fee plus 0.5%; Isolated Tech keeps it, and the arrows button next to the character's name goes back to its fee in Jita.

The **Materials** tab lists what the job uses, with the price you pay for each and whether you build it or buy it. The **Result** at the top right shows, in groups, what the product sells for and the sales tax and broker fee; the materials, the job fees, the invention, the total cost and **To spend** (the ISK you still pay out: what is left to buy, the job fees and the invention); the profit and the ISK per hour; and the build time. When the window is wide enough, it shows them in two columns: what the item sells for and costs on the left, and To spend, the profit and the times on the right. Hover a line for more, such as the price per unit, the chance of invention or what the surplus is worth.

**Building components.** The **Components:** setting decides what you make yourself:

- **Buy all**: every component is bought;
- **Build when cheaper** (the default): Isolated Tech works out what each component would cost you to make, all the way down: Tech II components from their blueprints, advanced materials from reactions, fuel blocks from their blueprints. Whatever costs less to make than to buy is built; the rest is bought;
- **Build all from reactions**: the whole chain is built, from the fuel blocks and the reactions to the finished item, even where buying would cost less. Only the raw materials are bought, such as moon materials, gas, ice products and planetary materials.

The **Build or buy** tab lists every item you could make with its market price, build cost and job time; **More profitable** says whether building or buying it costs you less, and **Saving** how much you save that way; tick or clear **Build** to decide yourself. Set the ME and TE of your component blueprints above the table (reactions have none). Reactions run in a refinery and only in low-sec, null-sec or a wormhole, so in high-sec their products are bought. The **Shopping list** tab shows everything left to buy, and its **Copy for Multibuy** button copies it to paste into Multibuy in EVE.

**Using what you already have.** The **Stock:** setting leaves out what your characters already own, from their assets as of the last update:

- **Don't use** (the default): everything is bought or built;
- **In the build system**: only items in the system typed in **System:** count;
- **Anywhere**: items anywhere count.

The items of all your characters count, in hangars, containers and cargo holds; fitted modules and assembled items don't. What you have is taken first at every step of the chain: the **Shopping list** shows **Needed**, **In Stock** and **To Buy**, the **Build or buy** and **Chain** tabs show what comes from stock, and an item you have enough of needs no job at all, so a surplus you kept from an earlier build is used up first. **To spend** in the Result drops by what you have; it can be higher than the total cost when you keep a surplus, as you pay for whole runs now and use the rest later. The total cost and the profit stay the same, as the items you have are worth their market price too. Run **Update > Update...** for **Assets** after buying or moving items, so Isolated Tech sees them.

**The production chain.** The **Chain** tab shows the order to build in, from the raw materials to the finished item. Step 1 is buying the Shopping list. Each next step lists its jobs, for a ship for example the fuel blocks, the simple reactions, the complex reactions, the components and last the ship itself, with the runs, what the job makes, what the chain needs and the job time. Click a job to see what it uses in the rows under it: how many, and where each comes from, **Step 2** and so on when another job makes it, **Bought** when it is on the Shopping list and **In stock** when your assets cover it. Click it again, or press Space, to close it. **Expand all** and **Collapse all** open or close every job. The jobs keep the order to build in, so the table doesn't sort by its columns; the **Uses** column, with everything a job uses on one line, can be turned on from the column menu. The jobs of one step run side by side on the character's manufacturing and reaction lines, and the step takes as long as its slowest job. What the whole chain needs of one item is made in one job, so a fuel block used by five reactions is built once. To see the whole chain from the reactions, choose **Build all from reactions**. The time of all the steps before the final build is shown as **Component time** and counts in the ISK per hour.

**Surplus.** A job makes whole runs, so it often makes more than you need: a reaction makes 100 or more units per run, and a chain may need only a few of them. The **Surplus** column shows what is left over, and the **Surplus** setting above the Build or buy table decides how it counts:

- **Keep it for later builds** (the default): the surplus costs nothing, as it goes into your next builds;
- **Sell it**: you sell the surplus at the market price less the sales tax and broker fee, and only the difference between what it cost you to make and what you get for it counts;
- **Count it as waste**: you pay for everything the jobs make.

The Result shows what the surplus cost you to make and what it adds to the cost.

The numbers follow EVE's rules:

- each material is the base quantity times the runs, less the blueprint's ME and the structure's bonus, never less than one per run;
- the build time is cut by the blueprint's TE, the structure, Industry (4% a level), Advanced Industry (3% a level), every skill the blueprint needs that speeds up building, such as Advanced Small Ship Construction or Mechanical Engineering (1% a level; Mutagenic Stabilization 2% a level), and a Zainou 'Beancounter' Industry implant (1%, 2% or 4%). The same goes for the components you build, while a reaction gets only the bonuses of the refinery and of the Reactions skill (4% a level);
- the job fee is the estimated item value (from EVE's adjusted prices) times the system's cost index, less the structure's bonus, plus the facility tax and the 4% SCC surcharge;
- invention and copying jobs pay the same fee on 2% of the item value;
- a system's security counts as in the game: anything above 0.0 is at least 0.1, low-sec;
- the broker fee is at least 100 ISK;
- prices come from your price provider.

**Tech II items.** With **Include invention** ticked, the cost of inventing the blueprint copies is added: datacores, the decryptor, and the copying and invention job fees, spread over the runs of a successful copy. The **Invention** tab compares building without a decryptor and with each decryptor: the chance of success with your skills (base chance × (1 + science skill levels / 30 + encryption skill level / 40) × the decryptor's bonus), the runs, ME and TE of the invented copy, the invention cost per run, the cost and profit per unit, and the ISK per hour. Each invented copy has only a few runs, so every copy is a job of its own: the materials are rounded job by job, and the jobs run side by side on the character's manufacturing lines (1 + Mass Production + Advanced Mass Production). The build time and the ISK per hour use that time, and the Result shows how many jobs run at once. The most profitable choice is selected; click another row to see its materials and numbers. While it is ticked, **ME:** and **TE:** show the invented copy's values for the chosen row and can't be changed. Clear **Include invention** if you already have the copy, and set its ME and TE yourself. The box is greyed out for blueprints that can't be invented.

**Tech III items.** Strategic cruisers, tactical destroyers and their subsystems are invented from Sleeper relics instead of a Tech I copy. With **Include invention** ticked, the **Invention** tab compares each relic (Intact, Malfunctioning and Wrecked) without a decryptor and with each decryptor; **Invented With** names both. An Intact relic has the best chance and gives the most runs, but costs the most. The relic is used up on every try, so its price is part of the invention cost, with the datacores and the invention job fee; there is no copying fee. The chance uses the same formula, with Sleeper Encryption Methods as the encryption skill.

**Where to sell.** The **Markets** tab shows what the item sells for in the five trade hubs: Jita 4-4, Amarr VIII (Oris), Dodixie IX-20, Hek VIII-12 and Rens VI-8. Isolated Tech reads their orders from EVE when you open the tab, and again after 5 minutes. For each hub you see how many jumps it is from the system you build in, the lowest sell order and how many are listed in the hub's station, the highest buy order you can sell to there and, as **Sellable Now**, how many its buy orders take for no less than 90% of that price (lowball orders at a few ISK don't count), and about how many are bought from sell orders each day in its region. Two profits follow, both after the total cost: **Sell Order Profit** lists everything you build at the lowest sell order and pays the broker fee and the sales tax; **Buy Order Profit** sells it all to the buy orders right away, the best price first, and pays only the sales tax. It stays empty when the buy orders can't take everything. The line above the table names the hub and the way of selling that pay most, how much more that is than in Jita, and whether fewer sell there a day than you build. That hub is in bold. Every hub uses your selling character's sales tax and its broker fee in that hub, which drops with its standing with the faction and the corporation that own the station: the Caldari State and the Caldari Navy in Jita, the Amarr Empire and the Emperor Family in Amarr, the Gallente Federation and the Federation Navy in Dodixie, the Minmatar Republic and Boundless Creation in Hek, the Minmatar Republic and the Brutor Tribe in Rens. A broker fee you typed in Selling doesn't count here. Moving the items there is up to you, so the jumps are only shown.

If the character's skills aren't saved yet, they count as level IV; run **Update > Skills** for the real ones. If the character lacks a skill needed to build or invent the item, a note under the settings says so.

#### What to Build

Ranks blueprints by what they earn, so you can see what is worth building: the ones your characters and your corporations have, or every blueprint in EVE. Each kind of blueprint is ranked once, for one run.

The choices at the top decide what you see, and Isolated Tech keeps them:

- **Blueprints**: **Yours and your corporations'** ranks what you have, with the best one of each kind (the highest ME, then TE, an original before a copy). **All in EVE** ranks every blueprint that makes an item, about 4,000. A blueprint you don't have counts as a Tech I original researched to ME 10 and TE 20, as a Tech II or Tech III copy invented with the most profitable decryptor (and relic), or, for faction, storyline and other items, as a copy whose own price isn't counted, since those copies come from LP stores, missions and loot.
- **Tech**: tick **T1**, **T2**, **T3**, **Faction**, **Storyline** or **Other** (officer, deadspace and similar items) to show them.
- **Category**: one category of products, such as **Ship**, **Module** or **Charge**, or all of them.

The first time you open the page, and the first time you choose **All in EVE**, Isolated Tech works out the blueprints with the **Calculator**'s settings: its character, system, structure, rigs, facility tax, **Components** and **Surplus**, and the fees of your selling character. Your blueprints take a few seconds, all of EVE's about a minute; a bar shows how far it is. **Tech** and **Category** only filter what was worked out, so they change the list at once. **Rank Again** works the blueprints out again, for example after you change the Calculator's settings, run **Update > Blueprints** or want today's prices. The line at the top says when the ranking was made and with which settings.

For each blueprint you see the product, its tech and group, who has the blueprint, which blueprint the numbers count with (the **Original** or a copy and the runs it has left, or **Researched original**, **Invented** or **Copy, price not counted** for one you don't have), its ME and TE, how many one run makes, the **Cost** and **Profit** of one run, the **All Runs Profit** of a copy you have, the **Margin** (the profit as a share of the cost), the **ISK/h** with the components' time included, the **Time** of one run, and how many are **Sold per Day** in The Forge, read for the 200 most profitable ones shown. **Skills** says **Missing** when the Calculator's character lacks a skill to build it. What that character can build comes first, the most ISK per hour at the top; click a column to sort by it, and search or filter as in any table. Reaction formulas aren't ranked.

Double-click a blueprint to open it in the **Calculator** with the same ME and TE, and with **Include invention** ticked only for one that is invented.

#### Jobs

Your industry jobs: activity (manufacturing, research, copying, invention, reactions), blueprint, product, runs, facility, cost, start and end date and status. A job that has finished shows as **Ready** until you deliver it. Finished jobs are kept.

Your corporations' jobs are listed too, when a character with **Factory Manager** was added with **Also read the corporation**: **Owner** shows the corporation and who started the job.

#### Blueprints

Your blueprints and your corporations' in one list: owner, blueprint, **Original** or **Copy**, ME, TE, the runs a copy has left, how many sit in one stack, location, container and where it sits, such as the hangar. **Owner** shows the character's portrait or the corporation's logo.

- Run **Update > Blueprints** for your characters' blueprints. Characters added before Isolated Tech read blueprints must be added again (**File > Characters... > Add Character...**); until then their update says so. Tick **Also read the corporation** again for the characters that had it, or their corporation's data stops.
- Run **Update > Corporation** for your corporations' blueprints. EVE only gives them to a **Director** added with **Also read the corporation**.

#### Mining

Everything your characters mined, kept for as long as you keep the app (EVE only shows 30 days). Run **Update > Mining Ledger** to fill it.

- Each row shows the ore's icon, the date, character, system, ore, kind, quantity, volume, unit value and value. Valued at the compressed ore price, the icon is the compressed ore's.
- **Show:** picks the period: Today, Last 7 days, Last 30 days, This month or All time.
- **Value:** chooses how the ore is valued: at the ore price, at the compressed ore price, or as the refined minerals. For refined minerals, set your **Refining yield (%)**; **Refined Into** then shows the minerals each row gives, and hovering it shows what each one is worth.
- **Statistics** shows the totals for what's in the table: volume, value, days mined and ISK per day. **Group by:** splits them by day, character, ore, kind or system, with each group's share of the total, and grouped by ore also shows the quantity. Valued as refined minerals, **Group by: Material** shows how much of each mineral your mining gives; what can't be refined, like gas or mission ore, is listed as it is.

A character added before version 1.0.14 must be added again (**File > Characters... > Add Character...**) so Isolated Tech may read its mining ledger.

### Standings

Who you can work for: your **Standings** and the list of all **Agents**.

#### Standings

Your characters' standings with EVE's factions, NPC corporations and agents. Run **Update > Standings** to fill it.

The tab has two sides. Drag the bar between them to make one wider; Isolated Tech remembers where you leave it.

- **Factions and corporations** (left): each faction, best standing first, with its corporations just below it, indented. Corporations whose faction you have no standing with come after, then those whose faction isn't known. Each has its logo.
- **Agents** (right): each agent with their portrait, standing, corporation, level, division and system. The corporation and faction show their logos. Click the pin before the system, or double-click the agent, to see their station on the **Map**.
- Click a faction on the left to see only its agents on the right, or a corporation to see only that corporation's agents, for the same character. **Show All Agents**, Esc, or a click below the rows shows every agent again.
- A click on an agent, a corporation or a faction in **LP Store > Report** opens this page with it selected.
- Positive standings are blue, negative ones red.
- Each side has its own filters and columns. Click a column header to sort another way; the grouping on the left comes back when the tab is opened again.

The corporation, faction, level, division and system of an agent, and the faction of a corporation, come from the agent list of **Standings > Agents**. Isolated Tech downloads it by itself the first time you open **Standings** or **LP Store > Report** without it, and fills these in when it is done.

EVE's API gives the standing without the bonus from the Connections, Diplomacy and Criminal Connections skills, so it can differ a little from the value the game shows with your skills applied.

A character added before version 1.0.16 must be added again (**File > Characters... > Add Character...**) so Isolated Tech may read its standings.

#### Agents

A searchable list of all of EVE's NPC agents: name, corporation, faction, division, level, type, whether it is a locator agent, and its station, system, constellation, region and security status. Each agent shows their portrait, and their corporation and faction their logos; the pictures load as the rows come into view.

- Click the pin before the station of an agent to open the **Map** at that system, with the station open and the agent marked in it. A double-click on the agent, or **Show on Map** for the selected one, does the same. On the map, a double-click on an agent brings you back here.
- Isolated Tech downloads the list by itself the first time **Standings**, **LP Store > Report** or the **Map** needs it. It changes rarely; click **Refresh Agent Data...** to download it again.
- System, constellation and region names have a zKillboard icon. Click it to see the recent kills there, so you can judge how dangerous the area is.

### Skills

A skill planner: make training plans for each character and see how long they take.

Run **Update > Skills** first. The first time, it also downloads the list of EVE's skills, which takes a few seconds.

**At the top** you see the character's attributes, total and unallocated skill points, and when the next attribute remap is available. The attributes are the ones EVE reports, with implants and any active cerebral accelerator.

**Cerebral accelerators.** Isolated Tech works out from the attributes how much an active accelerator adds, recognizes which accelerator gives that bonus, and how long it lasts with your Biology skill. EVE doesn't say when it was injected, so Isolated Tech counts from the first time it sees it; skills are read every time Isolated Tech starts, so start it soon after you inject one. The end date is shown next to the skill points, marked "about" while it is an estimate. Click **Accelerator...** to type the time left that EVE shows when you hover the booster icon under Active Boosters (for example `505:31:31`, hours:minutes:seconds), a time like `6d 4h`, or the end date. Training times use the accelerator until it ends and the normal speed after that, splitting a level that is in training when it runs out.

**Plans** (left): **New...**, **Rename...**, **Copy...** and **Delete**. A character can have as many plans as you like.

**The plan** (right) lists each skill level in training order: training time, finish date, how much is already done, skill points, attributes, group and notes. **Prerequisite** marks levels added because a planned skill needs them. Below the list are the total training time, the finish date, the skill books you still have to buy with their price, and how many skill injectors would finish the plan right away, with their price.

**Skill injectors.** Isolated Tech counts the cheapest mix of Large and Small Skill Injectors that gives the skill points the plan still needs, after your unallocated skill points. It follows EVE's rule that an injector gives fewer skill points the more the character has: a Large Skill Injector gives 500,000 SP under 5 million, 400,000 up to 50 million, 300,000 up to 80 million and 150,000 above that, and a Small one a fifth of that. The count goes up a threshold as soon as the injected points cross it. Prices come from your price provider.

- **Add Skills...** opens the skill browser, with a search box and the skills by group. Each group says how many of its skills are trained; click it to open it, then click a skill to see its description, rank, attributes and what it requires (trained, planned or missing). Click **Plan to I** ... **Plan to V**; the levels and prerequisites it needs are added for you.
- **Remove** takes the selected levels off. Levels that need them, and prerequisites nothing else needs, go too; Isolated Tech asks first.
- **Move Up** and **Move Down** change the order. A skill can't go above something it needs.
- **Notes...** adds a note to a level.
- **Import...** adds skills from text: a skill list, one per line (for example `Caldari Cruiser 4` or `Caldari Cruiser IV`), or a ship fit copied from EVE. For a fit, Isolated Tech adds every skill the ship, modules, charges and drones need.
- **From Skill Queue** adds the skills in the character's training queue in EVE, in the same order.
- **Copy as Text** copies the plan as a skill list, one level per line, to paste anywhere.

Training times use the character's attributes as of the last update and assume an Omega clone. Levels you have trained leave the plan by themselves after the next update.

A character added before version 1.0.16 must be added again (**File > Characters... > Add Character...**) so Isolated Tech may read its skill queue.

## Working with tables

Most pages show a table, and all of them work the same way.

**Search and filters**

- Type in the **Search** field to show only the rows that contain the text in any column. As you type, the rest of a name from the table appears in gray; **Tab** writes it. The **x** at its end clears the field.
- Click **Filters** to filter by column. Each line has a tick box to turn it on or off, **And**/**Or** to combine it with the line above, the column to look in (**All** looks in every column), the condition (Contains, Equals, Not Equals, Starts With, Ends With, Greater Than, Less Than) and the value, such as `1.5b` for an amount or `2h 30m` for a time; **+** adds a line and **-** removes it. Click **Filters** again to hide the lines: the filters keep working, and the button shows how many there are, such as **Filters (2)**.
- **Clear** removes the search and all filters. **Showing X of Y** says how many rows match.
- **Save...** saves the search and the filters under a name; **Load...** brings them back. Saved filters belong to their page.

**Pictures**

- Items, characters, agents, corporations, alliances and factions show their picture before the name, and so do the stations in **Assets** and on the **Map**. Isolated Tech downloads a picture the first time it comes into view and keeps it on your computer.

**Amounts**

- Amounts in ISK stand on the right, so their digits line up, and the header says **(ISK)** instead of every cell. Other numbers stand on the right too.
- Amounts that can be a gain or a loss are green when you got ISK and red when you paid it: the amounts in **Journal**, the totals in **Transactions** (what you bought is negative) and the profits in **Abyss**, **Industry**, **LP Store** and **Market Orders**.

**Columns**

- Hover a column header to see what the column shows and how it is worked out. **Choose Columns...** shows the same when you hover a column in its list.
- Click a column header to sort by it; click again to reverse. Numbers and amounts sort as numbers.
- Drag a header to move the column. The order is remembered.
- Drag the edge of a header to make a column wider or narrower. The widths are remembered, in every table of Isolated Tech. Right-click a header and choose **Reset Column Widths** to fit the columns to what they show again.
- Columns that only show an icon are as wide as the icon and can't be resized.
- Right-click a header and choose **Choose Columns...** to show or hide columns. Some useful columns are hidden at first, such as the IDs.

**Copying**

- Select rows, right-click a cell and choose **Copy** followed by the column name. The values of that column for the selected rows are copied, one per line.

## Settings

Open **Options > Settings...**.

- **Theme:** Light, in the style of Windows 11, Dark, EVE, New Eden, which looks like the windows of the game and uses its icons, or Adwaita, the dark look of GNOME apps such as Files. On Windows, **Windows Classic** brings back the older Windows look. Restart Isolated Tech to see the new theme.
- **Price provider:** where prices come from:
  - **CCP (ESI, global average)**: EVE's own average price across all markets;
  - **Fuzzwork (Jita 4-4 sell price)**: prices from the Jita 4-4 market;
  - **Janice (Jita 4-4, requires API key)**: Janice's Jita prices. Janice has no public API, so you need your own key. **How do I get one?** explains how to ask for it on their Discord. The key is stored encrypted.
- **Default price:** which price is used to value items: Sell Maximum, Sell Average, Sell Median, Sell Percentile, Sell Minimum, Midpoint, Buy Maximum, Buy Average, Buy Median, Buy Percentile or Buy Minimum. It only applies to Fuzzwork and Janice; CCP has a single average price.
- **Gamelogs folder:** where EVE writes its Gamelogs, used by NPC Kills and the Abyss voice. Usually found by itself, also for EVE run through Steam (Proton), Lutris, Bottles, Heroic or Wine on Linux. If EVE is in more than one place, the folder EVE used last is picked; **Browse...** sets it by hand.
- **Extra backup copy folder:** a second folder for the automatic backups, such as a cloud-synced one.
- **Backup password** and **Repeat password:** every backup also keeps your EVE logins protected with this password, so a backup restored on another computer needs no characters added again. Leave it empty and the logins in a backup work only on this computer. Use at least 8 characters; Isolated Tech can't recover a forgotten password.
- **Updates:** **Check for new versions automatically**.
- **Notifications:** which desktop notifications you get. See [Tray icon and notifications](#tray-icon-and-notifications).
- **Sounds:** **Play a sound when the mouse moves over or clicks a button** gives a short, soft tick when the mouse moves over a button, a tab, a menu or a list, and a click when you press it. **Volume** sets how loud; moving it plays the click so you can hear it. It is off at first and works as soon as you click **Save**.

After changing the price provider or the default price, click **Now** next to **Market Prices** in **Update > Update...** to load the new prices.

## Copy EVE Settings

Copies EVE's in-game settings (window positions, overview, chat channels and so on) from one character to another, so a new character looks like your main straight away. Open it from **File > Characters... > Copy EVE Settings...**. Close EVE before you copy.

1. Check the **EVE settings folder:**. It is the folder ending in `_tranquility` inside `%LOCALAPPDATA%\CCP\EVE` on Windows, or inside `AppData/Local/CCP/EVE` in EVE's Proton or Wine folder on Linux. Isolated Tech finds it by itself for Steam (also when the launcher was added as a non-Steam game), Lutris, Bottles, Heroic and Wine. If there are several, it picks the one EVE used last. **Browse...** picks another one and **Rescan** reads it again.
2. Pick the **Source character:** to copy from and the **Target character:** to copy to. If you use several launcher profiles, pick the source and target launcher profile too.
3. Keyboard shortcuts are saved per account, not per character. Tick **Also copy keyboard shortcuts** to copy them too, together with the other account-wide settings. Isolated Tech picks the account files of the chosen characters for you.
4. Click **Copy Settings** and confirm.

Before replacing anything, Isolated Tech makes a backup of the target files and checks it. If the copy fails, the files are left unchanged or put back from the backup. The backups stay in a `.evefarm-backups` folder inside EVE's settings folder.

## Backups and restoring

- Isolated Tech backs up your data automatically once a day. It keeps the last 7 days and one backup per month for a year, in `%USERPROFILE%\.evefarm\backups` (`~/.evefarm/backups` on Linux).
- **Options > Settings... > Extra backup copy folder** copies every automatic backup to a second folder too.
- **Options > Backup Data...** saves a backup wherever you like.
- **Options > Restore Data...** restores a backup. Isolated Tech checks the file first, then puts it in place the next time it starts. Your current data is saved beside it before it's replaced, so you can go back.
- Before installing an app update, Isolated Tech also backs up your data. It keeps the backups of the last 3 updates.
- Every backup also keeps EVE's Gamelogs from the folder set in **Options > Settings... > Gamelogs folder**, compressed. They are the history of your fights and officers, and Isolated Tech reads them again when it learns to read more from them. **Restore Data...** puts them back in the Gamelogs folder of the computer you restore to, creating it if EVE hasn't run there yet, and says how many it put back. A Gamelog that is already there is kept when it holds more than the one in the backup.

A backup restored on another computer, user account or system keeps all the history. Its logins can only be read where they were saved, unless a **Backup password** was set in **Options > Settings...** when the backup was made: **Restore Data...** then asks for that password and the characters work right away. Characters already added on the computer you restore to keep their logins, and any other character is listed once to be added again, which keeps all its history. A backup keeps the password it was made with, so after you change the password, older backups still open with the old one. Restoring on the same computer never asks for it.

## App updates

- Isolated Tech checks for a new version when it starts and once a day. When there is one, an **Update available** button appears at the top right; in a small window it shows only the number of the new version.
- **Help > Check for Updates...** checks right away.
- The update window shows the release notes. **Update Now** downloads and installs the update and restarts Isolated Tech; until it restarts, **Cancel** stops the update and nothing changes. **Later** asks again next time. **Skip This Version** stops asking until a newer version comes out.
- An update is only downloaded from Isolated Tech's GitHub releases and only installed when its signature matches the release key built into the app. Your data is backed up first.
- When Isolated Tech is in a folder only an administrator can change, such as `C:\Program Files`, the update window says so and **Update Now** asks Windows to allow the update. Choose **Yes**, and Isolated Tech closes, puts the new version in place and starts again, as you, not as administrator. Choose **No**, and nothing changes: Isolated Tech stays open and tells you why it couldn't update. The part that runs as administrator checks the signed download and its own script again before using them, so another program can't swap them in the meantime.
- On Linux, when Isolated Tech can't change its folder, the update window says so and **Download** opens the release page instead.
- To stop the automatic check, clear **Check for new versions automatically** in **Options > Settings...**.

If you go back to an older version, it won't open data a newer version has already saved; install the newest version again.

**Help > About Isolated Tech** shows the version you have.

## Tray icon and notifications

- Minimizing Isolated Tech hides it in the tray, next to the clock. Double-click the tray icon, or right-click it and choose **Open**, to bring it back; on Linux one click is enough. **Exit** closes the app. While a dialog is open, such as **Settings**, it minimizes to the taskbar instead, so you don't lose what you were doing there. The same happens on a Linux desktop without a tray, such as GNOME without its AppIndicator extension.
- Isolated Tech shows desktop notifications (on Linux through `notify-send`) for Abyss runs (entering the Abyss, a run saved, the loot counted, a ship lost), for every 1,000 NPCs killed in belts, and for a new version while the window is hidden or minimized.
- Every 15 minutes while it runs, Isolated Tech also checks your characters and tells you about:
  - **industry jobs** that are ready to deliver;
  - **market orders** that someone else has outbid at the same station: a cheaper sell order or a higher buy order. Orders of your own characters don't count;
  - **skill queues** that end within 24 hours or are empty;
  - **your contracts** that someone accepted in the last day, or that expire within 24 hours. Contracts for your corporation don't count;
  - **LP Store purchases** whose lowest sell price climbs back to their **Target Price** after being below it. See **Purchases** in the [LP Store](#lp-store).

  Each event is shown once. An order that is outbid again after leading is shown again. The market order check runs even when its notification is off, as it keeps the **Outbid** column of Market Orders up to date. When several things happen at once, they come in one notification per kind. Turn each kind on or off under **Notifications** in **Options > Settings...**. Skill queue notifications need the character added with Isolated Tech 1.0.16 or later.

## Your data and privacy

Everything stays on your computer, in `%USERPROFILE%\.evefarm` on Windows and `~/.evefarm` on Linux, a folder that still has the old name of the app:

- `evefarm.db` holds your characters, history and settings;
- `backups` holds the automatic backups;
- `logs` holds the log files.

Isolated Tech logs in through EVE's official login (EVE SSO), so it never sees your password. Logins and the Janice key are encrypted: on Windows with Windows' own protection, so only your Windows account can read them; on Linux with a key kept in your desktop keyring. The short-lived access EVE hands out for a login lasts 20 minutes and is only kept in memory, never saved.

Isolated Tech has no telemetry and sends nothing to its developer. It only connects to:

- EVE's official login and API, for the characters you add and for what EVE shows to everyone, such as prices and who holds each system;
- Fuzzwork, for market prices and EVE's static data (items, NPCs, agents, the map);
- Adam4EVE, only when EVE doesn't say where one of your places is, for its public list of player structures. The whole list is downloaded, so Adam4EVE doesn't learn which places are yours;
- EvE-Scout, only while **Thera and Turnur** is ticked in the **Map** tab, or **Thera** or **Turnur** for its routes, for the list of their wormholes. EvE-Scout doesn't learn where you are or where you are going;
- Janice, only if you choose it as your price provider;
- EVE's image server, for the pictures of the items, stations, characters, agents, corporations, alliances and factions you see in the app;
- GitHub, to check for and download updates;
- zKillboard and Dotlan, only when you click one of their links.

A character's ship is only read while you track Abyss runs for it. Its location is only read then and, if you tick **My characters** or choose it under **Follow:** in the **Map** tab, while the map or its overlay is open. The overlay also reads where your other characters are, unless you turn off **Your other characters** in its settings. Isolated Tech saves the runs it detects, not where the character has been.

While the overlay of the map is on, Isolated Tech hears its shortcuts even when another program is in front, and no other keys. If you show the overlay only while EVE is in front, it also looks at the title of the window in front twice a second, without saving it.

The only thing Isolated Tech changes in the game is the route of your autopilot, and only when you set it from the **Map** tab.

Your corporation's wallets, journal, transactions, assets, market orders, contracts, industry jobs and blueprints are only read for the characters you add with **Also read the corporation**, and only as far as their corporation roles allow.

**Uninstalling:** close Isolated Tech and delete the folder you unzipped it into. To remove your data too, delete `%USERPROFILE%\.evefarm` (`~/.evefarm` on Linux); copy any backups you want to keep first. On Linux, also delete **Isolated Tech login key** from your keyring (**EVE Farm login key** if you added your first character before version 1.1.0). Isolated Tech installs nothing else and doesn't change system settings.

## Trademarks

© 2014 CCP hf. All rights reserved. "EVE", "EVE Online", "CCP", and all related logos and images are trademarks or registered trademarks of CCP hf.

Isolated Tech is an independent, fan-made application that uses the official EVE Online APIs under the EVE Developer License Agreement. It is not made, endorsed or supported by Fenris Creations (formerly CCP Games), is not affiliated with it in any way, and Fenris Creations is not responsible for its content or functioning.

# Isolated Tech

Isolated Tech is a desktop app for Windows and Linux that keeps all your EVE Online characters in one place: assets and net worth over time, wallet journal and transactions, market orders, contracts, industry jobs, blueprints, mining ledger, loyalty points and LP store value, standings with factions, corporations and agents, a skill planner, an industry calculator with invention, build or buy and reactions, NPC kills from your game logs, officer spawns and drops, agents, Abyssal Deadspace runs with a timer that starts and stops by itself, and a map of New Eden with routes, a jump planner that uses your characters' skills, sovereignty, live kills and jumps, NPC stations with their services and agents, your own assets and characters, a button that sets your destination in the game, and an overlay that keeps the map above the game while you play. It has light and dark themes, and one that looks like the windows of the game, with its icons.

The app was called EVE Farm until version 1.0.51. If you have that version, see [Coming from EVE Farm](#coming-from-eve-farm).

## Download

**Windows**

1. Download `IsolatedTech-<version>-win64.zip` from the [latest release](https://github.com/alexandruconea/isolated-tech/releases/latest).
2. Unzip it anywhere, for example `C:\Games\IsolatedTech`, and run `IsolatedTech.exe`. Java is included, so there is nothing else to install.

**Linux** (64-bit)

1. Download `IsolatedTech-<version>-linux-x64.tar.gz` from the [latest release](https://github.com/alexandruconea/isolated-tech/releases/latest).
2. Extract it anywhere, for example with `tar -xzf IsolatedTech-<version>-linux-x64.tar.gz -C ~/Applications`, and run `IsolatedTech/bin/IsolatedTech`. Java is included. `IsolatedTech/add-to-menu.sh` adds Isolated Tech to your applications menu.
3. Isolated Tech keeps the key to your EVE logins in your desktop keyring (GNOME Keyring, KWallet or another Secret Service keyring), so it needs `libsecret`. Most desktops already have it; on Ubuntu, Debian or Mint, `sudo apt install libsecret-1-0 gnome-keyring` adds it.
4. Optional: `speech-dispatcher` or `espeak-ng` for the aggro voice in the **Abyss** tab, and `notify-send` (package `libnotify-bin` on Ubuntu) for notifications.

EVE run through Steam (Proton), Lutris, Bottles, Heroic or Wine is found by itself. If the Gamelogs folder isn't found, set it in **Options → Settings...**.

Then open **File → Characters... → Add Character...** and log in with your EVE account in the browser window that opens.

## Coming from EVE Farm

EVE Farm (version 1.0.51 and older) can't install Isolated Tech by itself, so download it once:

1. In EVE Farm, make a backup with **Options → Backup Data...**, then close it. If it is in the tray, right-click its icon and choose **Exit**.
2. Download Isolated Tech and unpack it, as described above.
3. Run it. Your characters, logins and history are already there, because both use the same data. EVE Farm can't open that data anymore afterwards.
4. Shortcuts to `EVEFarm.exe` still start the old app, so make new ones. On Linux, run `IsolatedTech/add-to-menu.sh` to replace the entry in your applications menu.
5. You can now delete the old `EVEFarm` folder. **Don't delete the `.evefarm` folder in your user folder: that is your data**, and it keeps its old name.

## Updates

Isolated Tech checks for a new version when it starts and once a day. **Help → Check for Updates...** checks right away. An update is only downloaded from this repository's releases, and only installed when its signature matches the release key built into the app. Your data is backed up before the new version is installed.

## Your data

Everything stays on your computer, in `%USERPROFILE%\.evefarm` on Windows and `~/.evefarm` on Linux (readable only by your user), a folder that still has the old name of the app:

- `evefarm.db` holds your characters, history and settings;
- `backups` holds automatic daily backups (the last 7 days and one per month for a year). Each backup also keeps your EVE Gamelogs, and restoring it puts them back in the Gamelogs folder;
- `logs` holds the log files.

EVE only shows the last 30 to 90 days of most history, so Isolated Tech saves it as it updates and keeps it for as long as you keep the app: wallet journal and transactions, closed market orders (**Show closed orders** in **Wallet > Market Orders**), finished contracts with their items, finished industry jobs, everything you mined (**Industry > Mining**), every change in your loyalty points (**LP History...** in the LP Store tab), and your whole asset list as it was at the end of each month (**Show** at the bottom of **Values > Assets**).

**Options → Settings...** can copy every automatic backup to a second folder, such as a cloud-synced one. **Options → Backup Data...** and **Restore Data...** create or restore a backup by hand.

Isolated Tech logs in through the official EVE SSO (OAuth 2.0 with PKCE), so it never sees your password. Login tokens are encrypted: on Windows with DPAPI, so only your Windows account can read them; on Linux with a key kept in your desktop keyring.

## Privacy

Isolated Tech has no telemetry and sends nothing to its developer. It only connects to:

- EVE's official login and API (`login.eveonline.com`, `esi.evetech.net`), for the characters you add and for what EVE shows to everyone, such as prices and who holds each system;
- Fuzzwork (`www.fuzzwork.co.uk`, `market.fuzzwork.co.uk`), for market prices and EVE's static data;
- Adam4EVE (`static.adam4eve.eu`), only when EVE doesn't say where one of your places is, for its public list of player structures. The whole list is downloaded, so Adam4EVE doesn't learn which places are yours;
- EvE-Scout (`api.eve-scout.com`), only while **Thera and Turnur** is ticked in the **Map** tab, or **Thera** or **Turnur** for its routes, for the list of their wormholes. EvE-Scout doesn't learn where you are or where you are going;
- Janice (`janice.e-351.com`), only if you choose it as your price provider;
- `images.evetech.net`, for the pictures of the items, stations, characters, agents, corporations, alliances and factions you see in the app;
- GitHub (`api.github.com`, `github.com`), to check for and download updates. You can turn the automatic check off in **Options → Settings...**.

A character's location and ship are read every 10 seconds while you track Abyss runs for it in the **Abyss** tab. If you tick **My characters** in the **Map** tab, or leave **Your other characters** on in the settings of its overlay, where your characters are is also read once a minute while the map or its overlay is open, and the character you choose under **Follow:** there is read every 5 seconds. At any other time Isolated Tech doesn't ask. It saves the runs it detects (start, length and ship), not where the character has been. While tracking runs, it also checks the clipboard every second, so that a cargo list you copy in EVE counts as the cargo before or after a run. Anything that isn't a list of EVE items is ignored and never saved.

While the overlay of the map is on, Isolated Tech hears its shortcuts (**Alt+M** and **Alt+Shift+M**, or the ones you choose) even when another program is in front, and no other keys. If you show the overlay only while EVE is in front, it also looks at the title of the window in front twice a second, without saving it.

The only thing Isolated Tech changes in the game is the route of your autopilot, and only when you set it from the **Map** tab.

Your corporation's wallets, journal, transactions, assets, market orders, contracts, industry jobs and blueprints are only read for the characters you add with **Also read the corporation** in **File → Characters...**, and only as far as their corporation roles allow (Director for the assets and blueprints, Accountant or Junior Accountant for the wallets, Accountant or Trader for the market orders, Factory Manager for the industry jobs; the contracts need no role).

The aggro voice in the **Abyss** tab reads your characters' Gamelogs on this computer and speaks with your system's voice (Windows' own voice, or speech-dispatcher or espeak-ng on Linux) when NPCs start shooting at one of your characters. It only plays a sound; it never sends anything or acts in the game for you.

## Uninstalling

1. Close Isolated Tech.
2. Delete the folder you unzipped it into. Isolated Tech doesn't install anything else and doesn't change system settings.
3. To remove your data too, delete `%USERPROFILE%\.evefarm` (`~/.evefarm` on Linux). This also deletes the automatic backups, so copy any you want to keep first. On Linux, also delete **Isolated Tech login key** from your keyring (for example in Passwords and Keys or KWallet Manager); it is called **EVE Farm login key** if you added your first character before version 1.1.0.
4. If you used **Copy EVE Settings...**, the EVE files it replaced are kept in a `.evefarm-backups` folder inside EVE's settings folder (`%LOCALAPPDATA%\CCP\EVE\..._tranquility` on Windows, `drive_c/users/<user>/AppData/Local/CCP/EVE/..._tranquility` in EVE's Proton or Wine folder on Linux, where it is a hidden folder). Delete it when you no longer need them.

## Building from source

You need JDK 25.

- `mvnw.cmd verify` (Windows) or `./mvnw verify` (Linux) builds the app and runs the tests.
- `packaging\build-exe.cmd` creates `IsolatedTech.exe` and the release zip in `packaging\dist`.
- `sh packaging/linux/package.sh <version>`, on Linux after `./mvnw verify`, creates the Linux app and its `.tar.gz` in `dist`.

## Examples:
<img width="1491" height="986" alt="Values" src="https://github.com/user-attachments/assets/c77adace-76bc-46c6-96aa-fb21ad5d79fb" />
<img width="1491" height="986" alt="LP Store" src="https://github.com/user-attachments/assets/a7412728-e5b3-42ec-b572-ee0cb52dfdb2" />
<img width="1568" height="1198" alt="image" src="https://github.com/user-attachments/assets/7eee625d-a803-4b81-87de-bc8f7ae26272" />
<img width="1568" height="1198" alt="image" src="https://github.com/user-attachments/assets/75989c67-d7fb-458d-a7b0-e4cb6e771455" />
<img width="1488" height="981" alt="NPC Hunt" src="https://github.com/user-attachments/assets/2bdd4d0f-3410-4b67-b39a-7e0005c89267" />
<img width="1780" height="884" alt="image" src="https://github.com/user-attachments/assets/3b492a16-e08c-44ac-a07c-7388e85da428" />


## License

Isolated Tech's own code is released under the [MIT License](LICENSE). The license doesn't cover EVE Online's names, images or game data, which belong to their owners (see Trademarks below).

The icons are from Font Awesome Free by Fonticons, Inc., under the Creative Commons Attribution 4.0 License. See [fontawesome.com/license/free](https://fontawesome.com/license/free) ([copy](src/main/resources/icons/fontawesome/LICENSE.txt)).

The New Eden theme uses icons of the EVE Online client, which belong to CCP hf., and a changed copy of the font Saira Semi Condensed by the Saira Project Authors, under the SIL Open Font License 1.1. See the [notice about the icons](src/main/resources/icons/eve/NOTICE.txt) and the [license of the font](src/main/resources/fonts/OFL.txt).

## Trademarks

© 2014 CCP hf. All rights reserved. "EVE", "EVE Online", "CCP", and all related logos and images are trademarks or registered trademarks of CCP hf.

Isolated Tech is an independent, fan-made application that uses the official EVE Online APIs under the EVE Developer License Agreement. It is not made, endorsed or supported by Fenris Creations (formerly CCP Games), is not affiliated with it in any way, and Fenris Creations is not responsible for its content or functioning.

# Factory Blueprints

A Fabric mod for people who play FactoryMC. Drop a blueprint file into the game, pick a spot, and see-through machines show you what goes where. The mod checks every block while you build and tells you when something is wrong.

It only runs on your side. The server does not need it.

**[Download it here](https://benjisys.github.io)**, every version on one page.

![Building with a blueprint](docs/building.png)

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) and put [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
2. Open the [download page](https://benjisys.github.io) and click your Minecraft version. You need **one** file.
3. Put it in your `mods` folder. Delete the older Factory Blueprints file if there is one.

Works on 1.21.4 to 1.21.11, 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4 and 26.4.1.

## Your first blueprint

1. Make or open a blueprint in Factory Studio on the [Zenukiz Industries](https://zenukiz.github.io/) fan site, or use the factory builder of the [FactoryMC wiki](https://factorymc-wiki.netlify.app/#factory), and export it as a `.json` file.
2. Join FactoryMC and accept its resource pack. The mod needs the pack to know what the machines look like.
3. Press **F7** and drag the `.json` file onto the game window.
4. Click **Place**, look at the ground where the corner should be, turn it with **F9**, and press **F8**.
5. Build what you see.

![Left side built, right side still see-through](docs/half-built.png)

![The F7 menu](docs/menu.png)

| Key | What it does |
| --- | --- |
| F7 | Open the menu |
| F8 | Place the blueprint here |
| F9 | Turn it |
| F10 | Hide or show everything |
| K | Shopping list on or off |
| Up / Down | Show one floor of a tower at a time |

Change any key with the cogwheel at the top right of the F7 menu, or in Controls.

## What the colours mean

These are the normal colours. You can change them, see **Settings** below.

- **See-through machine with a baby blue edge and an arrow:** still has to be placed. When it stands right, the edge and the arrow go away. Take it away and they come back.
- **Purple box:** a wrong block is standing there.
- **Red box:** right machine, wrong direction. Or it is one of the last ones you still need.
- **Blue arrow:** the mod can not see this setting (recipes, splitter directions and the front of a few machines), so check it yourself.

## The extras

- **Settings.** Click the cogwheel at the top right of the F7 menu. Pick every colour on a colour wheel or type its hex code, turn the glowing last ones on or off, set when they start, turn on easy place, and change the keys.

  ![Picking a colour on the wheel](docs/colour.png)

- **Shopping list.** What you need, what it costs and what you already carry. Click **Float** to keep it on your screen, and press **K** to turn it off and on. It works before you place anything.

  In **Settings → Building**, two switches start on, even if you used an older version:

  - **Show list when placing** opens the list if anything is missing. Moving or turning a blueprint leaves its list alone.
  - **Hide list when you have everything** closes it about a second after you get the last item. It stays closed if you lose an item. Open a complete list yourself and it stays open.

  Each placement remembers its list when you leave. Removing the placement closes its list. The count includes what you built and what you carry, not chests or hidden types. It uses matching conveyors first, then spare conveyors, fastest first.

  ![Shopping list with prices](docs/shopping-list.png)

- **Hide.** In the list of a placed blueprint, click **Hide** next to an item you do not want to see. Click it again to show it, or **Show all** for everything.
- **Last ones.** When only a few machines are left they glow through walls, with the distance to each one.

  ![The last machines glow red, with a list in the corner](docs/show-last.png)

- **Easy place.** Right click a see-through machine and the mod takes it from your inventory and places it. One click, one block. Any conveyor will do for a conveyor, and the fastest one you carry goes first. This is off until you turn it on in the settings. It is the only part that does something on the server for you, so check the server's rules before you use it.
- **Towers.** Blueprints with more floors get a layer of glass under each floor to stand on. Use **Up** and **Down** to see just one floor and its glass. Large towers draw nearby machines in full and limit the distance of the rest.

  ![A tower blueprint with four floors](docs/tower.png)


## Something wrong, or an idea?

Press **F7**, click **Bug / feature** at the bottom right, write it down and click **Send**. You can also open an [issue](https://github.com/BenjiSyS/factory-blueprints/issues).

## What the mod sends

- When you join a world it asks GitHub if there is a newer version. Once an hour at most. It never downloads or installs anything.
- When you click **Send** on a report, it sends your text, whether it is a bug or an idea, your player name and the mod version. The time is added when it arrives. **What you write is public:** it goes on a page that everybody with the link can read. Your player name is shown with it, your IP address is not. When you have sent a report, the mod asks that page each time you join whether it is done.

That is all.

## Good to know

- This is a fan project. It is not made by FactoryMC or Mojang.
- Prices are for base machines and can be out of date after a server update.
- Machine levels in a blueprint are ignored. Any level you place counts as right.

---

# For developers

One source for 15 Minecraft versions, with [Stonecutter](https://stonecutter.kikugie.dev/). Comments like `//? if >=26.1 {` switch code per version.

**Build.** You need JDK 25. `./gradlew collect` puts all jars in `jars/`.

**Where things are**

| File | Job |
| --- | --- |
| `BlueprintMod` | Start, keys, what happens each tick |
| `Blueprint` | Reads a Factory Studio file |
| `PackMap` | Finds out which block state is which machine, from the server's resource pack |
| `Big` | The four machines that cover more than one block |
| `Overlay` | Compares the world with the blueprint |
| `Ghosts`, `Marker` | Draw the machines, boxes and arrows |
| `EasyPlace` | Easy place: normal slot, inventory and place actions |
| `SteelScreen` | The window all screens share |
| `Online` | Update check and reports, the only code that uses the internet |
| `server/` | The first version of the program that takes the reports |

**Test.** `tools/test.sh 26.3` plays the mod in a real client on a hidden desktop (Windows, Git Bash, Python with pywin32). `tools/test-all.sh` does every version. The tests need the FactoryMC resource pack and a few blueprint files. They are not in this repo: the pack belongs to FactoryMC. Point `FACTORYMC_FILES` at a folder that has `tools/server-pack.zip` and the `.json` files named in `BlueprintTest`. `BLUEPRINT_PART=size` checks `warp-core-129-full.json` and `warp-core-10-floors.json`, `BLUEPRINT_PART=settings` tests only the settings, `BLUEPRINT_PART=online` the update message and the reports, `BLUEPRINT_PART=wiki` the files of the wiki.

**Things that took a while to find out**

- A slow server first shows the plain block and the machine later. A new block gets 1.5 seconds before it counts as wrong, the plain block of the right machine gets 60.
- Machines in the pack face south at `y=0`.
- Particle Collider, Quantum Printer, Time Forge and Reality Engine have no block state in the pack, only an item model. A file names just their front block, the rest goes backwards from there. The mod draws the item model over the whole footprint and looks only at the front block.
- Do not start three test clients at once, one of them can hang.

**The report program.** `server/` listens on `127.0.0.1` only and appends to one text file. This is the first version. The one that runs now also shows the reports on a public page and is not in this repository. It checks every field, limits the size and allows 5 reports an hour per sender and 60 in total. The sender's address is only used for that count, in memory. `cargo test` runs its tests, `blueprint-reports.service` is the locked-down systemd service. Player names in reports are what the sender says, nothing proves them.

**Download page.** It lives in its own repository, [benjisys.github.io](https://github.com/BenjiSyS/benjisys.github.io). `tools/release.sh` rebuilds it after every release.

**Release.** Raise `mod.version`, write the changes in `CHANGELOG.md`, run `tools/test-all.sh`, commit, run `tools/release.sh`.

## Licence

[MIT](LICENSE). The window textures come from Kenney's [UI Pack - Pixel Adventure](https://kenney.nl/assets/ui-pack-pixel-adventure), the cogwheel from [Game Icons](https://kenney.nl/assets/game-icons) (both CC0).

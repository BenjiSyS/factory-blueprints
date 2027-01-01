# Factory Blueprints

A Fabric mod for people who play FactoryMC. Drop a blueprint file into the game, pick a spot, and see-through machines show you what goes where. The mod checks every block while you build and tells you when something is wrong.

It only runs on your side. The server does not need it.

**[Download it here](https://benjisys.github.io/factory-blueprints/)**, every version on one page.

![Building with a blueprint](docs/building.png)

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) and put [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
2. Open the [download page](https://benjisys.github.io/factory-blueprints/) and click your Minecraft version. You need **one** file.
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
| Up / Down | Show one floor of a tower at a time |

All keys can be changed in Controls.

## What the colours mean

- **See-through machine with a baby blue edge and an arrow:** still has to be placed. When it stands right, the edge and the arrow go away. Take it away and they come back.
- **Purple box:** a wrong block is standing there.
- **Red box:** right machine, wrong direction. Or it is one of the last ones you still need.
- **Blue arrow:** the mod can not see this setting (recipes, splitter directions and the front of a few machines), so check it yourself.

## The extras

- **Shopping list.** What you need, what it costs and what you already carry. Click **Float** to keep it on your screen. It works before you place anything.

  ![Shopping list with prices](docs/shopping-list.png)

- **Show only.** In the list of a placed blueprint, click **Show only** next to one or more items. Everything else is hidden until you click **Show all**.
- **Show last.** When only a few machines are left they glow through walls, with the distance to each one.

  ![The last machines glow red, with a list in the corner](docs/show-last.png)

- **Easy place.** Right click a see-through machine and the mod takes it from your inventory and places it. One click, one block. Any conveyor will do for a conveyor, and the fastest one you carry goes first. This is off until you turn it on in the menu. It is the only part that does something on the server for you, so check the server's rules before you use it.
- **Towers.** Blueprints with more floors get a layer of glass under each floor to stand on.

  ![A tower blueprint with four floors](docs/tower.png)


## Something wrong, or an idea?

Press **F7**, click **Bug / feature** at the bottom right, write it down and click **Send**. You can also open an [issue](https://github.com/BenjiSyS/factory-blueprints/issues).

## What the mod sends

- When you join a world it asks GitHub if there is a newer version. Once an hour at most. It never downloads or installs anything.
- When you click **Send** on a report, it sends your text, whether it is a bug or an idea, your player name and the mod version. The time is added when it arrives. **What you write is public:** everybody can read it at https://blueprints.benjiserver.com. Your player name is shown with it, your IP address is not. When you have sent a report, the mod asks that page each time you join whether it is done.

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

**Test.** `tools/test.sh 26.3` plays the mod in a real client on a hidden desktop (Windows, Git Bash, Python with pywin32). `tools/test-all.sh` does every version. The tests need the FactoryMC resource pack and a few blueprint files. They are not in this repo: the pack belongs to FactoryMC. Point `FACTORYMC_FILES` at a folder that has `tools/server-pack.zip` and the `.json` files named in `BlueprintTest`. `BLUEPRINT_PART=online` tests only the update message and the reports, `BLUEPRINT_PART=wiki` the files of the wiki.

**Things that took a while to find out**

- A slow server first shows the plain block and the machine later. A new block gets 1.5 seconds before it counts as wrong, the plain block of the right machine gets 60.
- Machines in the pack face south at `y=0`.
- Particle Collider, Quantum Printer, Time Forge and Reality Engine have no block state in the pack, only an item model. A file names just their front block, the rest goes backwards from there. The mod draws the item model over the whole footprint and looks only at the front block.
- Do not start three test clients at once, one of them can hang.

**The report program.** `server/` listens on `127.0.0.1` only and appends to one text file. This is the first version. The one that runs now also shows the reports on a public page and is not in this repository. It checks every field, limits the size and allows 5 reports an hour per sender and 60 in total. The sender's address is only used for that count, in memory. `cargo test` runs its tests, `blueprint-reports.service` is the locked-down systemd service. Player names in reports are what the sender says, nothing proves them.

**Download page.** `site/build.py` makes it from the releases and `CHANGELOG.md`. `tools/release.sh` starts it on GitHub after every release.

**Release.** Raise `mod.version`, write the changes in `CHANGELOG.md`, run `tools/test-all.sh`, commit, run `tools/release.sh`.

## Licence

[MIT](LICENSE). The window textures come from Kenney's [UI Pack - Pixel Adventure](https://kenney.nl/assets/ui-pack-pixel-adventure) (CC0).

# Changelog

## 1.6.0 - Your colours, keys and lists

**New**
- **Settings in F7.** Click the cogwheel to change colours with the wheel or a hex code. Choose when the last machines light up, change their colour or turn the highlight off.
- **K switches the shopping list on and off.** Change it and every other blueprint key in Settings.
- **Show list when placing** and **Hide list when you have everything** start on for everyone. Each blueprint opens its own list if needed and closes it a second after you get the last item. A closed list stays closed. You can turn either switch off under Building.

**Better**
- **Hide** a machine type from the blueprint and shopping list. The list skips hidden types when it counts what you carry.
- **Large towers** draw faster in preview and after placement. Nearby machines keep their detail. Pick one floor to see just that floor.

## 1.5.4 - Right colours after joining

**Fixed**
- **Machines and arrows no longer get wrong colours and textures when you join the server.** The mod drew the blueprint while the server's pack was still loading and kept using the old textures afterwards.

## 1.5.3 - Hear when your report is done

**New**
- **A message when your report is done.** Send a bug or an idea with the **Bug / feature** button. When it is fixed or turned down, the chat tells you the next time you join a world or server.

**Better**
- **The report window says that reports are public.** Your player name and the mod version are shown with them.

## 1.5.2 - Files from the FactoryMC wiki

**New**
- **A baby blue edge around every machine you still have to place.** It follows the real shape of the machine, not a box around it.
- **No arrow over a machine that stands right.** Take the machine away and the arrow comes back. The blue arrow stays on the few machines where the mod can not see the direction.
- **Blueprints from the [FactoryMC wiki](https://factorymc-wiki.netlify.app/#factory) work completely.** Draw your factory there, export the `.json` file and drop it on the F7 menu like any other.
- **Particle Collider, Quantum Printer, Time Forge and Reality Engine look like themselves.** They were a yellow glass block. Now you see the real machine in its real size, turned the right way, and the mod knows which ground it covers. It no longer says something is in the way there. Easy place leaves these four to you.
- **Right click "Last at: % left" to go down.** Left click still goes up.

**Better**
- **Very large blueprints no longer slow the game down.** A whole plot of 129 by 129 with 14,670 machines took 177 ms per game tick when you stood in the middle of it. Now it takes the normal 50 ms. Machines far away are drawn simpler and only the near ones have the blue edge. Small blueprints look the same as before.

## 1.5.1 - Show only what you are building

**New**
- **Show only the items you pick.** Open the list of a placed blueprint and click **Show only** next to an item. Everything else disappears until you click **Show all**. Pick more than one if you like. Every blueprint remembers its own choice, and easy place leaves hidden machines alone.

**Better**
- **Pick a floor with Up or Down and you see only that floor.** The other floors used to stay as faint shapes, right in front of what you were building.
- **Easy place takes any conveyor.** It uses the fastest one you carry, even when the blueprint asks for another one. The shopping list counts them too. A slower conveyor no longer counts as a wrong block. Look at it and the mod tells you it is slower than planned.

**Fixed**
- **Easy place could get stuck on one machine**, like the Amethyst Generator, and keep asking you to face the wrong way. The mod tried to learn directions from what you placed, and turning a machine by hand taught it nonsense. It no longer guesses.

## 1.5.0 - Tell me what is broken

The first public version. The whole source is on GitHub now.

**New**
- **Bug / feature button.** Press F7, look at the bottom right. Write what broke or what you wish the mod could do, click Send, and it lands on my desk. If sending fails your text stays, so you never type it twice.
- **Update message.** Join a server and the chat tells you when a newer version is out, with a link and the name of the file you need. It downloads nothing by itself.
- **The shopping list works without a placed blueprint.** Float the list first, go shopping, build later. It also stays when you remove the blueprint.

**Better**
- **The big glass boxes around mistakes are gone.** You get a thin frame that fits the machine, and you can see what is inside it.
- **Frames disappear the moment you fix something.** Before, a purple box could stay for up to a minute while the server was slow.
- F10 hides the drawings but keeps your lists on screen.

**From before the public release:** easy place, show last, towers with floors, the shopping list and support from 1.21.4 to 26.4.1.

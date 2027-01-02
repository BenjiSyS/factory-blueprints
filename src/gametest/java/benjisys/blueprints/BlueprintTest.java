package benjisys.blueprints;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Plays the whole job in a real client with the server's own resource pack. */
public final class BlueprintTest implements FabricClientGameTest {
    private static final Path FILES = Path.of(java.util.Objects.requireNonNull(System.getenv("FACTORYMC_FILES"), "FACTORYMC_FILES: the folder with the blueprints and tools/server-pack.zip"));
    private final BlueprintMod mod = FabricLoader.getInstance().getEntrypointContainers("client", ClientModInitializer.class).stream()
            .map(c -> c.getEntrypoint()).filter(BlueprintMod.class::isInstance).map(BlueprintMod.class::cast).findFirst().orElseThrow();
    private ClientGameTestContext game;

    @Override
    public void runTest(ClientGameTestContext context) {
        game = context;
        game.runOnClient(mc -> {
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0);
            try {
            java.nio.file.Files.createDirectories(mc.getResourcePackDirectory());
            java.nio.file.Files.copy(FILES.resolve("tools/server-pack.zip"), mc.getResourcePackDirectory().resolve("server-pack.zip"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) { throw new AssertionError(e); }
            mc.getResourcePackRepository().reload();
            java.util.List<String> packs = new java.util.ArrayList<>(mc.getResourcePackRepository().getSelectedIds());
            packs.add("file/server-pack.zip");
            mc.getResourcePackRepository().setSelected(packs);
            is("pack selected", mc.getResourcePackRepository().getSelectedIds().contains("file/server-pack.zip"));
        });
        java.util.concurrent.CompletableFuture<Void> loaded = game.computeOnClient(mc -> mc.reloadResourcePacks());
        game.waitFor(mc -> loaded.isDone(), 2400);
        game.waitTicks(40);
        TestWorldSave save;
        try (TestSingleplayerContext world = game.worldBuilder().create()) {
            save = world.getWorldSave();
            game.waitTicks(40);
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("tp @a 0.5 -58 0.5 0 60");
            game.waitTicks(20);
            if ("online".equals(System.getenv("BLUEPRINT_PART"))) { online(); return; }
            if ("floors".equals(System.getenv("BLUEPRINT_PART"))) { floors(world); return; }
            if ("wiki".equals(System.getenv("BLUEPRINT_PART"))) { wiki(world); return; }
            if ("size".equals(System.getenv("BLUEPRINT_PART"))) { size(world); return; }
            if ("packs".equals(System.getenv("BLUEPRINT_PART"))) { packs(world); return; }
            if ("settings".equals(System.getenv("BLUEPRINT_PART"))) { settings(world); return; }
            if ("click".equals(System.getenv("BLUEPRINT_PART"))) {
                game.runOnClient(mc -> mod.addFiles(List.of(FILES.resolve("compact-warp-core.json"))));
                easyPlace(world);
                lastOnes(world);
                boxes(world);
                return;
            }
            packs(world);
            online();
            press("f7");
            game.waitForScreen(MenuScreen.class);
            for (Saved.Placement p : List.copyOf(mod.saved.placements)) game.runOnClient(mc -> mod.remove(p));
            game.runOnClient(mc -> screen(mc).onFilesDrop(List.of(FILES.resolve("jetpack-8-lines-mk1.json"), FILES.resolve("compact-warp-core-mk1.json"), FILES.resolve("tools/D.json"))));
            game.waitTicks(3);
            is("the bad file was refused, two good ones added", mod.files().size() == 2);
            game.takeScreenshot("1-menu");
            game.runOnClient(mc -> { screen(mc).onClose(); mod.startPlacing("compact-warp-core-mk1.json", 0); });
            game.waitTicks(10);
            is("preview has entities", ours() > 60);
            world.getServer().runCommand("tp @a 4.5 -50 -7 0 45");
            game.waitTicks(10);
            game.takeScreenshot("2-preview");
            press("f9");
            game.waitTicks(10);
            game.takeScreenshot("3-preview-turned");
            press("f9"); press("f9"); press("f9");
            world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
            game.waitTicks(10);
            press("f8");
            game.waitTicks(20);
            is("one blueprint placed", here().size() == 1);
            Saved.Placement p = here().get(0);
            world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 9) + " " + (p.z - 5) + " 0 58");
            game.waitTicks(20);
            game.takeScreenshot("4-placed-empty");

            // walking around must not redraw anything
            java.util.Set<Integer> before = arrows();
            for (int i = 0; i < 12; i++) {
                world.getServer().runCommand("tp @a " + (p.x + i) + " " + (p.y + 1.5) + " " + (p.z - 3 + i) + " 0 20");
                game.waitTicks(6);
                is("same arrows after walking, step " + i, arrows().containsAll(before));
            }
            for (Blueprint.Cell c : print(p).cells()) if (c.name() != null && c.x() >= 4) put(world, at(p, c.x(), c.z(), 0), c, c.dir());
            world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 4) + " " + (p.z - 4) + " 0 40");
            game.waitTicks(15);
            game.takeScreenshot("4b-half-built");
            world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 0.5) + " " + (p.z - 1.5) + " 0 10");
            game.waitTicks(15);
            game.takeScreenshot("4c-half-built-close");
            clean(world, p, 0);
            for (int turn = 0; turn < 4; turn++) {
                int t = turn;
                fill(world, p, 0, t);
                game.waitTicks(15);
                Map<Overlay.Status, Integer> n = totals(p);
                System.out.println("BLUEPRINT turn " + turn + " built right: " + n);
                if (n.containsKey(Overlay.Status.MISSING)) for (Blueprint.Cell c : print(p).cells()) if (c.name() != null) {
                    BlockPos b = at(p, c.x(), c.z(), t);
                    if (game.computeOnClient(mc -> mc.level.getBlockState(b).isAir())) System.out.println("BLUEPRINT air at " + b + " " + c.name());
                }
                is("all built right, turn " + turn, n.getOrDefault(Overlay.Status.MISSING, 0) == 0 && !n.containsKey(Overlay.Status.WRONG_DIRECTION) && !n.containsKey(Overlay.Status.IN_THE_WAY));
                if (turn == 0) game.takeScreenshot("5-built-right");
                if (turn == 1) game.takeScreenshot("5b-built-right-turned");
                fill(world, p, 1, t);
                game.waitTicks(40);
                n = totals(p);
                System.out.println("BLUEPRINT turn " + turn + " built a quarter wrong: " + n);
                is("quarter wrong is red, turn " + turn, !n.containsKey(Overlay.Status.RIGHT) || n.get(Overlay.Status.RIGHT) == 1);
                if (turn == 0) game.takeScreenshot("6-all-wrong-direction");
                clean(world, p, t);
                game.runOnClient(mc -> mod.turn(p));
                game.waitTicks(10);
            }
            // half built, with every kind of mistake
            fill(world, p, 0, 0);
            game.waitTicks(10);
            block(p, 0, 0, "stone");
            block(p, 4, 8, "oak_planks");
            block(p, 4, 0, "air");
            block(p, 5, 0, "air");
            place(world, p, 7, 4, 1);
            place(world, p, 5, 4, 2);
            game.waitTicks(40);
            Map<Overlay.Status, Integer> n = totals(p);
            System.out.println("BLUEPRINT mistakes: " + n);
            is("2 missing, 2 turned, 2 in the way", n.get(Overlay.Status.MISSING) == 2 && n.get(Overlay.Status.WRONG_DIRECTION) == 2 && n.get(Overlay.Status.IN_THE_WAY) == 2);
            world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 9) + " " + (p.z - 5) + " 0 58");
            game.waitTicks(10);
            game.takeScreenshot("7-mistakes");
            world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 5.5) + " " + (p.z + 3.4) + " 0 90");
            game.waitTicks(10);
            game.takeScreenshot("7b-from-above");
            world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 2.2) + " " + (p.z - 2.5) + " 0 25");
            game.waitTicks(15);
            game.takeScreenshot("8-mistakes-close");
            press("f7");
            game.waitForScreen(MenuScreen.class);
            is("the menu counts what is built", ShoppingList.lines(print(p), mod.overlays.get(p), Map.of()).stream().mapToInt(ShoppingList.Line::placed).sum() == 61);
            game.takeScreenshot("9-menu-placed");
            game.runOnClient(mc -> mod.showList(screen(mc), p.file, p));
            game.waitTicks(3);
            game.takeScreenshot("10-shopping-list-placed");
            game.runOnClient(mc -> mc.setScreenAndShow(null));
            game.runOnClient(mc -> mod.showList(new MenuScreen(mod), "jetpack-8-lines-mk1.json", null));
            game.waitTicks(3);
            game.takeScreenshot("11-shopping-list-file");
            game.runOnClient(mc -> mc.setScreenAndShow(null));
            press("f10");
            game.waitTicks(10);
            is("hidden leaves nothing", ours() == 0);
            press("f10");
            game.waitTicks(10);
        }
        try (TestSingleplayerContext world = save.open()) {
            game.waitTicks(60);
            is("still there after leaving and coming back", here().size() == 1 && ours() > 50);
            Saved.Placement last = here().get(0);
            is("finished list stayed closed on rejoin", !last.floating && game.computeOnClient(mc -> mod.floating.todo() == null));
            game.runOnClient(mc -> mod.remove(last));
            game.waitTicks(10);
            is("removed leaves nothing", here().isEmpty() && ours() == 0);

            // levels: the file asks for up to Mk8 and Mk3 is built: only base machines are listed and all of it counts
            game.runOnClient(mc -> mod.addFiles(List.of(FILES.resolve("compact-warp-core.json"), FILES.resolve("warp-core-4-rows.json"))));
            game.runOnClient(mc -> mod.startPlacing("compact-warp-core.json", 0));
            game.waitTicks(10);
            press("f8");
            game.waitTicks(10);
            Saved.Placement lv = here().get(0);
            for (Blueprint.Cell c : print(lv).cells()) if (c.name() != null) put(world, at(lv, c.x(), c.z(), 0), new Blueprint.Cell(c.x(), c.z(), 0, c.name(), c.dir(), c.dir2(), c.recipe(), 3), c.dir());
            game.waitTicks(15);
            int[] low = game.computeOnClient(mc -> { var l = ShoppingList.lines(print(lv), mod.overlays.get(lv), Map.of()); return new int[] {l.stream().mapToInt(ShoppingList.Line::low).sum(), l.stream().mapToInt(ShoppingList.Line::left).sum(), (int) (l.stream().mapToDouble(ShoppingList.Line::rest).sum() / 1e9)}; });
            System.out.println("BLUEPRINT levels: to upgrade " + low[0] + ", to buy " + low[1] + ", money left " + low[2] + "B");
            is("nothing to upgrade or buy", low[0] == 0 && low[1] == 0 && low[2] == 0);
            is("no level in any name", game.computeOnClient(mc -> ShoppingList.lines(print(lv), null, Map.of()).stream().noneMatch(l -> l.name().contains("Mk")) && Math.abs(ShoppingList.lines(print(lv), null, Map.of()).stream().mapToDouble(l -> l.price() * l.need()).sum() / 1e9 - 153.26) < 0.1));
            is("a low level is not red", !totals(lv).containsKey(Overlay.Status.WRONG_DIRECTION) && !totals(lv).containsKey(Overlay.Status.IN_THE_WAY));
            world.getServer().runCommand("tp @a " + (lv.x + 4.5) + " " + (lv.y + 2.2) + " " + (lv.z - 2.5) + " 0 25");
            game.waitTicks(10);
            game.takeScreenshot("12-levels");
            game.runOnClient(mc -> mod.showList(new MenuScreen(mod), lv.file, lv));
            game.waitTicks(3);
            game.takeScreenshot("13-levels-list");
            game.runOnClient(mc -> mc.setScreenAndShow(null));
            clean(world, lv, 0);
            game.runOnClient(mc -> mod.remove(lv));

            // the floating list and the inventory
            game.runOnClient(mc -> mod.setFloat("compact-warp-core.json", null));
            game.waitTicks(12);
            int all = need();
            is("floating list shows all 64", all == 64);
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("clear @a");
            give(world, "gen_star", "sea_lantern", 1);
            give(world, "cutter_4", "stonecutter", 1);
            give(world, "cutter_1", "stonecutter", 1);
            give(world, "crusher_8", "grindstone", 1);
            game.waitTicks(25);
            System.out.println("BLUEPRINT floating: " + game.computeOnClient(mc -> mod.floating.todo().stream().map(l -> l.name() + " left " + l.left() + " up " + l.low()).toList()));
            is("star generator is gone from the list", game.computeOnClient(mc -> mod.floating.todo().stream().noneMatch(l -> l.name().equals("Star Generator")) && mod.floating.todo().stream().anyMatch(l -> l.name().equals("Crusher") && l.left() == 7)));
            is("a Mk4 and a Mk1 cutter both count", game.computeOnClient(mc -> mod.floating.todo().stream().anyMatch(l -> l.name().equals("Gem Cutter") && l.left() == 2 && l.low() == 0)));
            is("four fewer to buy", need() == all - 4);
            if ("docs".equals(System.getenv("BLUEPRINT_SHOTS"))) game.waitTicks(205);
            game.takeScreenshot("15-floating");
            game.runOnClient(mc -> mod.showList(new MenuScreen(mod), "compact-warp-core.json", null));
            game.waitTicks(3);
            game.takeScreenshot("16-list-float-button");
            click("Stop float");
            game.waitTicks(12);
            is("button turns it off", game.computeOnClient(mc -> mod.floating.todo() == null));
            click("Float");
            game.waitTicks(12);
            is("button turns it on", need() == all - 4);
            game.runOnClient(mc -> mc.setScreenAndShow(null));
            world.getServer().runCommand("clear @a");
            game.waitTicks(25);
            is("dropping the items brings them back", need() == all);
            game.runOnClient(mc -> mod.startPlacing("compact-warp-core.json", 0));
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
            game.waitTicks(10);
            press("f8");
            game.waitTicks(12);
            Saved.Placement fl = here().get(0);
            is("placing it takes the floating list along", game.computeOnClient(mc -> fl.floating && mod.saved.floating == null));
            for (Blueprint.Cell c : print(fl).cells()) if (c.name() != null && c.x() < 4) put(world, at(fl, c.x(), c.z(), 0), c, c.dir());
            game.waitTicks(25);
            int need = need();
            is("placed blocks leave the list", need < all && need > 0);
            press("f10");
            game.waitTicks(12);
            is("hidden blueprint: the list stays and still counts", ours() == 0 && need() == need);
            press("f10");
            game.waitTicks(12);
            clean(world, fl, 0);
            game.runOnClient(mc -> mod.remove(fl));
            game.waitTicks(12);
            is("removing the blueprint closes its list", game.computeOnClient(mc -> mod.floating.todo() == null));
            game.runOnClient(mc -> mod.setFloat(null, null));
            is("until it is turned off", game.computeOnClient(mc -> mod.floating.todo() == null));

            settings(world);
            easyPlace(world);
            lastOnes(world);
            boxes(world);
            floors(world);
            wiki(world);
            size(world);

            // the big one: how long does drawing and checking take
            world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
            game.waitTicks(10);
            game.runOnClient(mc -> mod.startPlacing("warp-core-4-rows.json", 0));
            game.waitTicks(10);
            press("f8");
            game.waitTicks(20);
            Saved.Placement big = here().get(0);
            world.getServer().runCommand("tp @a " + (big.x + 8.5) + " " + (big.y + 14) + " " + (big.z - 9) + " 0 40");
            game.waitTicks(20);
            game.takeScreenshot("14-big");
            fill(world, big, 0, 0);
            game.waitTicks(15);
            Map<Overlay.Status, Integer> bt = totals(big);
            System.out.println("BLUEPRINT big built right: " + bt);
            is("the big one is recognised completely", bt.getOrDefault(Overlay.Status.RIGHT, 0) + bt.getOrDefault(Overlay.Status.CHECK_DIRECTION, 0) == 380 && !bt.containsKey(Overlay.Status.WRONG_DIRECTION) && !bt.containsKey(Overlay.Status.IN_THE_WAY) && !bt.containsKey(Overlay.Status.MISSING));
            game.takeScreenshot("14b-big-built");
            clean(world, big, 0);
            game.waitTicks(10);
            long[] t = game.computeOnClient(mc -> { Overlay o = mod.overlays.get(big); long a = System.nanoTime(); for (int i = 0; i < 50; i++) o.update(mc.player.getEyePosition()); long b = System.nanoTime(); for (int i = 0; i < 50; i++) ShoppingList.lines(o.print, o, Map.of()); return new long[] {(b - a) / 50000, (System.nanoTime() - b) / 50000}; });
            System.out.println("BLUEPRINT big: check " + t[0] + " us, list " + t[1] + " us, draw " + Ghosts.lastMicros + " us, edges " + Ghosts.lastEdgeMicros + " us, faces " + Ghosts.lastFaces);
            game.runOnClient(mc -> mod.remove(big));
        }
        System.out.println("BLUEPRINT ALL CHECKS PASSED");
    }

    /** The cogwheel: colours, keys and the key for the list. */
    private void settings(TestSingleplayerContext world) {
        game.runOnClient(mc -> { mod.addFiles(List.of(FILES.resolve("compact-warp-core.json"))); mod.startPlacing("compact-warp-core.json", 0); });
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.waitTicks(10);
        press("f8");
        game.waitTicks(20);
        Saved.Placement p = here().get(0);
        world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 7) + " " + (p.z - 4) + " 0 50");

        // colours: the wheel, a hex code, nonsense, and back
        press("f7");
        game.waitForScreen(MenuScreen.class);
        click("Settings");
        game.takeScreenshot("s1-settings-look");
        click("Building");
        game.takeScreenshot("s1b-building");
        click("Show list when placing"); click("Hide list when you have everything");
        Saved off = Saved.load(config());
        is("both switches saved", !off.showList && !off.hideList);
        click("Show list when placing"); click("Hide list when you have everything");
        click("Look");
        click("#89CFF0");
        game.takeScreenshot("s2-colour");
        clickAt(game.computeOnClient(mc -> {
            Wheel wheel = child(mc, Wheel.class);
            double scale = mc.getWindow().getGuiScale();
            return new double[] {(wheel.getX() + wheel.getHeight() * 0.95) * scale, (wheel.getY() + wheel.getHeight() / 2.0) * scale};
        }), InputConstants.MOUSE_BUTTON_LEFT);
        int picked = game.computeOnClient(mc -> Tint.MACHINE.now());
        is("the right of the wheel is red: " + Tint.hex(picked), (picked >> 16 & 255) > 200 && (picked >> 8 & 255) < 60 && (picked & 255) < 60);
        is("the box shows it", game.computeOnClient(mc -> child(mc, net.minecraft.client.gui.components.EditBox.class).getValue()).equals(Tint.hex(picked)));
        game.runOnClient(mc -> child(mc, net.minecraft.client.gui.components.EditBox.class).setValue("#ff8800"));
        is("a typed code counts", game.computeOnClient(mc -> Tint.MACHINE.now()) == 0xFF8800);
        game.runOnClient(mc -> child(mc, net.minecraft.client.gui.components.EditBox.class).setValue("#zz"));
        is("nonsense changes nothing", game.computeOnClient(mc -> Tint.MACHINE.now()) == 0xFF8800);
        game.takeScreenshot("s3-colour-nonsense");
        click("Done");
        click("#FFD83D");
        game.runOnClient(mc -> child(mc, net.minecraft.client.gui.components.EditBox.class).setValue("0f0"));
        press("escape");
        game.waitTicks(20);
        is("machines and arrows are drawn in them", game.computeOnClient(mc -> mod.scene().ghosts().stream().allMatch(g -> g.color() == Ghosts.normal()) && mod.scene().marks().stream().anyMatch(m -> (m.color() & 0xFFFFFF) == 0x00FF00)));
        is("saved", game.computeOnClient(mc -> Saved.load(config()).colours).equals(Map.of("MACHINE", "#FF8800", "ARROW", "#00FF00")));
        game.takeScreenshot("s4-settings-own-colours");
        game.runOnClient(mc -> mc.setScreenAndShow(null));
        game.waitTicks(5);
        game.takeScreenshot("s5-world-own-colours");

        // keys: a new one, one that is taken, none, and back
        press("f7");
        game.waitForScreen(MenuScreen.class);
        click("Settings");
        for (String code : new String[] {"#FF8800", "#00FF00"}) { click(code); click("Normal colour"); click("Done"); }
        is("normal colours again", game.computeOnClient(mc -> mod.saved.colours.isEmpty() && Tint.MACHINE.now() == 0x89CFF0 && Tint.ARROW.now() == 0xFFD83D));
        click("Keys");
        game.takeScreenshot("s6-keys-default");
        net.minecraft.client.KeyMapping list = mod.keys.get(4);
        is("default blueprint keys do not conflict", game.computeOnClient(mc -> mod.keys.stream().allMatch(key ->
                key.isDefault() && !key.isUnbound() && java.util.Arrays.stream(mc.options.keyMappings).noneMatch(other -> other != key && other.same(key)))));
        click("K");
        press("escape");
        is("escape keeps the key and the screen", game.computeOnClient(mc -> list.isDefault() && child(mc, Plate.class) != null));
        click("K");
        press("f8");
        game.takeScreenshot("s6-keys-twice");
        is("the same key twice is told", game.computeOnClient(mc -> list.same(mod.keys.get(1))));
        game.runOnClient(mc -> { list.setKey(list.getDefaultKey()); net.minecraft.client.KeyMapping.resetMapping(); });
        click("Look");
        click("Keys");
        click("K");
        press("j");
        game.runOnClient(mc -> mc.setScreenAndShow(null));

        is("placing opens a missing list", game.computeOnClient(mc -> p.floating && mod.saved.showList && mod.saved.hideList));
        game.runOnClient(mc -> mod.setFloat(null, p));
        // the key for the list, on the new key
        press("j");
        game.waitTicks(3);
        is("the list floats", game.computeOnClient(mc -> mod.floating.todo() != null && !mod.saved.listOff));
        press("j");
        game.waitTicks(3);
        is("and is off", game.computeOnClient(mc -> mod.floating.todo() == null && mod.saved.listOff));
        press("k");
        game.waitTicks(3);
        is("the old key does nothing", game.computeOnClient(mc -> mod.saved.listOff));
        press("j");
        game.waitTicks(3);
        is("and back", game.computeOnClient(mc -> mod.floating.todo() != null));
        press("f7");
        game.waitForScreen(MenuScreen.class);
        click("Settings");
        click("J", InputConstants.MOUSE_BUTTON_RIGHT);
        is("right click gives the normal key back", game.computeOnClient(mc -> list.isDefault()));
        click("Look");
        game.runOnClient(mc -> mc.setScreenAndShow(null));

        // somebody who picked "show only" before 1.6.0 still sees only that
        game.runOnClient(mc -> { mod.setFloat(null, p); p.only = new java.util.HashSet<>(java.util.Set.of("Star Generator")); mod.recolor(); });
        game.waitTicks(20);
        is("show only became hide", game.computeOnClient(mc -> p.only == null && !p.hide.isEmpty() && !p.hide.contains("Star Generator") && !mod.scene().ghosts().isEmpty()));
        game.runOnClient(mc -> mod.remove(p));
        game.waitTicks(5);
        lists(world);
        System.out.println("BLUEPRINT settings work");
    }

    private void lists(TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.runOnClient(mc -> mod.startPlacing("compact-warp-core.json", 0));
        game.waitTicks(10);
        press("f8"); game.waitTicks(10);
        Saved.Placement p = here().get(0);
        game.runOnClient(mc -> {
            for (Blueprint.Cell c : mod.overlays.get(p).print.cells()) if (c.name() != null && !c.name().equals("Star Generator")) p.hide.add(c.name());
        });
        game.waitTicks(10);
        is("only the visible kind counts", need() == 1);
        give(world, "gen_star", "sea_lantern", 1);
        game.waitTicks(10);
        is("short completion stays visible", p.floating && need() == 0);
        world.getServer().runCommand("clear @a"); game.waitTicks(30);
        is("no flicker", p.floating && need() == 1);
        give(world, "gen_star", "sea_lantern", 1); game.waitTicks(35);
        is("carried item closes the list", !p.floating && !Saved.load(config()).placements.get(0).floating);
        press("k"); game.waitTicks(35);
        is("manually opened complete list stays", p.floating && need() == 0);
        world.getServer().runCommand("clear @a"); game.waitTicks(12);
        game.runOnClient(mc -> mod.hide(p, "Star Generator")); game.waitTicks(35);
        is("hiding the final kind closes it", !p.floating);
        game.runOnClient(mc -> { mod.hide(p, null); mod.turn(p); }); game.waitTicks(15);
        is("missing again and turning cannot reopen it", !p.floating);
        game.runOnClient(mc -> mod.move(p)); game.waitTicks(10); press("f8"); game.waitTicks(15);
        Saved.Placement moved = here().get(0);
        is("moving keeps it closed", !moved.floating);
        game.runOnClient(mc -> { mod.saved.showList = false; mod.startPlacing(moved.file, 0); });
        game.waitTicks(10); press("f8"); game.waitTicks(12);
        Saved.Placement second = here().get(1);
        is("placing with show off", !second.floating);
        game.runOnClient(mc -> { mod.saved.showList = true; mod.saved.hideList = false; mod.setFloat(moved.file, moved); mod.setFloat(second.file, second); });
        game.waitTicks(10);
        is("both lists", need() == 128);
        game.takeScreenshot("s7-two-lists");
        game.runOnClient(mc -> { for (Blueprint.Cell c : mod.overlays.get(second).print.cells()) if (c.name() != null) second.hide.add(c.name()); });
        game.waitTicks(35);
        is("hide off keeps both lists", second.floating && moved.floating && need() == 64);
        game.runOnClient(mc -> { mod.saved.hideList = true; mod.hide(second, null); }); game.waitTicks(10);
        game.runOnClient(mc -> { for (Blueprint.Cell c : mod.overlays.get(second).print.cells()) if (c.name() != null) second.hide.add(c.name()); });
        game.waitTicks(35);
        is("only the completed list closes", !second.floating && moved.floating);
        game.runOnClient(mc -> {
            var rows = ShoppingList.lines(mod.overlays.get(moved).print, null, Map.of());
            mod.remove(second);
            mod.remove(moved);
            int slot = 0;
            for (var row : rows) mc.player.getInventory().setItem(slot++, mod.pack.icon(row.cell().name(), 1).copyWithCount(row.need()));
            mod.startPlacing(moved.file, 0);
        });
        game.waitTicks(10); press("f8");
        for (int i = 0; i < 15; i++) {
            game.waitTick();
            is("complete on placement never flashes", game.computeOnClient(mc -> mod.floating.todo() == null));
        }
        Saved.Placement complete = here().get(0);
        game.runOnClient(mc -> mc.player.getInventory().clearContent());
        game.waitTicks(15);
        is("losing items cannot reopen it", !complete.pending && !complete.floating);
        game.runOnClient(mc -> mod.remove(complete));
        game.waitTicks(5);
    }

    private static Path config() { return FabricLoader.getInstance().getConfigDir().resolve("factory-blueprints.json"); }

    private static <T> T child(net.minecraft.client.Minecraft mc, Class<T> type) {
        //? if >=26.2 {
        var screen = mc.gui.screen();
        //?} else {
        /*var screen = mc.screen;
        *///?}
        return screen.children().stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    /** Joining the server: its pack comes in while the blueprint is already on the screen. */
    private void packs(TestSingleplayerContext world) {
        game.runOnClient(mc -> { mod.addFiles(List.of(FILES.resolve("compact-warp-core-mk1.json"))); mod.startPlacing("compact-warp-core-mk1.json", 0); });
        game.waitTicks(10);
        press("f8");
        game.waitTicks(20);
        world.getServer().runCommand("tp @a 4.5 -52 -6 0 45");
        for (boolean on : new boolean[] {false, true}) {
            Runnable before = game.computeOnClient(mc -> Ghosts.snapshotForTest());
            java.util.concurrent.CompletableFuture<Void> done = game.computeOnClient(mc -> {
                java.util.List<String> ids = new java.util.ArrayList<>(mc.getResourcePackRepository().getSelectedIds());
                ids.remove("file/server-pack.zip");
                if (on) ids.add("file/server-pack.zip");
                mc.getResourcePackRepository().setSelected(ids);
                return mc.reloadResourcePacks();
            });
            game.waitFor(mc -> done.isDone(), 2400);
            game.waitTicks(60);
            game.takeScreenshot("0-pack-" + (on ? "on" : "off"));
            is("the machines use the textures of now, pack " + on, game.computeOnClient(mc -> Ghosts.upToDate()));
            if (on) {
                game.runOnClient(mc -> {
                    before.run();
                    is("the old atlas has different coordinates", !Ghosts.upToDate());
                });
                game.waitTicks(3);
                is("drawing replaces meshes made during pack loading", game.computeOnClient(mc -> Ghosts.upToDate()));
            }
        }
        for (Saved.Placement p : here()) game.runOnClient(mc -> mod.remove(p));
    }

    /** Right clicks on ghosts with a real mouse button. The server here is a plain one, so machines become their vanilla blocks. */
    private void easyPlace(TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.waitTicks(10);
        game.runOnClient(mc -> mod.startPlacing("compact-warp-core.json", 0));
        game.waitTicks(10);
        press("f8");
        game.waitTicks(12);
        Saved.Placement p = here().get(0);
        Blueprint.Cell c = print(p).cells().stream().filter(q -> q.name() != null && q.z() == 0 && PackMap.type(q.name()).equals("crusher")).findFirst()
                .orElseGet(() -> print(p).cells().stream().filter(q -> q.name() != null && PackMap.type(q.name()).equals("crusher")).findFirst().orElseThrow());
        BlockPos b = at(p, c.x(), c.z(), 0);
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("clear @a");
        aim(world, b, c.dir());
        rightClick();
        is("off: nothing is placed", air(b));

        press("f7");
        game.waitForScreen(MenuScreen.class);
        click("Settings");
        click("Building");
        click("Easy place");
        game.takeScreenshot("17-settings-building");
        game.runOnClient(mc -> mc.setScreenAndShow(null));
        game.waitTicks(3);
        give(world, "gen_star", "sea_lantern", 1);
        game.waitTicks(5);
        is("setting is on", game.computeOnClient(mc -> mod.saved.easyPlace));
        rightClick();
        is("no such machine: nothing is placed", air(b) && holding() != null && holding().type().equals("star"));

        // fill the hotbar so the machine lands in the inventory behind it
        for (int i = 1; i < 9; i++) world.getServer().runCommand("item replace entity @a hotbar." + i + " with stone 1");
        world.getServer().runCommand("item replace entity @a hotbar.3 with air");
        world.getServer().runCommand("item replace entity @a inventory.5 with grindstone[custom_model_data={strings:[\"factorymc:crusher_1\"]}] 2");
        aim(world, b, c.dir() + 1);
        rightClick();
        is("wrong way: nothing is placed", air(b));
        aim(world, b, c.dir());
        game.takeScreenshot("18-before-click");
        rightClick();
        is("placed on the ghost from the inventory", block(b).equals("grindstone"));
        is("it is in the main hand, one used", holding().type().equals("crusher") && game.computeOnClient(mc -> mc.player.getMainHandItem().getCount()) == 1);
        is("the free hotbar slot was used", game.computeOnClient(mc -> selected(mc)) == 3);
        String there = world.getServer().computeOnServer(s -> s.overworld().getBlockState(b).getBlock().getDescriptionId());
        is("the server has it too: " + there, there.contains("grindstone"));
        game.takeScreenshot("19-after-click");

        // from the hotbar, with something else in the hand, and never twice
        world.getServer().runCommand("setblock " + b.getX() + " " + b.getY() + " " + b.getZ() + " air");
        game.runOnClient(mc -> EasyPlace.select(mc.player.getInventory(), 0));
        game.waitTicks(15);
        rightClick();
        is("placed from the hotbar", block(b).equals("grindstone"));
        is("no more left", game.computeOnClient(mc -> mc.player.getInventory().countItem(net.minecraft.world.item.Items.GRINDSTONE)) == 0);

        // out of reach
        world.getServer().runCommand("setblock " + b.getX() + " " + b.getY() + " " + b.getZ() + " air");
        give(world, "crusher_1", "grindstone", 1);
        world.getServer().runCommand("tp @a " + (b.getX() + 0.5) + " " + (b.getY() + 9) + " " + (b.getZ() + 0.5) + " " + c.dir() * 90 + " 90");
        game.waitTicks(2);
        rightClick();
        is("too far: nothing is placed", air(b));

        // every kind in the blueprint, the hotbar full: it comes from the inventory and goes where another machine was
        for (String type : print(p).cells().stream().filter(q -> q.name() != null).map(q -> PackMap.type(q.name())).distinct().toList()) {
            Blueprint.Cell q = print(p).cells().stream().filter(k -> k.name() != null && PackMap.type(k.name()).equals(type)).findFirst().orElseThrow();
            net.minecraft.world.item.ItemStack icon = game.computeOnClient(mc -> mod.pack.icon(q.name(), 1));
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(icon.getItem()).toString(), key = icon.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).strings().get(0);
            BlockPos aimed = at(p, q.x(), q.z(), 0);
            for (int i = 0; i < 9; i++) world.getServer().runCommand("item replace entity @a hotbar." + i + " with stone 1");
            world.getServer().runCommand("item replace entity @a hotbar.6 with paper[custom_model_data={strings:[\"factorymc:gen_void\"]}] 1");
            world.getServer().runCommand("item replace entity @a inventory.20 with " + id + "[custom_model_data={strings:[\"" + key + "\"]}] 1");
            aim(world, aimed, q.dir());
            // another one of the same kind and direction may stand nearer in the same line
            BlockPos to = game.computeOnClient(mc -> {
                EasyPlace.why = "";
                var eye = mc.player.getEyePosition();
                return mod.targets(eye, eye.add(mc.player.getViewVector(1).scale(4.5)), null).stream().filter(t -> t.type().equals(type) && (t.dir() < 0 || t.dir() == q.dir())).findFirst().orElseThrow().at();
            });
            rightClick();
            if (air(to)) System.out.println("BLUEPRINT not placed: " + game.computeOnClient(mc -> EasyPlace.why));
            System.out.println("BLUEPRINT easy place " + type + " as " + id + ": " + block(to));
            if (icon.getItem() instanceof net.minecraft.world.item.BlockItem) is(type + " is placed from the inventory", !air(to));
            is(type + " used the machine's slot", game.computeOnClient(mc -> selected(mc)) == 6);
            world.getServer().runCommand("setblock " + to.getX() + " " + to.getY() + " " + to.getZ() + " air");
            game.waitTicks(3);
        }
        // two ghosts in one line: the nearer one, or the one you took in the hand yourself
        world.getServer().runCommand("clear @a");
        int[] nx = {0, -1, 0, 1}, nz = {1, 0, -1, 0};
        List<Blueprint.Cell> all = print(p).cells().stream().filter(k -> k.name() != null).toList();
        java.util.function.Function<Blueprint.Cell, Blueprint.Cell> before = k -> all.stream().filter(n -> n.x() == k.x() + nx[k.dir() & 3] && n.z() == k.z() + nz[k.dir() & 3]
                && n.dir() == k.dir() && !PackMap.type(n.name()).equals(PackMap.type(k.name())) && !PackMap.BELTS.contains(PackMap.type(n.name()))).findFirst().orElse(null);
        Blueprint.Cell far = all.stream().filter(k -> !PackMap.BELTS.contains(PackMap.type(k.name())) && before.apply(k) != null).findFirst().orElseThrow();
        Blueprint.Cell near = before.apply(far);
        System.out.println("BLUEPRINT two in a line: " + near + " " + far);
        {
            for (Blueprint.Cell k : List.of(near, far)) {
                net.minecraft.world.item.ItemStack icon = game.computeOnClient(mc -> mod.pack.icon(k.name(), 1));
                world.getServer().runCommand("item replace entity @a hotbar." + (k == near ? 1 : 2) + " with " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(icon.getItem()) + "[custom_model_data={strings:[\"" + icon.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).strings().get(0) + "\"]}] 2");
            }
            BlockPos n = at(p, near.x(), near.z(), 0), f = at(p, far.x(), far.z(), 0);
            game.runOnClient(mc -> EasyPlace.select(mc.player.getInventory(), 2));
            aim(world, f, far.dir());
            rightClick();
            is("the one in the hand is placed", air(n) && !air(f));
            world.getServer().runCommand("setblock " + f.getX() + " " + f.getY() + " " + f.getZ() + " air");
            game.runOnClient(mc -> EasyPlace.select(mc.player.getInventory(), 7));
            game.waitTicks(12);
            rightClick();
            is("an empty hand: the nearer one is placed", !air(n) && air(f));
            world.getServer().runCommand("setblock " + n.getX() + " " + n.getY() + " " + n.getZ() + " air");
        }
        // any conveyor will do, the fastest one you carry goes first
        Blueprint.Cell belt = all.stream().filter(k -> PackMap.type(k.name()).equals("light_conveyor")).findFirst()
                .orElseGet(() -> all.stream().filter(k -> PackMap.BELTS.indexOf(PackMap.type(k.name())) > 0).findFirst().orElseThrow());
        BlockPos bp = at(p, belt.x(), belt.z(), 0);
        System.out.println("BLUEPRINT planned belt: " + belt);
        for (List<String> carried : List.of(List.of("Conveyor", "Lightspeed Conveyor", "Fast Conveyor"), List.of("Conveyor", "Fast Conveyor"), List.of("Conveyor"))) {
            world.getServer().runCommand("clear @a");
            for (int i = 0; i < carried.size(); i++) {
                String name = carried.get(i);
                net.minecraft.world.item.ItemStack icon = game.computeOnClient(mc -> mod.pack.icon(name, 1));
                world.getServer().runCommand("item replace entity @a " + (i == 0 ? "hotbar.2" : "inventory." + i) + " with " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(icon.getItem()) + "[custom_model_data={strings:[\"" + icon.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).strings().get(0) + "\"]}] 2");
            }
            game.runOnClient(mc -> EasyPlace.select(mc.player.getInventory(), 7));
            aim(world, bp, belt.dir());
            game.waitTicks(12);
            rightClick();
            String best = carried.contains("Lightspeed Conveyor") ? "light_conveyor" : carried.contains("Fast Conveyor") ? "fast_conveyor" : "conveyor";
            is(carried + ": takes " + best, holding() != null && holding().type().equals(best));
            for (Blueprint.Cell k : all) if (PackMap.BELTS.contains(PackMap.type(k.name()))) world.getServer().runCommand("setblock " + (at(p, k.x(), k.z(), 0).getX()) + " " + bp.getY() + " " + at(p, k.x(), k.z(), 0).getZ() + " air");
        }
        world.getServer().runCommand("clear @a");
        aim(world, bp, belt.dir());
        rightClick();
        is("nothing with you: " + game.computeOnClient(mc -> EasyPlace.why), game.computeOnClient(mc -> EasyPlace.why).startsWith("You have no "));
        game.runOnClient(mc -> mc.level.setBlock(bp, mod.pack.show("conveyor", 1, belt.dir()), 2 | 16));
        game.waitTicks(60);
        String slow = game.computeOnClient(mc -> String.valueOf(mod.overlays.get(p).describe(bp)));
        is("a slower conveyor is fine: " + slow, slow.contains("Slower than planned: Conveyor") && !slow.contains("Wrong"));
        game.runOnClient(mc -> mc.level.setBlock(bp, Blocks.AIR.defaultBlockState(), 2 | 16));
        game.waitTicks(3);

        world.getServer().runCommand("clear @a");

        // the items you hide are not shown, and easy place leaves them alone
        String crusher = c.name(), star = "Star Generator";
        long crushers = all.stream().filter(k -> k.name().equals(crusher)).count(), stars = all.stream().filter(k -> k.name().equals(star)).count();
        java.util.function.IntSupplier drawn = () -> game.computeOnClient(mc -> mod.overlays.get(p).scene().ghosts().size());
        int whole = drawn.getAsInt();
        game.runOnClient(mc -> mod.showList(new MenuScreen(mod), p.file, p));
        game.waitTicks(3);
        game.takeScreenshot("19b-list-hide");
        click("Hide");
        is("one click hides one item", p.hide.size() == 1);
        click("Show all");
        is("show all", p.hide.isEmpty());
        game.runOnClient(mc -> { mod.hide(p, crusher); mc.setScreenAndShow(null); });
        game.waitTicks(12);
        is("the crushers are gone", drawn.getAsInt() == whole - crushers);
        game.runOnClient(mc -> mod.hide(p, star));
        game.waitTicks(12);
        is("two items are gone", drawn.getAsInt() == whole - crushers - stars);
        world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 7) + " " + (p.z - 4) + " 0 50");
        game.waitTicks(12);
        game.takeScreenshot("19c-two-items-hidden");
        game.runOnClient(mc -> mod.showList(new MenuScreen(mod), p.file, p));
        game.waitTicks(3);
        game.takeScreenshot("19d-list-two-hidden");
        game.runOnClient(mc -> mc.setScreenAndShow(null));
        give(world, "crusher_1", "grindstone", 1);
        aim(world, b, c.dir());
        game.waitTicks(12);
        rightClick();
        is("a hidden machine is not placed", air(b));
        is("saved", game.computeOnClient(mc -> Saved.load(FabricLoader.getInstance().getConfigDir().resolve("factory-blueprints.json")).placements.stream().anyMatch(q -> q.hide.equals(java.util.Set.of(crusher, star)))));
        game.runOnClient(mc -> mod.hide(p, null));
        game.waitTicks(12);
        is("everything is back", drawn.getAsInt() == whole);
        world.getServer().runCommand("clear @a");
        game.runOnClient(mc -> { mod.switchEasy(); mod.remove(p); });
        world.getServer().runCommand("gamemode spectator @a");
        game.waitTicks(5);
        System.out.println("BLUEPRINT easy place works");
    }

    /** Nearly done: the last machines glow red and stand in the panel. */
    private void lastOnes(TestSingleplayerContext world) {
        is("arrows", FloatingList.where(new net.minecraft.world.phys.Vec3(0.5, 0, 0.5), 0, new BlockPos(0, 0, 5)).equals("5 ⬆")
                && FloatingList.where(new net.minecraft.world.phys.Vec3(0.5, 0, 0.5), 0, new BlockPos(-5, 3, 0)).equals("5 ➡ ▲3")
                && FloatingList.where(new net.minecraft.world.phys.Vec3(0.5, 0, 0.5), 180, new BlockPos(0, 0, 5)).equals("5 ⬇")
                && FloatingList.where(new net.minecraft.world.phys.Vec3(0.5, 0, 0.5), -170, new BlockPos(-5, -4, -5)).equals("7 ⬉ ▼4"));
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.waitTicks(10);
        game.runOnClient(mc -> mod.startPlacing("compact-warp-core.json", 0));
        game.waitTicks(10);
        press("f8");
        game.waitTicks(12);
        Saved.Placement p = here().get(0);
        List<Blueprint.Cell> all = print(p).cells().stream().filter(c -> c.name() != null).toList();
        for (Blueprint.Cell c : all) put(world, at(p, c.x(), c.z(), 0), c, c.dir());
        List<Blueprint.Cell> gone = all.stream().filter(c -> c.x() == 4 || c.x() == 5).sorted(java.util.Comparator.comparingInt(c -> Math.abs(c.z() - 4))).limit(7).toList();
        for (Blueprint.Cell c : gone) block(p, c.x(), c.z(), "air");
        world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 1.5) + " " + (p.z - 5) + " 0 15");
        game.waitTicks(25);
        is("7 of 64 is more than 10%", game.computeOnClient(mc -> mod.floating.last().isEmpty()));
        Blueprint.Cell back = gone.get(6);
        put(world, at(p, back.x(), back.z(), 0), back, back.dir());
        game.waitTicks(25);
        is("6 left are listed, nearest first", game.computeOnClient(mc -> {
            var l = mod.floating.last();
            for (int i = 1; i < l.size(); i++) if (l.get(i).at().getZ() < l.get(i - 1).at().getZ()) return false;
            return l.size() == 6;
        }));
        if ("docs".equals(System.getenv("BLUEPRINT_SHOTS"))) game.waitTicks(205);
        game.takeScreenshot("20-last-through-the-others");
        world.getServer().runCommand("tp @a " + (p.x + 4.5) + " " + (p.y + 7) + " " + (p.z - 4) + " 0 50");
        game.waitTicks(20);
        game.takeScreenshot("21-last-from-above");
        press("f7");
        game.waitForScreen(MenuScreen.class);
        game.takeScreenshot("22-menu");
        click("Settings");
        click("Look");
        click("Last ones");
        game.waitTicks(20);
        is("off: gone", game.computeOnClient(mc -> !mod.saved.showLast && mod.floating.last().isEmpty()));
        click("Last ones");
        for (int i = 10; i <= 50; i += 5) click(i + "% left");
        game.waitTicks(20);
        is("at 5% six are too many", game.computeOnClient(mc -> mod.saved.lastPercent == 5 && mod.floating.last().isEmpty()));
        click("5% left", InputConstants.MOUSE_BUTTON_RIGHT);
        for (int i = 50; i > 10; i -= 5) click(i + "% left", InputConstants.MOUSE_BUTTON_RIGHT);
        is("right click goes down and around", game.computeOnClient(mc -> mod.saved.lastPercent == 10));
        game.runOnClient(mc -> mc.setScreenAndShow(null));
        for (Blueprint.Cell c : gone) put(world, at(p, c.x(), c.z(), 0), c, c.dir());
        place(world, p, 5, 4, 2);
        game.waitTicks(40);
        is("a turned one is listed too", game.computeOnClient(mc -> mod.floating.last().size() == 1 && mod.floating.last().get(0).status() == Overlay.Status.WRONG_DIRECTION));
        place(world, p, 5, 4, 0);
        game.waitTicks(25);
        is("all placed: the panel is gone", game.computeOnClient(mc -> mod.floating.last().isEmpty()));
        clean(world, p, 0);
        game.runOnClient(mc -> mod.remove(p));
        game.waitTicks(12);
        System.out.println("BLUEPRINT last ones work");
    }

    /** A tower: glass under every floor, room between them, and the arrow keys. */
    private void floors(TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.waitTicks(10);
        game.runOnClient(mc -> { mod.addFiles(List.of(FILES.resolve("warp-core-tower.json"))); mod.setFloat("warp-core-tower.json", null); mod.startPlacing("warp-core-tower.json", 0); });
        game.waitTicks(10);
        press("f8");
        game.waitTicks(20);
        Saved.Placement p = here().get(0);
        Blueprint print = print(p);
        int glass = print.width() * print.depth(), machines = (int) print.cells().stream().filter(c -> c.name() != null && c.floor() == 0 && !c.name().equals("Glass")).count();
        is("four floors with a full layer of glass each", print.floors() == 4 && print.cells().stream().filter(c -> "Glass".equals(c.name())).count() == 4L * glass);
        is("floor height is at least 4", game.computeOnClient(mc -> mod.saved.floorGap) == 4);
        is("the ground is the lowest glass", glass(p) == 3 * glass);
        world.getServer().runCommand("tp @a " + (p.x + 26) + " " + (p.y + 13) + " " + (p.z - 9) + " 48 25");
        game.waitTicks(15);
        if ("docs".equals(System.getenv("BLUEPRINT_SHOTS"))) game.waitTicks(65);
        game.takeScreenshot("23-tower-all-floors");
        System.out.println("BLUEPRINT tower: draw " + Ghosts.lastMicros + " us, edges " + Ghosts.lastEdgeMicros + " us, faces " + Ghosts.lastFaces);
        int[] all = {-1, 0, 1, 2, 3, -1};
        for (int i = 1; i < all.length; i++) {
            press("up");
            is("up goes to " + all[i], game.computeOnClient(mc -> mod.floor) == all[i]);
        }
        press("down");
        is("down goes around to the top", game.computeOnClient(mc -> mod.floor) == 3);
        press("down"); press("down");
        game.waitTicks(12);
        is("floor 2", game.computeOnClient(mc -> mod.floor) == 1);
        is("the list is about floor 2", need() == machines + glass);
        List<Ghosts.Ghost> ghosts = game.computeOnClient(mc -> mod.overlays.get(p).scene().ghosts());
        is("only floor 2 is drawn", ghosts.size() == machines + glass && ghosts.stream().allMatch(g -> g.at().getY() == p.y + 4 || g.at().getY() == p.y + 3));
        is("two free blocks between a machine and the glass above", ghosts.stream().noneMatch(g -> g.at().getY() == p.y + 1 || g.at().getY() == p.y + 2));
        game.takeScreenshot("24-tower-floor-2");

        // easy place builds the glass sideways from a block that stands there, then a machine on it
        game.runOnClient(mc -> mod.switchEasy());
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("clear @a");
        BlockPos edge = new BlockPos(p.x + 8, p.y + 3, p.z);
        world.getServer().runCommand("fill " + edge.getX() + " " + edge.getY() + " " + (edge.getZ() - 3) + " " + edge.getX() + " " + edge.getY() + " " + (edge.getZ() - 1) + " glass");
        world.getServer().runCommand("give @a glass 2");
        world.getServer().runCommand("gamemode creative @a");
        world.getServer().runCommand("tp @a " + (edge.getX() + 0.5) + " " + (edge.getY() + 1) + " " + (edge.getZ() - 0.3) + " 0 70");
        game.waitTicks(12);
        rightClick();
        is("glass in the air is not placed without a block to aim at", air(edge));
        world.getServer().runCommand("setblock " + edge.getX() + " " + (edge.getY() - 1) + " " + edge.getZ() + " stone");
        game.waitTicks(12);
        rightClick();
        is("glass is placed: " + block(edge), block(edge).equals("glass"));
        world.getServer().runCommand("tp @a " + (edge.getX() + 0.5) + " " + (edge.getY() + 1) + " " + (edge.getZ() - 1.5) + " 0 25");
        game.waitTicks(12);
        game.takeScreenshot("24b-tower-builder-view");
        world.getServer().runCommand("fill " + p.x + " " + (p.y + 2) + " " + (p.z - 3) + " " + (p.x + 16) + " " + (p.y + 3) + " " + (p.z + 13) + " air");
        world.getServer().runCommand("clear @a");
        world.getServer().runCommand("gamemode spectator @a");
        game.runOnClient(mc -> mod.switchEasy());

        // everything built, once the server's last block changes have arrived
        game.waitTicks(20);
        for (Blueprint.Cell c : print.cells()) if (c.name() != null) put(world, new BlockPos(p.x + c.x(), p.y + c.floor() * 4 - (c.name().equals("Glass") ? 1 : 0), p.z + c.z()), c, c.dir());
        game.waitTicks(15);
        Map<Overlay.Status, Integer> n = totals(p);
        System.out.println("BLUEPRINT tower built: " + n);
        if (n.containsKey(Overlay.Status.MISSING)) game.runOnClient(mc -> mod.overlays.get(p).scene().ghosts().forEach(g -> System.out.println("BLUEPRINT missing " + g + " corner " + p.x + " " + p.y + " " + p.z)));
        is("the whole tower is right", !n.containsKey(Overlay.Status.MISSING) && !n.containsKey(Overlay.Status.WRONG_DIRECTION) && !n.containsKey(Overlay.Status.IN_THE_WAY));
        world.getServer().runCommand("tp @a " + (p.x + 26) + " " + (p.y + 13) + " " + (p.z - 9) + " 48 25");
        game.waitTicks(15);
        game.takeScreenshot("25-tower-built");
        for (int i = 0; i < 8; i++) { BlockPos b = new BlockPos(p.x + i, p.y + 7, p.z); game.runOnClient(mc -> mc.level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16)); }
        game.waitTicks(12);
        is("floor 2 is done, the last ones are on floor 3", game.computeOnClient(mc -> mod.floating.last().isEmpty()));
        press("up");
        game.waitTicks(12);
        is("floor 3 lists its last glass", game.computeOnClient(mc -> mod.floating.last().size()) == 8);
        press("up"); press("up");
        is("all floors again", game.computeOnClient(mc -> mod.floor) == -1);
        for (Blueprint.Cell c : print.cells()) if (c.name() != null && !(c.floor() == 0 && c.name().equals("Glass"))) game.runOnClient(mc -> mc.level.setBlock(new BlockPos(p.x + c.x(), p.y + c.floor() * 4 - (c.name().equals("Glass") ? 1 : 0), p.z + c.z()), Blocks.AIR.defaultBlockState(), 2 | 16));
        game.runOnClient(mc -> { mod.setFloat(null, null); mod.remove(p); });
        game.waitTicks(5);
        press("up");
        is("no tower: the keys do nothing", game.computeOnClient(mc -> mod.floor) == -1);
        System.out.println("BLUEPRINT floors work");
    }

    /** Files of the wiki's factory builder, made with its own export code: every part it has, and the big machines facing every way. */
    private void wiki(TestSingleplayerContext world) {
        game.runOnClient(mc -> { mod.addFiles(List.of(FILES.resolve("wiki-every-part.json"), FILES.resolve("wiki-two-floors.json"))); mod.startPlacing("wiki-every-part.json", 0); });
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.waitTicks(10);
        press("f8");
        game.waitTicks(20);
        Saved.Placement p = here().get(0);
        Blueprint print = print(p);
        is("as large as the site says", print.width() == 20 && print.depth() == 26);
        List<Blueprint.Cell> big = print.cells().stream().filter(c -> Big.of(c.name()) != null).toList();
        is("four big machines facing four ways", big.size() == 16);
        for (Blueprint.Cell c : big) for (int[] b : Big.covers(c.name(), c.dir()))
            is("nothing else is planned under a " + c.name(), print.cells().stream().noneMatch(o -> o != c && o.x() == c.x() + b[0] && o.z() == c.z() + b[1]));
        for (Blueprint.Cell c : print.cells()) if (c.name() != null) {
            is("known: " + c.name(), Big.of(c.name()) != null ? game.computeOnClient(mc -> mod.pack.big(c)) : game.computeOnClient(mc -> mod.pack.show(PackMap.type(c.name()), 1, c.dir()) != null));
            is("priced: " + c.name(), ShoppingList.price(c.name(), 1) > 0);
            is("has a picture: " + c.name(), game.computeOnClient(mc -> !mod.pack.icon(c.name(), 1).is(net.minecraft.world.item.Items.PAPER)));
        }
        world.getServer().runCommand("tp @a " + (p.x + 10) + " " + (p.y + 15) + " " + (p.z - 7) + " 0 48");
        game.waitTicks(15);
        game.takeScreenshot("30-wiki-every-part");
        world.getServer().runCommand("tp @a " + (p.x + 10) + " " + (p.y + 9) + " " + (p.z + 33) + " 180 35");
        game.waitTicks(15);
        game.takeScreenshot("31-wiki-from-behind");
        world.getServer().runCommand("tp @a " + (p.x + 5) + " " + (p.y + 1.5) + " " + (p.z - 2.5) + " 0 25");
        game.waitTicks(15);
        game.takeScreenshot("34-wiki-edges-close");
        for (Blueprint.Cell c : print.cells()) if (c.name() != null && Big.of(c.name()) == null) put(world, at(p, c.x(), c.z(), 0), c, c.dir());
        game.waitTicks(40);
        // The arrow goes when a machine stands right and comes back when it is taken away.
        int arrows = arrows().size();
        BlockPos some = game.computeOnClient(mc -> print.cells().stream().filter(c -> c.name() != null).map(c -> at(p, c.x(), c.z(), 0)).filter(b -> mod.overlays.get(p).describe(b) == null).findFirst().orElseThrow());
        var stood = game.computeOnClient(mc -> mc.level.getBlockState(some));
        game.runOnClient(mc -> mc.level.setBlock(some, Blocks.AIR.defaultBlockState(), 2 | 16));
        game.waitTicks(5);
        is("arrow back after taking it away", arrows().size() == arrows + 1);
        game.takeScreenshot("35-wiki-one-taken-away");
        game.runOnClient(mc -> mc.level.setBlock(some, stood, 2 | 16));
        game.waitTicks(5);
        is("no arrow over a right machine", arrows().size() == arrows);
        System.out.println("BLUEPRINT arrows left over a built one: " + arrows + ", " + totals(p));
        game.runOnClient(mc -> mod.saved.lastPercent = 50);
        world.getServer().runCommand("tp @a " + (p.x + 10) + " " + (p.y + 13) + " " + (p.z + 2) + " 0 50");
        game.waitTicks(15);
        is("only the big ones are left", game.computeOnClient(mc -> mod.floating.last().size()) == 16);
        game.takeScreenshot("32-wiki-big-ones-last");
        // What the server really puts there is not in the pack. Any block it does not know has to be fine.
        for (Blueprint.Cell c : big) for (int[] b : Big.covers(c.name(), c.dir())) { BlockPos at = at(p, c.x() + b[0], c.z() + b[1], 0); game.runOnClient(mc -> mc.level.setBlock(at, Blocks.BARRIER.defaultBlockState(), 2 | 16)); }
        game.waitTicks(40);
        Map<Overlay.Status, Integer> n = totals(p);
        System.out.println("BLUEPRINT wiki built: " + n);
        is("all built, nothing wrong or in the way", !n.containsKey(Overlay.Status.MISSING) && !n.containsKey(Overlay.Status.WRONG_DIRECTION) && !n.containsKey(Overlay.Status.IN_THE_WAY) && n.get(Overlay.Status.CHECK_DIRECTION) >= 16);
        game.runOnClient(mc -> mod.saved.lastPercent = 10);
        clean(world, p, 0);
        for (Blueprint.Cell c : big) for (int[] b : Big.covers(c.name(), c.dir())) { BlockPos at = at(p, c.x() + b[0], c.z() + b[1], 0); game.runOnClient(mc -> mc.level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16)); }
        game.runOnClient(mc -> { mod.remove(p); mod.startPlacing("wiki-two-floors.json", 0); });
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.waitTicks(10);
        press("f8");
        game.waitTicks(20);
        Saved.Placement q = here().get(0);
        is("two floors", print(q).floors() == 2);
        world.getServer().runCommand("tp @a " + (q.x + 9) + " " + (q.y + 9) + " " + (q.z - 9) + " 0 35");
        game.waitTicks(15);
        game.takeScreenshot("33-wiki-two-floors");
        game.runOnClient(mc -> mod.remove(q));
        game.waitTicks(5);
        System.out.println("BLUEPRINT wiki files work");
    }

    /** A whole plot of 129 by 129: the game has to stay smooth while you place it and while it stands. */
    private void size(TestSingleplayerContext world) {
        String plot = "warp-core-129-full.json";
        game.runOnClient(mc -> { mod.addFiles(List.of(FILES.resolve(plot))); mc.options.enableVsync().set(false); mc.options.framerateLimit().set(260); });
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 30");
        game.waitTicks(60);
        double empty = frame("nothing");
        long begin = System.nanoTime();
        game.runOnClient(mc -> mod.startPlacing(plot, 0));
        game.waitTicks(1);
        System.out.println("BLUEPRINT size: picking it takes " + (System.nanoTime() - begin) / 1_000_000 + " ms");
        game.waitTicks(20);
        double preview = frame("preview");
        long start = System.nanoTime();
        for (int i = 0; i < 20; i++) { world.getServer().runCommand("tp @a " + (i % 2 + 0.5) + " -58.5 -0.5 " + (i * 2) + " 30"); game.waitTicks(1); }
        System.out.println("BLUEPRINT size: moving it " + (System.nanoTime() - start) / 20_000_000 + " ms");
        game.takeScreenshot("40-plot-preview");
        press("f8");
        game.waitTicks(20);
        Saved.Placement p = here().get(0);
        Blueprint full = print(p);
        is("the size test needs the full 129 by 129 plot", full.width() == 129 && full.depth() == 129);
        world.getServer().runCommand("tp @a " + (p.x + 64) + " " + (p.y + 1.5) + " " + (p.z + 64) + " 0 15");
        game.waitTicks(40);
        double middle = frame("middle");
        game.takeScreenshot("41-plot-middle");
        world.getServer().runCommand("tp @a " + (p.x + 64) + " " + (p.y + 30) + " " + (p.z - 10) + " 0 35");
        game.waitTicks(40);
        double above = frame("above");
        game.takeScreenshot("42-plot-above");
        long[] t = game.computeOnClient(mc -> { Overlay o = mod.overlays.get(p); long a = System.nanoTime(); for (int i = 0; i < 20; i++) o.update(mc.player.getEyePosition()); long b = System.nanoTime(); for (int i = 0; i < 20; i++) o.last(); for (int i = 0; i < 100; i++) ShoppingList.lines(o.print, o, Map.of()); long c = System.nanoTime(); for (int i = 0; i < 20; i++) ShoppingList.lines(o.print, o, Map.of()); return new long[] {(b - a) / 20000, (c - b) / 120000, (System.nanoTime() - c) / 20000}; });
        System.out.println("BLUEPRINT size: check " + t[0] + " us, last " + t[1] + " us, list " + t[2] + " us");
        press("f7");
        game.waitForScreen(MenuScreen.class);
        frame("menu");
        game.runOnClient(mc -> { screen(mc).onClose(); mod.setFloat(p.file, p); });
        frame("floating list");
        game.runOnClient(mc -> mod.setFloat(null, null));
        // Placed over an old factory: a frame around every single block.
        world.getServer().runCommand("tp @a " + (p.x + 64) + " " + (p.y + 12) + " " + (p.z + 64) + " 0 30");
        game.waitTicks(40);
        world.getServer().runCommand("fill " + p.x + " " + p.y + " " + p.z + " " + (p.x + 128) + " " + p.y + " " + (p.z + 128) + " stone");
        game.waitTicks(60);
        double over = frame("over another factory");
        game.takeScreenshot("43-plot-over-another");
        System.out.println("BLUEPRINT size: over " + totals(p));
        is("frames around what is in the way", game.computeOnClient(mc -> mod.scene().frames().size()) > 10000);
        world.getServer().runCommand("fill " + p.x + " " + p.y + " " + p.z + " " + (p.x + 128) + " " + p.y + " " + (p.z + 128) + " air");
        game.waitTicks(20);
        is("smooth: " + empty + ", " + preview + ", " + middle + ", " + above + ", " + over, Math.max(Math.max(preview, middle), Math.max(above, over)) < empty * 1.3);
        game.runOnClient(mc -> mod.remove(p));
        game.waitTicks(5);
        String tower = "warp-core-10-floors.json";
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 30");
        game.runOnClient(mc -> { mod.addFiles(List.of(FILES.resolve(tower))); mod.startPlacing(tower, 0); });
        game.waitTicks(35);
        double placing = frame("tower preview");
        game.takeScreenshot("45-ten-preview");
        press("f8"); game.waitTicks(20);
        Saved.Placement ten = here().get(0);
        Blueprint plan = print(ten);
        is("ten occupied floors", plan.width() == 21 && plan.depth() == 128 && plan.floors() == 10
                && plan.cells().stream().filter(c -> c.name() != null && !"Glass".equals(c.name())).count() == 25_280);
        String side = "tp @a " + (ten.x + 10.5) + " " + (ten.y + 2) + " " + (ten.z - 4) + " 0 -12";
        world.getServer().runCommand(side); game.waitTicks(40);
        double beside = frame("tower side");
        game.takeScreenshot("46-ten-side");
        world.getServer().runCommand("tp @a " + (ten.x + 10.5) + " " + (ten.y + 48) + " " + (ten.z + 20) + " 0 55");
        game.waitTicks(40);
        double top = frame("tower above");
        game.takeScreenshot("47-ten-above");
        world.getServer().runCommand(side); game.waitTicks(20); press("up"); game.waitTicks(35);
        double first = frame("tower first floor");
        is("only floor one and its base", game.computeOnClient(mc -> mod.floor == 0 && mod.scene().ghosts().stream().allMatch(g -> g.at().getY() == ten.y || g.at().getY() == ten.y - 1)
                && mod.scene().marks().stream().allMatch(m -> m.at().getY() == ten.y)));
        game.takeScreenshot("48-ten-first");
        is("smooth tower", Math.max(Math.max(placing, beside), Math.max(top, first)) < empty * 1.3);
        press("down");
        game.runOnClient(mc -> mod.remove(ten));
        System.out.println("BLUEPRINT size works");
    }

    /** Milliseconds for one game tick with its picture. */
    private double frame(String what) {
        long start = System.nanoTime();
        game.waitTicks(60);
        double ms = (System.nanoTime() - start) / 60e6;
        System.out.printf("BLUEPRINT size: %s %.1f ms, draw %d us, edges %d us, faces %d, entities %d%n", what, ms, Ghosts.lastMicros, Ghosts.lastEdgeMicros, Ghosts.lastFaces, ours());
        is("something is drawn, but not too much: " + what + " " + Ghosts.lastFaces, what.equals("nothing") || what.equals("over another factory") || Ghosts.lastFaces > 500 && Ghosts.lastFaces < 60_000);
        return ms;
    }

    private int glass(Saved.Placement p) {
        return game.computeOnClient(mc -> (int) mod.overlays.get(p).scene().ghosts().stream().filter(g -> g.state().is(Blocks.GLASS)).count());
    }

    /** Stands two blocks before the cell, looking that way (0 north, 1 east) at the ghost. */
    private void aim(TestSingleplayerContext world, BlockPos b, int dir) {
        double[] back = {0, 2, -2, 0, 0, -2, 2, 0};
        int d = dir & 3;
        double x = b.getX() + 0.5 + back[d * 2], z = b.getZ() + 0.5 + back[d * 2 + 1];
        world.getServer().runCommand("tp @a " + x + " " + b.getY() + " " + z + " " + ((d * 90 + 180) % 360) + " 33");
        game.waitTicks(12);
    }

    private static int selected(net.minecraft.client.Minecraft mc) {
        //? if >=1.21.5 {
        return mc.player.getInventory().getSelectedSlot();
        //?} else {
        /*return mc.player.getInventory().selected;
        *///?}
    }

    private void rightClick() {
        game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        game.waitTicks(8);
    }

    private boolean air(BlockPos b) { return game.computeOnClient(mc -> mc.level.getBlockState(b).isAir()); }

    private String block(BlockPos b) { return game.computeOnClient(mc -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(b).getBlock()).getPath()); }

    private PackMap.Item holding() { return game.computeOnClient(mc -> PackMap.item(mc.player.getMainHandItem())); }

    private static MenuScreen screen(net.minecraft.client.Minecraft mc) {
        //? if >=26.2 {
        return (MenuScreen) mc.gui.screen();
        //?} else {
        /*return (MenuScreen) mc.screen;
        *///?}
    }

    private void press(String key) {
        game.getInput().pressKey(InputConstants.getKey("key.keyboard." + key));
        game.waitTicks(2);
    }

    private List<Saved.Placement> here() { return game.computeOnClient(mc -> mod.here()); }

    private java.util.Set<Integer> arrows() {
        return game.computeOnClient(mc -> mod.scene().marks().stream().map(System::identityHashCode).collect(java.util.stream.Collectors.toSet()));
    }

    /** Frames around mistakes: not while the server is still answering, and gone at once when it is right. */
    private void boxes(TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode spectator @a");
        world.getServer().runCommand("tp @a 0.5 -58.5 -0.5 0 60");
        game.waitTicks(10);
        game.runOnClient(mc -> mod.startPlacing("compact-warp-core.json", 0));
        game.waitTicks(10);
        press("f8");
        game.waitTicks(12);
        Saved.Placement p = here().get(0);
        fill(world, p, 0, 0);
        game.waitTicks(10);
        is("all right: no frames", frames() == 0);
        Blueprint.Cell star = print(p).cells().stream().filter(c -> "Star Generator".equals(c.name())).findFirst().orElseThrow();
        block(p, star.x(), star.z(), "air");
        game.waitTicks(3);
        is("one is missing: one frame", frames() == 1);
        String plain = game.computeOnClient(mc -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(mod.pack.icon("Star Generator", 1).getItem()).getPath());
        block(p, star.x(), star.z(), plain);
        game.waitTicks(2);
        is("the frame is gone at once", frames() == 0);
        game.waitTicks(100);
        is("the game's own block of the machine is not wrong", frames() == 0 && !totals(p).containsKey(Overlay.Status.IN_THE_WAY));
        place(world, p, star.x(), star.z(), 0);
        game.waitTicks(2);
        is("the machine arrives", frames() == 0);
        block(p, star.x(), star.z(), "stone");
        game.waitTicks(10);
        is("another block gets a moment", frames() == 0);
        game.waitTicks(40);
        is("then a frame", frames() == 1 && totals(p).get(Overlay.Status.IN_THE_WAY) == 1);
        block(p, 4, 8, "oak_planks");
        place(world, p, 7, 4, 1);
        place(world, p, 5, 4, 2);
        for (int[] at : new int[][] {{3, 0}, {5, 0}}) block(p, at[0], at[1], "air");
        game.runOnClient(mc -> mod.saved.showLast = false);
        world.getServer().runCommand("tp @a " + (p.x + 2) + " " + (p.y + 3.2) + " " + (p.z - 4) + " -20 32");
        game.waitTicks(45);
        game.takeScreenshot("30-frames");
        game.runOnClient(mc -> mod.saved.showLast = true);
        game.waitTicks(10);
        game.takeScreenshot("31-frames-last");
        clean(world, p, 0);
        fill(world, p, 0, 0);
        game.waitTicks(2);
        is("all repaired: every frame is gone at once", frames() == 0);
        clean(world, p, 0);
        game.runOnClient(mc -> mod.remove(p));
        game.waitTicks(5);
        System.out.println("BLUEPRINT boxes work");
    }

    /** The update message and the report window, against a small web server of our own. Nothing leaves this computer. */
    private void online() {
        is("versions", Online.newer("1.10.0", "1.9.2+26.3") && !Online.newer("1.5.0", "1.5.0+26.3") && !Online.newer("1.4.9", "1.5.0+26.3") && !Online.newer("<b>", "1.5.0"));
        List<String> got = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.atomic.AtomicInteger status = new java.util.concurrent.atomic.AtomicInteger(503);
        com.sun.net.httpserver.HttpServer web;
        try {
            web = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
        } catch (java.io.IOException e) { throw new AssertionError(e); }
        web.createContext("/latest", x -> {
            byte[] b = "{\"tag_name\":\"v99.1.0\",\"html_url\":\"https://example.com/bad\"}".getBytes();
            x.sendResponseHeaders(200, b.length);
            x.getResponseBody().write(b);
            x.close();
        });
        web.createContext("/report", x -> {
            got.add(new String(x.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            byte[] b = "{\"id\":7}".getBytes();
            x.sendResponseHeaders(status.get(), b.length);
            x.getResponseBody().write(b);
            x.close();
        });
        List<String> asked = new java.util.concurrent.CopyOnWriteArrayList<>();
        web.createContext("/done", x -> {
            asked.add(x.getRequestURI().getQuery());
            byte[] b = "[{\"id\":7,\"status\":\"done\",\"text\":\"The fly key \u00a7cdoes not\\nclose\"},{\"id\":8,\"status\":\"wont\",\"text\":\"not mine\"}]".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            x.sendResponseHeaders(200, b.length);
            x.getResponseBody().write(b);
            x.close();
        });
        web.start();
        java.net.URI releases = Online.releases, reports = Online.reports;
        try {
            java.net.URI base = java.net.URI.create("http://127.0.0.1:" + web.getAddress().getPort());
            game.runOnClient(mc -> {
                Online.releases = base.resolve("/latest");
                Online.reports = base.resolve("/report");
                Online.askAgain();
                Online.check(mc);
            });
            game.waitTicks(20);
            game.takeScreenshot("40-update-message");
            press("f7");
            game.waitForScreen(MenuScreen.class);
            game.takeScreenshot("41-menu-with-report");
            click("Bug / feature");
            game.waitForScreen(ReportScreen.class);
            game.waitTicks(2);
            game.takeScreenshot("42-report-empty");
            click("Send");
            game.waitTicks(10);
            is("nothing written, nothing sent", got.isEmpty());
            click("I have an idea");
            game.waitTicks(2);
            game.getInput().typeChars("The fly key \"f\" does not close this window. ");
            for (int i = 0; i < 5; i++) game.getInput().typeChars("A longer line to see how the text wraps in the box. ");
            click("Send");
            game.waitTicks(20);
            is("sent once", got.size() == 1);
            game.takeScreenshot("43-report-failed");
            is("a report that did not arrive is not remembered", mod.saved.reports.isEmpty());
            status.set(200);
            click("Send");
            game.waitTicks(20);
            is("sent again with the text that was kept", got.size() == 2 && got.get(0).equals(got.get(1)));
            var o = com.google.gson.JsonParser.parseString(got.get(1)).getAsJsonObject();
            is("the report is complete", o.size() == 5 && o.get("source").getAsString().equals("mod") && o.get("kind").getAsString().equals("feature") && o.get("text").getAsString().startsWith("The fly key \"f\" does") && o.get("version").getAsString().equals(Online.version())
                    && o.get("user").getAsString().equals(game.computeOnClient(mc -> mc.getUser().getName())));
            game.takeScreenshot("44-report-sent");
            click("Send");
            game.waitTicks(10);
            is("the box is empty after sending", got.size() == 2);
            is("the number is remembered, also on disk", mod.saved.reports.equals(java.util.Set.of(7L)) && Saved.load(mod.saveFile).reports.equals(java.util.Set.of(7L)));
            click("Back");
            game.waitForScreen(MenuScreen.class);
            game.runOnClient(mc -> screen(mc).onClose());
            game.runOnClient(Online::askDone);
            game.waitTicks(20);
            game.takeScreenshot("45-report-done");
            is("told once that it is done", asked.equals(List.of("ids=7")) && mod.saved.reports.isEmpty() && Saved.load(mod.saveFile).reports.isEmpty());
            game.runOnClient(Online::askDone);
            game.waitTicks(10);
            is("nothing open, nothing asked", asked.size() == 1);
        } finally {
            web.stop(0);
            game.runOnClient(mc -> { Online.releases = releases; Online.reports = reports; });
        }
        System.out.println("BLUEPRINT online works");
    }

    private int frames() { return game.computeOnClient(mc -> mod.scene().frames().size()); }

    private int need() { return game.computeOnClient(mc -> mod.floating.todo().stream().mapToInt(ShoppingList.Line::left).sum()); }

    private void give(TestSingleplayerContext world, String model, String item, int count) {
        world.getServer().runCommand("give @a " + item + "[custom_model_data={strings:[\"factorymc:" + model + "\"]}] " + count);
    }

    /** Moves the mouse onto the button and clicks. */
    private void click(String text) { click(text, InputConstants.MOUSE_BUTTON_LEFT); }

    private void click(String text, int button) {
        clickAt(game.computeOnClient(mc -> {
            //? if >=26.2 {
            var screen = mc.gui.screen();
            //?} else {
            /*var screen = mc.screen;
            *///?}
            double scale = mc.getWindow().getGuiScale();
            for (var c : screen.children()) if (c instanceof Plate p && p.getMessage().getString().equals(text)) return new double[] {(p.getX() + p.getWidth() / 2.0) * scale, (p.getY() + p.getHeight() / 2.0) * scale};
            throw new AssertionError("no button " + text + ", only " + screen.children().stream().filter(c -> c instanceof Plate).map(c -> ((Plate) c).getMessage().getString()).toList());
        }), button);
    }

    private void clickAt(double[] at, int button) {
        game.getInput().setCursorPos(at[0], at[1]);
        // A busy computer moves the mouse a moment later.
        //? if >=26.4 {
        game.waitFor(mc -> Math.abs(mc.mouseHandler.getScaledXPos(mc.getWindow()) - at[0] / mc.getWindow().getGuiScale()) < 1 && Math.abs(mc.mouseHandler.getScaledYPos(mc.getWindow()) - at[1] / mc.getWindow().getGuiScale()) < 1);
        //?} else {
        /*game.waitFor(mc -> Math.abs(mc.mouseHandler.xpos() - at[0]) < 1 && Math.abs(mc.mouseHandler.ypos() - at[1]) < 1);
        *///?}
        game.waitTick();
        game.getInput().pressMouse(button);
        game.waitTick();
    }

    private int ours() {
        return game.computeOnClient(mc -> (int) StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false).filter(e -> e instanceof Display).count() + mod.scene().marks().size());
    }

    private Map<Overlay.Status, Integer> totals(Saved.Placement p) {
        return game.computeOnClient(mc -> mod.overlays.get(p).totals());
    }

    private static BlockPos at(Saved.Placement p, int x, int z, int turn) {
        for (int i = 0; i < turn; i++) { int old = x; x = -z; z = old; }
        return new BlockPos(p.x + x, p.y, p.z + z);
    }

    private void block(Saved.Placement p, int x, int z, String name) {
        game.runOnClient(mc -> mc.level.setBlock(at(p, x, z, 0), net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getValue(net.minecraft.resources.Identifier.withDefaultNamespace(name)).defaultBlockState(), 2 | 16));
    }

    /** Builds the blueprint with the server's block states, every machine turned by extra quarters. */
    private void fill(TestSingleplayerContext world, Saved.Placement p, int extra, int turn) {
        for (Blueprint.Cell c : print(p).cells()) if (c.name() != null) put(world, at(p, c.x(), c.z(), turn), c, c.dir() + extra + turn);
    }

    private void place(TestSingleplayerContext world, Saved.Placement p, int x, int z, int extra) {
        for (Blueprint.Cell c : print(p).cells()) if (c.name() != null && c.x() == x && c.z() == z) put(world, at(p, x, z, 0), c, c.dir() + extra);
    }

    private void put(TestSingleplayerContext world, BlockPos at, Blueprint.Cell c, int dir) {
        BlockState s = game.computeOnClient(mc -> mod.pack.show(PackMap.type(c.name()), c.mk(), dir & 3));
        is("the pack has " + c.name(), s != null);
        // Only on the client, like the real server's packets: a vanilla server would reset these odd states.
        game.runOnClient(mc -> mc.level.setBlock(at, s, 2 | 16));
    }

    private void clean(TestSingleplayerContext world, Saved.Placement p, int turn) {
        for (Blueprint.Cell c : print(p).cells()) game.runOnClient(mc -> mc.level.setBlock(at(p, c.x(), c.z(), turn), Blocks.AIR.defaultBlockState(), 2 | 16));
    }

    private Blueprint print(Saved.Placement p) {
        try {
            return Blueprint.read(mod.folder().resolve(p.file));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void is(String what, boolean ok) {
        if (!ok) throw new AssertionError("FAILED: " + what);
    }
}

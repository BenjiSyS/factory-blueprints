package benjisys.blueprints;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//?} else {
/*import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
*///?}
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BlueprintMod implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("Factory Blueprints");
    private static final double REACH = 48;

    //? if >=1.21.9 {
    private final KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("factoryblueprints", "main"));
    //?} else {
    /*private final String category = "key.category.factoryblueprints.main";
    *///?}
    private final KeyMapping menu = key("menu", "f7"), place = key("place", "f8"), rotate = key("rotate", "f9"), hide = key("hide", "f10"),
            up = key("floor_up", "up"), down = key("floor_down", "down"), list = key("list", "k");
    final List<KeyMapping> keys = List.of(menu, place, rotate, hide, list, up, down);
    final Map<Saved.Placement, Overlay> overlays = new HashMap<>();
    final FloatingList floating = new FloatingList();
    Saved saved;
    Path saveFile;
    private Path folder;
    PackMap pack = new PackMap();
    private String packKey = "";
    private boolean hidden;
    private int ticks, quietUntil;
    /** The only floor to show, from 0. -1 is all of them. */
    int floor = -1;

    private String floatingRead;
    private Blueprint floatingPrint;

    private String placing;
    private Blueprint placingPrint;
    private int placingTurn;
    /** What is hidden of the blueprint that is being moved. */
    private Saved.Placement moving;
    private java.util.Set<String> placingHide = new java.util.HashSet<>();
    private Overlay preview;

    @Override
    public void onInitializeClient() {
        folder = FabricLoader.getInstance().getGameDir().resolve("factory-blueprints");
        saveFile = FabricLoader.getInstance().getConfigDir().resolve("factory-blueprints.json");
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            LOG.error("Could not make {}", folder, e);
        }
        saved = Saved.load(saveFile);
        Tint.load(saved.colours);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        Ghosts.register(this::scene);
        floating.register();
        EasyPlace.start(this);
        Online.register(this);
    }

    private KeyMapping key(String name, String key) {
        InputConstants.Key k = InputConstants.getKey("key.keyboard." + key);
        KeyMapping m = new KeyMapping("key.factoryblueprints." + name, k.getType(), k.getValue(), category);
        //? if >=26.1 {
        return KeyMappingHelper.registerKeyMapping(m);
        //?} else {
        /*return KeyBindingHelper.registerKeyBinding(m);
        *///?}
    }

    private void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            if (!overlays.isEmpty()) for (Saved.Placement p : overlays.keySet()) {
                p.missing = false;
                p.completeSince = -1;
            }
            overlays.clear();
            floating.last(List.of(), pack);
            preview = null;
            placing = null;
            moving = null;
            floating.hide();
            floor = -1;
            return;
        }
        EasyPlace.tick(mc);
        while (menu.consumeClick()) {
            if (placing != null) { stopPlacing(); say("Placing cancelled"); }
            else mc.setScreenAndShow(new MenuScreen(this));
        }
        while (hide.consumeClick()) {
            hidden = !hidden;
            clearOverlays();
            say(hidden ? "Blueprints hidden" : "Blueprints shown");
        }
        while (rotate.consumeClick()) {
            if (placing == null) { say("Pick a blueprint first (" + name(menu) + ")"); continue; }
            placingTurn = (placingTurn + 1) & 3;
            dropPreview();
        }
        while (list.consumeClick()) pressList();
        while (up.consumeClick()) stepFloor(mc, 1);
        while (down.consumeClick()) stepFloor(mc, -1);
        if (ticks++ % 20 == 0) refreshPack(mc);
        boolean lock = false;
        while (place.consumeClick()) {
            if (placing == null) say("Pick a blueprint first (" + name(menu) + ")");
            else lock = true;
        }
        if (placing != null) showPreview(mc, level, lock);
        updateOverlays(mc, level);
        if (ticks % 5 == 0) updateFloating();
        if (placing == null && !hidden && ticks % 5 == 0 && ticks > quietUntil) tellAboutTarget(mc);
    }

    /** Up and down go through: all floors, floor 1, floor 2 and so on, around and around. */
    private void stepFloor(Minecraft mc, int by) {
        int floors = placing != null ? placingPrint.floors() : overlays.values().stream().filter(o -> o.in(mc.level)).mapToInt(o -> o.print.floors()).max().orElse(0);
        if (floors < 2 || hidden) return;
        floor = Math.floorMod(Math.min(floor, floors - 1) + 1 + by, floors + 1) - 1;
        for (Overlay o : overlays.values()) o.floor = floor;
        if (preview != null) {
            preview.floor = floor;
            preview.hide = placingHide;
            preview.update(mc.player.getEyePosition());
        }
        updateFloating();
        say(floor < 0 ? "All " + floors + " floors" : "Floor " + (floor + 1) + " of " + floors);
        quietUntil = ticks + 30;
    }

    /** Reads the pack again whenever the loaded packs changed, for example after joining the server. */
    private void refreshPack(Minecraft mc) {
        ResourceManager rm = mc.getResourceManager();
        String now = System.identityHashCode(rm.listPacks().findFirst().orElse(null)) + "/" + rm.listPacks().map(p -> p.packId()).toList();
        if (now.equals(packKey)) return;
        packKey = now;
        pack = PackMap.load();
        Ghosts.clearCache();
        clearOverlays();
        dropPreview();
    }

    private void showPreview(Minecraft mc, ClientLevel level, boolean lock) {
        BlockPos at = null;
        HitResult hit = mc.player.pick(REACH, 1, false);
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) at = b.getBlockPos().relative(b.getDirection());
        if (at == null) {
            if (lock) say("Look at the ground where the corner should be");
            return;
        }
        if (preview == null || !preview.in(level)) {
            preview = new Overlay(level, pack, placingPrint, at, placingTurn, saved.floorGap, true);
            preview.floor = floor;
            preview.hide = placingHide;
            preview.update(mc.player.getEyePosition());
        }
        preview.moveTo(at);
        if (!lock) {
            if (ticks % 10 == 0 && ticks > quietUntil) say(name(place) + " place the corner here   " + name(rotate) + " rotate   " + (placingPrint.floors() > 1 ? name(up) + "/" + name(down) + " floor   " : "") + name(menu) + " cancel");
            return;
        }
        Saved.Placement p = moving == null ? new Saved.Placement() : moving;
        Overlay old = overlays.remove(p);
        if (old != null) old.remove();
        p.server = server(mc); p.dimension = dimension(level); p.file = placing;
        p.x = at.getX(); p.y = at.getY(); p.z = at.getZ(); p.turn = placingTurn; p.hide = placingHide;
        if (moving == null) {
            if (placing.equals(saved.floating)) {
                saved.floating = null;
                p.floating = !saved.listOff;
            } else p.pending = saved.showList;
            saved.placements.add(p);
        }
        saved.save(saveFile);
        stopPlacing();
        say(pack.isEmpty() ? "Placed. The FactoryMC resource pack is not loaded, so machines can not be shown" : "Blueprint placed");
    }

    private void updateOverlays(Minecraft mc, ClientLevel level) {
        for (Saved.Placement p : here()) {
            Overlay o = overlays.get(p);
            if (p == moving) continue;
            if (o == null || !o.in(level)) {
                Blueprint print = read(p.file, false);
                if (print == null) continue;
                if (p.only != null) {
                    if (!p.only.isEmpty()) for (Blueprint.Cell c : print.cells()) if (c.name() != null && !p.only.contains(c.name())) p.hide.add(c.name());
                    p.only = null;
                    saved.save(saveFile);
                }
                o = new Overlay(level, pack, print, new BlockPos(p.x, p.y, p.z), p.turn, saved.floorGap, false);
                overlays.put(p, o);
            }
            o.floor = floor;
            o.hide = p.hide;
            o.hidden = hidden;
            o.lastPercent = saved.showLast ? saved.lastPercent : 0;
            o.update(mc.player.getEyePosition());
        }
    }

    private void tellAboutTarget(Minecraft mc) {
        if (overlays.isEmpty() || !(mc.player.pick(6, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        for (Overlay o : overlays.values()) {
            String text = o.describe(hit.getBlockPos());
            if (text == null) text = o.describe(hit.getBlockPos().relative(hit.getDirection()));
            if (text != null) { say(text); return; }
        }
    }

    Ghosts.Scene scene() {
        ClientLevel level = Minecraft.getInstance().level;
        List<Ghosts.Scene> parts = new ArrayList<>();
        for (Overlay o : overlays.values()) if (o.in(level)) parts.add(o.scene());
        if (preview != null && preview.in(level)) parts.add(preview.scene());
        if (parts.size() == 1) return parts.get(0);
        Ghosts.Scene all = new Ghosts.Scene(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (Ghosts.Scene p : parts) {
            all.ghosts().addAll(p.ghosts());
            all.marks().addAll(p.marks());
            all.frames().addAll(p.frames());
        }
        return all;
    }

    // ---- used by the menu

    List<Saved.Placement> here() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return List.of();
        String server = server(mc), dimension = dimension(mc.level);
        return saved.placements.stream().filter(p -> p.server.equals(server) && p.dimension.equals(dimension)).toList();
    }

    List<Path> files() {
        try (Stream<Path> s = Files.list(folder)) {
            return s.filter(BlueprintMod::isJson).sorted().toList();
        } catch (IOException e) {
            LOG.warn("Could not list {}", folder, e);
            return List.of();
        }
    }

    Path folder() { return folder; }

    void addFiles(List<Path> dropped) {
        for (Path f : dropped) {
            if (!isJson(f)) { say(f.getFileName() + " is not a .json file"); continue; }
            try {
                Blueprint.read(f);
                Path to = folder.resolve(f.getFileName().toString());
                // Never overwrite: a placed blueprint may be using the old file.
                for (int i = 2; Files.exists(to) && Files.mismatch(f, to) != -1; i++) {
                    to = folder.resolve(f.getFileName().toString().replaceFirst("(?i)\\.json$", " (" + i + ").json"));
                }
                if (!Files.exists(to)) Files.copy(f, to);
            } catch (IOException e) {
                say("Could not add " + f.getFileName() + ": " + e.getMessage());
            }
        }
    }

    void startPlacing(String file, int turn) {
        Blueprint print = read(file, true);
        if (print == null) return;
        stopPlacing();
        placing = file; placingPrint = print; placingTurn = turn; placingHide = new java.util.HashSet<>();
        hidden = false;
    }

    void move(Saved.Placement p) {
        if (read(p.file, true) == null) return;
        startPlacing(p.file, p.turn);
        moving = p;
        Overlay old = overlays.remove(p);
        if (old != null) old.remove();
        placingHide = p.hide;
    }

    /** Turns a placed blueprint a quarter around its corner. */
    void turn(Saved.Placement p) {
        p.turn = (p.turn + 1) & 3;
        saved.save(saveFile);
        Overlay o = overlays.remove(p);
        if (o != null) o.remove();
    }

    /** Hides this item of a placed blueprint, or shows it again. null shows everything. */
    void hide(Saved.Placement p, String name) {
        if (name == null) p.hide.clear();
        else if (!p.hide.remove(name)) p.hide.add(name);
        saved.save(saveFile);
    }

    void showList(MenuScreen menu, String file, Saved.Placement placed) {
        Overlay o = placed == null ? null : overlays.get(placed);
        Blueprint print = o == null ? read(file, true) : o.print;
        if (print != null) Minecraft.getInstance().setScreenAndShow(new ShoppingList(menu, this, file, placed, print));
    }

    void remove(Saved.Placement p) {
        saved.placements.remove(p);
        p.manual(false);
        saved.save(saveFile);
        Overlay o = overlays.remove(p);
        if (o != null) o.remove();
        updateFloating();
    }

    void nextGap() {
        saved.floorGap = saved.floorGap >= 10 ? Saved.MIN_GAP : saved.floorGap + 1;
        saved.save(saveFile);
        clearOverlays();
        dropPreview();
    }

    boolean clicks() { return saved.easyPlace && !hidden && placing == null; }

    void switchEasy() {
        saved.easyPlace = !saved.easyPlace;
        saved.save(saveFile);
    }

    /** The missing machines on this line, nearest first. */
    List<Overlay.Target> targets(Vec3 from, Vec3 to, BlockPos beside) {
        List<Overlay.Target> out = new ArrayList<>();
        for (Overlay o : overlays.values()) if (o.in(Minecraft.getInstance().level)) o.targets(from, to, beside, out);
        out.sort(java.util.Comparator.comparingDouble(Overlay.Target::distance));
        return out;
    }

    /** The machines you carry. */
    Map<String, int[]> bag() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return Map.of();
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) items.add(mc.player.getInventory().getItem(i));
        items.add(mc.player.containerMenu.getCarried());
        return PackMap.bag(items);
    }

    boolean floats(String file, Saved.Placement placed) { return placed != null ? placed.floating : file.equals(saved.floating); }

    void setFloat(String file, Saved.Placement placed) {
        if (file != null) saved.listOff = false;
        if (placed == null) saved.floating = file;
        else placed.manual(file != null);
        floatingRead = null;
        saved.save(saveFile);
        updateFloating();
    }

    void switchList() {
        saved.listOff = !saved.listOff;
        for (Saved.Placement p : here()) {
            if (saved.listOff && (p.floating || p.pending)) {
                p.manual(false);
                p.paused = true;
            } else if (!saved.listOff && p.paused) p.manual(true);
        }
        saved.save(saveFile);
        updateFloating();
    }

    /** The key for the list. Without a list it takes the one of a blueprint that stands here. */
    private void pressList() {
        if (!saved.listOff && floating.todo() == null && floating.last().isEmpty()) {
            List<Saved.Placement> here = here();
            if (here.isEmpty()) { say("No list yet: pick one in the menu (" + name(menu) + ")"); return; }
            setFloat(here.get(0).file, here.get(0));
        } else if (saved.listOff && saved.floating == null && here().stream().noneMatch(p -> p.paused) && !here().isEmpty()) {
            Saved.Placement p = here().get(0);
            setFloat(p.file, p);
        } else switchList();
        say(saved.listOff ? "Shopping list off" : "Shopping list on");
        quietUntil = ticks + 30;
    }

    /** Takes over the colours you picked. */
    void recolor() {
        saved.colours.clear();
        for (Tint t : Tint.values()) if (t.now() != t.normal) saved.colours.put(t.name(), Tint.hex(t.now()));
        saved.save(saveFile);
        clearOverlays();
        dropPreview();
    }

    void switchLast() {
        saved.showLast = !saved.showLast;
        saved.save(saveFile);
    }

    /** Steps of 5 from 5 to 50, around the ends. */
    void nextPercent(boolean down) {
        int now = saved.lastPercent;
        saved.lastPercent = down ? now <= 5 ? 50 : (now - 1) / 5 * 5 : now >= 50 ? 5 : now / 5 * 5 + 5;
        saved.save(saveFile);
    }

    private void updateFloating() {
        Minecraft mc = Minecraft.getInstance();
        List<Overlay.Left> left = new ArrayList<>();
        List<ShoppingList.Line> lines = new ArrayList<>();
        Map<String, int[]> carried = null;
        boolean changed = false;
        int lists = 0, selected = -1;
        if (!pack.isEmpty() && mc.player != null) for (Saved.Placement p : here()) {
            Overlay o = overlays.get(p);
            if (o == null || !o.in(mc.level)) continue;
            left.addAll(o.last());
            if (!p.pending && !p.floating) continue;
            int only = o.print.floors() > 1 && floor < o.print.floors() ? floor : -1;
            if (carried == null) carried = bag();
            var rows = o.shopping(carried, only, p.hide);
            boolean placingList = p.pending;
            if (o.decided(only, p.hide, rows)) {
                changed |= p.observe(rows.stream().anyMatch(l -> !l.done()), saved.hideList, ticks);
                if (placingList && p.floating && saved.listOff) {
                    saved.listOff = false;
                    changed = true;
                }
            } else p.completeSince = -1;
            if (p.floating) {
                lines.addAll(rows);
                selected = only;
                lists++;
            }
        }
        if (changed) saved.save(saveFile);
        if (saved.listOff) {
            floating.last(List.of(), pack);
            floating.hide();
            return;
        }
        left.sort(java.util.Comparator.comparingDouble(l -> mc.player.getEyePosition().distanceToSqr(Vec3.atCenterOf(l.at()))));
        floating.last(left, pack);
        String file = saved.floating;
        if (file != null && !pack.isEmpty()) {
            if (!file.equals(floatingRead)) {
                floatingPrint = read(file, false);
                floatingRead = file;
            }
            if (floatingPrint != null) {
                selected = floor < floatingPrint.floors() && floatingPrint.floors() > 1 ? floor : -1;
                lines.addAll(ShoppingList.lines(floatingPrint, null, carried == null ? bag() : carried, selected));
                lists++;
            }
        }
        if (lists == 0) floating.hide();
        else floating.show(lines, pack, selected, lists);
    }

    // ---- helpers

    private Blueprint read(String file, boolean tell) {
        try {
            return Blueprint.read(folder.resolve(file));
        } catch (IOException e) {
            if (tell) say("Can not read " + file + ": " + e.getMessage());
            return null;
        }
    }

    private void clearOverlays() {
        overlays.values().forEach(Overlay::remove);
        overlays.clear();
    }

    private void dropPreview() {
        if (preview != null) preview.remove();
        preview = null;
    }

    private void stopPlacing() {
        dropPreview();
        placing = null;
        placingPrint = null;
        moving = null;
    }

    private static boolean isJson(Path p) { return p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"); }

    private static String name(KeyMapping k) { return k.getTranslatedKeyMessage().getString(); }

    private static String dimension(ClientLevel level) { return level.dimension().identifier().toString(); }

    private static String server(Minecraft mc) {
        ServerData s = mc.getCurrentServer();
        if (s != null) return s.ip.toLowerCase(Locale.ROOT).trim().replaceFirst("\\.?(:25565)?$", "");
        return mc.getSingleplayerServer() == null ? "unknown" : "singleplayer/" + mc.getSingleplayerServer().getWorldData().getLevelName();
    }

    static void say(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        //? if >=26.1 {
        mc.player.sendOverlayMessage(Component.literal(text));
        //?} else {
        /*mc.player.displayClientMessage(Component.literal(text), true);
        *///?}
    }
}

package benjisys.blueprints;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Everything you can change: how it looks, how you build, and the keys. */
final class SettingsScreen extends SteelScreen {
    /** buttons gets the right edge and the top of the row. */
    private record Row(String title, String below, boolean bad, Consumer<int[]> buttons) {}

    private static final String[] TABS = {"Look", "Building", "Keys"};
    private static int tab;
    private final Screen back;
    private final BlueprintMod mod;
    private List<Row> rows = List.of();
    /** Waits for its new key. */
    private KeyMapping waiting;

    SettingsScreen(Screen back, BlueprintMod mod) {
        super("Settings", 28);
        this.back = back; this.mod = mod;
    }

    @Override
    protected void init() {
        rows = switch (tab) { case 0 -> look(); case 1 -> building(); default -> keys(); };
        super.init();
        int at = x + w - 36;
        for (int i = TABS.length - 1; i >= 0; i--) {
            int t = i;
            plate(TABS[i], tab == i ? "button_green" : "button", at -= 56, y + 11, 53, 18, () -> { tab = t; waiting = null; top(); refresh(); });
        }
    }

    private List<Row> look() {
        Saved s = mod.saved;
        List<Row> all = new ArrayList<>();
        for (Tint t : Tint.values()) {
            all.add(new Row(t.title, t.about, false, p -> plate(Tint.hex(t.now()), "button", p[0] - 78, p[1], 78, 18, () -> Minecraft.getInstance().setScreenAndShow(new ColorScreen(this, mod, t))).dot = 0xFF000000 | t.now()));
            if (t != Tint.LAST) continue;
            all.add(new Row("Show the last ones", "See them through blocks", false, p -> toggle(p, "Last ones", s.showLast, mod::switchLast)));
            all.add(new Row("Last ones start at", "Right click goes down", false, p -> plate(s.lastPercent + "% left", "button", p[0] - 78, p[1], 78, 18, () -> { mod.nextPercent(false); refresh(); }).back = () -> { mod.nextPercent(true); refresh(); }));
        }
        return all;
    }

    private List<Row> building() {
        Saved s = mod.saved;
        return List.of(
                new Row("Easy place", "Right click a ghost to place it", false, p -> toggle(p, "Easy place", s.easyPlace, mod::switchEasy)),
                new Row("List on the screen", "The small shopping list while you play", false, p -> toggle(p, "List", !s.listOff, mod::switchList)),
                new Row("Show list when placing", "Open it if something is missing", false, p -> toggle(p, "Show list when placing", s.showList, () -> { s.showList = !s.showList; s.save(mod.saveFile); })),
                new Row("Hide list when you have everything", "Wait a second after the last item", false, p -> toggle(p, "Hide list when you have everything", s.hideList, () -> { s.hideList = !s.hideList; s.save(mod.saveFile); })),
                new Row("Floor height", "Blocks between floors", false, p -> plate(s.floorGap + " blocks", "button", p[0] - 78, p[1], 78, 18, () -> { mod.nextGap(); refresh(); })));
    }

    private List<Row> keys() {
        List<Row> all = new ArrayList<>();
        for (KeyMapping k : mod.keys) {
            String same = same(k);
            all.add(new Row(Component.translatable(name(k)).getString(), same == null ? "" : "Also used for: " + same, same != null, p -> {
                Plate b = plate(k == waiting ? "Press a key" : k.getTranslatedKeyMessage().getString(), k == waiting ? "button_green" : "button", p[0] - 92, p[1], 92, 18, () -> { waiting = k == waiting ? null : k; refresh(); });
                b.back = () -> bind(k, k.getDefaultKey());
            }));
        }
        return all;
    }

    private static String name(KeyMapping k) { return k.getName(); }

    /** What else this key does, or null. */
    private static String same(KeyMapping k) {
        if (k.isUnbound()) return null;
        for (KeyMapping other : Minecraft.getInstance().options.keyMappings) if (other != k && other.same(k)) return Component.translatable(name(other)).getString();
        return null;
    }

    private void toggle(int[] p, String what, boolean on, Runnable run) { plate(what, on ? "button_green" : "button", p[0] - 32, p[1], 32, 18, () -> { run.run(); refresh(); }).enabledState = on; }

    private void bind(KeyMapping k, InputConstants.Key key) {
        k.setKey(key);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        waiting = null;
        refresh();
    }

    /** True when the key was taken for the setting that waits for one. */
    private boolean take(InputConstants.Key key, boolean escape, boolean delete) {
        if (waiting == null) return false;
        if (escape) { waiting = null; refresh(); }
        else bind(waiting, delete ? InputConstants.UNKNOWN : key);
        return true;
    }

    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
        return take(InputConstants.getKey(e), e.key() == InputConstants.KEY_ESCAPE, e.key() == InputConstants.KEY_DELETE) || super.keyPressed(e);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean twice) { return side(e.button()) || super.mouseClicked(e, twice); }
    //?} else {
    /*@Override
    public boolean keyPressed(int key, int scan, int mods) {
        return take(InputConstants.getKey(key, scan), key == InputConstants.KEY_ESCAPE, key == InputConstants.KEY_DELETE) || super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) { return side(button) || super.mouseClicked(x, y, button); }
    *///?}

    /** The left and right button still press what they point at, the others can be a key. */
    private boolean side(int button) {
        return button != InputConstants.MOUSE_BUTTON_LEFT && button != InputConstants.MOUSE_BUTTON_RIGHT && take(InputConstants.Type.MOUSE.getOrCreate(button), false, false);
    }

    @Override
    int rows() { return rows.size(); }

    @Override
    String note() { return ""; }

    @Override
    void buildRow(int row, int x, int y, int w) { rows.get(row).buttons.accept(new int[] {x + w - 5, y + 4}); }

    @Override
    void paintRow(Draw d, int row, int x, int y, int w) {
        Row r = rows.get(row);
        d.sprite("card", x, y, w, 26);
        int room = w - (tab == 1 && row < 4 ? 55 : 112);
        d.text(r.title, x + 9, r.below.isEmpty() ? y + 9 : y + 4, room, WHITE);
        d.text(r.below, x + 9, y + 14, room, r.bad ? 0xFF9A9A : SOFT);
    }

    @Override
    void paintFoot(Draw d) {
        String tip = tab != 2 ? "" : waiting != null ? "Esc cancels, Delete clears the key" : "Click to change, right click to reset";
        d.text(tip, x + 14, footY + 6, w - 90, SOFT);
    }

    @Override
    void buildFoot() { plate("Back", "button", x + w - 72, footY, 62, 20, this::onClose); }

    @Override
    public void onClose() { Minecraft.getInstance().setScreenAndShow(back); }
}

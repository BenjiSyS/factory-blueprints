package benjisys.blueprints;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** All blueprints: the ones standing in this world first, then the files. */
final class MenuScreen extends SteelScreen {
    private record Row(String file, Saved.Placement placed, Blueprint print, String error, ItemStack icon, String below) {}

    private final BlueprintMod mod;
    private List<Row> rows = List.of();
    private int ticks;

    MenuScreen(BlueprintMod mod) {
        super("Factory Blueprints", 32);
        this.mod = mod;
    }

    @Override
    protected void init() {
        load();
        super.init();
        plate("Settings", "button", x + w - 50, y + 11, 18, 18, () -> net.minecraft.client.Minecraft.getInstance().setScreenAndShow(new SettingsScreen(this, mod))).icon = "gear";
    }

    /** Reads the files and counts what is built. Not done while drawing: big blueprints would slow the game down. */
    private void load() {
        List<Row> all = new ArrayList<>();
        for (Saved.Placement p : mod.here()) all.add(row(p.file, p));
        for (Path f : mod.files()) all.add(row(f.getFileName().toString(), null));
        rows = all;
    }

    private Row row(String file, Saved.Placement p) {
        try {
            Blueprint print = Blueprint.read(mod.folder().resolve(file));
            List<ShoppingList.Line> lines = ShoppingList.lines(print, mod.overlays.get(p), java.util.Map.of());
            int need = lines.stream().mapToInt(ShoppingList.Line::need).sum(), done = lines.stream().mapToInt(ShoppingList.Line::placed).sum();
            Blueprint.Cell first = lines.get(0).cell();
            return new Row(file, p, print, null, mod.pack.icon(first.name(), first.mk()), p != null ? done + " of " + need + " built" + (p.hide.isEmpty() ? "" : ", some hidden")
                    : need + " blocks, " + ShoppingList.money(lines.stream().mapToDouble(l -> l.price() * l.need()).sum()));
        } catch (IOException e) {
            return new Row(file, p, null, e instanceof java.nio.file.NoSuchFileException ? "the file is gone" : e.getMessage(), null, "");
        }
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0 && !mod.here().isEmpty()) load();
    }

    @Override
    int rows() { return rows.size(); }

    @Override
    String note() { return "Drag a .json blueprint onto this window"; }

    @Override
    void buildRow(int i, int x, int y, int w) {
        Row r = rows.get(i);
        int right = x + w - 5;
        if (r.placed != null) {
            plate("Remove", "button_red", right -= 46, y + 6, 46, 18, () -> { mod.remove(r.placed); refresh(); });
            if (r.print == null) return;
            plate("Move", "button", right -= 36, y + 6, 34, 18, () -> { onClose(); mod.move(r.placed); });
            plate("Turn", "button", right -= 36, y + 6, 34, 18, () -> mod.turn(r.placed));
        } else {
            if (r.print == null) return;
            plate("Place", "button_green", right -= 46, y + 6, 46, 18, () -> { onClose(); mod.startPlacing(r.file, 0); });
        }
        plate("List", "button", right - 36, y + 6, 34, 18, () -> mod.showList(this, r.file, r.placed));
    }

    @Override
    void paintRow(Draw d, int i, int x, int y, int w) {
        Row r = rows.get(i);
        int room = w - (r.placed != null ? 187 : 115);
        d.sprite("card", x, y, w, 30);
        if (r.print == null) {
            d.text(r.file, x + 8, y + 6, room + 50, WHITE);
            d.text("Can not read: " + r.error, x + 8, y + 17, room + 50, 0xFF8A8A);
            return;
        }
        d.item(r.icon, x + 6, y + 7);
        d.text(r.print.title(), x + 26, y + 6, room, r.placed != null ? GOLD : WHITE);
        d.text(r.below, x + 26, y + 17, room, SOFT);
    }

    @Override
    int foot() { return 58; }

    @Override
    void buildFoot() {
        Saved s = mod.saved;
        int third = (w - 28) / 3, a = x + 10, b = x + 14 + third, c = x + 18 + third * 2, low = footY + 24;
        plate("Easy place: " + (s.easyPlace ? "on" : "off"), s.easyPlace ? "button_green" : "button", a, footY, third, 20, () -> { mod.switchEasy(); refresh(); });
        plate("Show last: " + (s.showLast ? "on" : "off"), s.showLast ? "button_green" : "button", b, footY, third, 20, () -> { mod.switchLast(); refresh(); });
        plate("Last at: " + s.lastPercent + "% left", "button", c, footY, third, 20, () -> { mod.nextPercent(false); refresh(); }).back = () -> { mod.nextPercent(true); refresh(); };
        plate("Open folder", "button", a, low, third, 20, this::openFolder);
        plate("Floor height: " + s.floorGap, "button", b, low, third, 20, () -> { mod.nextGap(); refresh(); });
        plate("Bug / feature", "button", c, low, third, 20, () -> net.minecraft.client.Minecraft.getInstance().setScreenAndShow(new ReportScreen(this)));
    }

    private void openFolder() {
        //? if >=26.3 {
        com.mojang.blaze3d.Blaze3D.openPath(mod.folder());
        //?} else {
        /*net.minecraft.util.Util.getPlatform().openPath(mod.folder());
        *///?}
    }

    @Override
    public void onFilesDrop(List<Path> dropped) {
        mod.addFiles(dropped);
        refresh();
    }
}

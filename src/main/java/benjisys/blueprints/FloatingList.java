package benjisys.blueprints;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The small panel in the bottom right corner while you play: what you still need, or near the end the last machines and where they go. */
final class FloatingList {
    private static final int ROW = 17;
    private List<ShoppingList.Line> todo = List.of();
    private List<Overlay.Left> last = List.of();
    private PackMap pack;
    private boolean on;
    private String title = "";

    void register() {
        Identifier id = Identifier.fromNamespaceAndPath("factoryblueprints", "list");
        //? if >=26.4 {
        /*net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(id, g -> paint(new Draw(g, Minecraft.getInstance().font)));
        *///?} elif >=1.21.6 {
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(id, (g, time) -> paint(new Draw(g, Minecraft.getInstance().font)));
        //?} else {
        /*net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g, time) -> paint(new Draw(g, Minecraft.getInstance().font)));
        *///?}
    }

    private void paint(Draw d) {
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        if (!last.isEmpty() && mc.player != null) paintLast(d, sw, sh, mc.player);
        else if (on) paint(d, sw, sh);
    }

    void hide() { on = false; }

    /** The last machines of blueprints that are nearly done, nearest first. While there are any they take the panel. */
    void last(List<Overlay.Left> left, PackMap icons) {
        last = left;
        pack = icons;
    }

    List<Overlay.Left> last() { return last; }

    void show(List<ShoppingList.Line> lines, PackMap icons, int floor, int lists) {
        title = lists > 1 ? lists + " lists" : floor < 0 ? "Still need" : "Floor " + (floor + 1);
        todo = lines.stream().filter(l -> !l.done()).toList();
        pack = icons;
        on = true;
    }

    /** What the panel lists right now, null when it is off. */
    List<ShoppingList.Line> todo() { return on ? todo : null; }

    // Beside the hotbar, and low enough to stay clear of the server's scoreboard.
    private static int width(int sw) { return Math.clamp((sw - 190) / 2 - 4, 120, 164); }

    private static int fit(int sh) { return Math.clamp((sh / 2 - 84) / ROW, 3, 8); }

    private static void frame(Draw d, String title, String right, int x, int y, int w, int h) {
        d.sprite("window", x, y, w, h);
        d.sprite("stripes", x + 7, y + 7, w - 14, 12);
        d.fill(x + 7, y + 7, d.font().width(title) + 8, 12, 0xFF4A5A6A);
        d.text(title, x + 11, y + 9, w - 20, SteelScreen.GOLD);
        if (!right.isEmpty()) {
            int tw = d.font().width(right);
            d.fill(x + w - 13 - tw, y + 7, tw + 6, 12, 0xFF4A5A6A);
            d.text(right, x + w - 10 - tw, y + 9, tw, SteelScreen.WHITE);
        }
    }

    private void paintLast(Draw d, int sw, int sh, Player player) {
        int w = width(sw), rows = Math.min(fit(sh), last.size()), more = last.size() - rows;
        int h = 34 + rows * ROW + (more > 0 ? 10 : 0), x = sw - w - 3, y = sh - h - (sw - w - 3 < sw / 2 + 91 ? 78 : 3);
        frame(d, "Not placed yet", "" + last.size(), x, y, w, h);
        int ry = y + 22;
        for (Overlay.Left l : last.subList(0, rows)) {
            String where = where(player.position(), player.getYRot(), l.at());
            int nw = d.font().width(where);
            d.item(pack.icon(l.cell().name(), l.cell().mk()), x + 8, ry);
            d.text((l.status() == Overlay.Status.WRONG_DIRECTION ? "Turn " : "") + l.cell().name().replace("Generator", "Gen").replace("Conveyor", "Belt"), x + 26, ry + 4, w - 37 - nw, SteelScreen.WHITE);
            d.text(where, x + w - 9 - nw, ry + 4, nw, Tint.mix(Tint.LAST.now(), 0xFFFFFF, 0.35f));
            ry += ROW;
        }
        if (more > 0) d.text("and " + more + " more", x + 10, ry + 1, w - 18, SteelScreen.SOFT);
    }

    /** Blocks to walk with an arrow seen from where you look, then how far up or down when it is on another floor. */
    static String where(Vec3 from, float yaw, BlockPos at) {
        double dx = at.getX() + 0.5 - from.x, dz = at.getZ() + 0.5 - from.z;
        int up = at.getY() - (int) Math.floor(from.y + 0.01);
        int turn = Math.floorMod(Math.round((Math.toDegrees(Math.atan2(-dx, dz)) - yaw) / 45), 8);
        String floor = Math.abs(up) < 2 ? "" : (up > 0 ? " ▲" : " ▼") + Math.abs(up);
        long far = Math.round(Math.sqrt(dx * dx + dz * dz));
        return far == 0 ? "here" + floor : far + " " + "⬆⬈➡⬊⬇⬋⬅⬉".charAt(turn) + floor;
    }

    private void paint(Draw d, int sw, int sh) {
        int w = width(sw), rows = Math.min(fit(sh), todo.size()), more = todo.size() - rows;
        int h = 34 + Math.max(1, rows) * ROW + (more > 0 ? 10 : 0), x = sw - w - 3, y = sh - h - (sw - w - 3 < sw / 2 + 91 ? 78 : 3);
        frame(d, title, todo.isEmpty() ? "" : ShoppingList.money(todo.stream().mapToDouble(ShoppingList.Line::rest).sum()), x, y, w, h);
        int ry = y + 22;
        if (todo.isEmpty()) d.text("All in your bag", x + 10, ry + 4, w - 18, 0x7CF089);
        for (ShoppingList.Line l : todo.subList(0, rows)) {
            int mk = l.cell().mk();
            String n = (mk > 1 ? (l.left() > 0 ? "Mk" : "to Mk") + mk + " " : "") + (l.left() > 0 ? l.left() : l.low()) + "x";
            int nw = d.font().width(n);
            d.item(pack.icon(l.cell().name(), l.cell().mk()), x + 8, ry);
            d.text(l.cell().name().replace("Generator", "Gen").replace("Conveyor", "Belt"), x + 26, ry + 4, w - 37 - nw, SteelScreen.WHITE);
            d.text(n, x + w - 9 - nw, ry + 4, nw, SteelScreen.GOLD);
            ry += ROW;
        }
        if (more > 0) d.text("and " + more + " more", x + 10, ry + 1, w - 18, SteelScreen.SOFT);
    }
}

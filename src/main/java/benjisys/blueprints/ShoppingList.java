package benjisys.blueprints;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** What to buy for one blueprint. For a placed blueprint it also counts what is standing already. */
final class ShoppingList extends SteelScreen {
    /** placed: standing in the world. got: placed or in your inventory. low: got, but with a level that is too low. price is for one, 0 when unknown. */
    record Line(String name, Blueprint.Cell cell, int need, int placed, int got, int low, double price, double rest) {
        int left() { return need - got; }

        boolean done() { return left() == 0 && low == 0; }
    }

    private static Map<String, List<Double>> prices;
    private final Screen back;
    private final PackMap pack;
    private final BlueprintMod mod;
    private final String file;
    private final Saved.Placement placed;
    private final Blueprint print;
    private List<Line> lines = List.of();
    private String problems = "";
    private int ticks;
    private boolean showing;

    ShoppingList(Screen back, BlueprintMod mod, String file, Saved.Placement placed, Blueprint print) {
        super("Shopping list", 20);
        this.back = back; this.mod = mod; this.pack = mod.pack; this.file = file; this.placed = placed; this.print = print;
        count();
    }

    private void count() {
        Overlay o = mod.overlays.get(placed);
        var hidden = placed == null ? java.util.Set.<String>of() : placed.hide;
        List<Line> all = new ArrayList<>(lines(print, o, mod.bag(), -1, hidden));
        if (!hidden.isEmpty()) for (Line l : lines(print, o, Map.of())) if (hidden.contains(l.cell.name())) all.add(l);
        all.sort(Comparator.comparingDouble((Line l) -> -l.price * l.need).thenComparing(Line::name));
        lines = all;
        int low = lines.stream().mapToInt(Line::low).sum();
        Map<Overlay.Status, Integer> n = o == null ? Map.of() : o.totals();
        int turn = n.getOrDefault(Overlay.Status.WRONG_DIRECTION, 0), way = n.getOrDefault(Overlay.Status.IN_THE_WAY, 0);
        problems = (turn > 0 ? "§c" + turn + " to turn  " : "") + (way > 0 ? "§d" + way + " in the way  " : "") + (low > 0 ? "§e" + low + " to upgrade" : "");
    }

    @Override
    public void tick() {
        if (++ticks % 10 != 0) return;
        List<String> before = lines.stream().map(Line::name).toList();
        count();
        // The buttons go along when a line moves.
        if (showing != mod.floats(file, placed) || placed != null && !before.equals(lines.stream().map(Line::name).toList())) refresh();
    }

    /** bag: what you carry, type to amount per level, see PackMap.bag. */
    static List<Line> lines(Blueprint print, Overlay placed, Map<String, int[]> bag) { return lines(print, placed, bag, -1); }

    /** floor: only this floor, from 0. -1 is all of them. */
    static List<Line> lines(Blueprint print, Overlay placed, Map<String, int[]> bag, int floor) {
        return lines(print, placed, bag, floor, java.util.Set.of());
    }

    static List<Line> lines(Blueprint print, Overlay placed, Map<String, int[]> bag, int floor, java.util.Set<String> hidden) {
        Map<Blueprint.Cell, Integer> standing = placed == null ? Map.of() : placed.standing();
        Map<Blueprint.Cell, Integer> level = new HashMap<>(standing);
        Map<String, int[]> spare = new HashMap<>();
        bag.forEach((k, v) -> spare.put(k, v.clone()));
        List<Blueprint.Cell> want = new ArrayList<>(print.cells().stream().filter(c -> c.name() != null && !hidden.contains(c.name()) && (floor < 0 || c.floor() == floor)).toList());
        want.sort(Comparator.comparingInt((Blueprint.Cell c) -> -c.mk()));
        // First the items with the right level, then whatever lower level is left for the empty places.
        // Nothing of it in the bag is looked up first: that is nearly always so, and a whole plot has thousands of machines.
        for (Blueprint.Cell c : want) if (spare.containsKey(PackMap.type(c.name())) && level.getOrDefault(c, 0) < c.mk()) take(spare.get(PackMap.type(c.name())), c, level, c.mk(), 1);
        for (Blueprint.Cell c : want) if (spare.containsKey(PackMap.type(c.name())) && !level.containsKey(c)) take(spare.get(PackMap.type(c.name())), c, level, c.mk() - 1, -1);
        // Any conveyor will do, the fastest one goes first.
        if (PackMap.BELTS.stream().anyMatch(spare::containsKey)) for (Blueprint.Cell c : want) if (PackMap.BELTS.contains(PackMap.type(c.name())))
            for (int i = PackMap.BELTS.size() - 1; i >= 0 && !level.containsKey(c); i--) take(spare.get(PackMap.BELTS.get(i)), c, level, 1, -1);
        Map<String, Double> rest = new HashMap<>();
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, Blueprint.Cell> sample = new LinkedHashMap<>();
        for (Blueprint.Cell c : want) {
            String name = c.name() + (c.mk() > 1 ? " Mk" + c.mk() : "");
            int[] n = counts.computeIfAbsent(name, k -> new int[4]);
            int have = level.getOrDefault(c, 0);
            n[0]++;
            if (standing.containsKey(c)) n[1]++;
            if (have > 0) n[2]++;
            if (have > 0 && have < c.mk()) n[3]++;
            rest.merge(name, Math.max(0, price(c.name(), c.mk()) - (have > 0 ? price(c.name(), Math.min(have, c.mk())) : 0)), Double::sum);
            sample.put(name, c);
        }
        List<Line> out = new ArrayList<>();
        counts.forEach((name, n) -> out.add(new Line(name, sample.get(name), n[0], n[1], n[2], n[3], price(sample.get(name).name(), sample.get(name).mk()), rest.get(name))));
        out.sort(Comparator.comparingDouble((Line l) -> -l.price * l.need).thenComparing(Line::name));
        return out;
    }

    private static void take(int[] spare, Blueprint.Cell c, Map<Blueprint.Cell, Integer> level, int from, int step) {
        if (spare == null) return;
        for (int l = from; l >= 1 && l < spare.length; l += step) {
            if (spare[l] == 0) continue;
            spare[l]--;
            level.put(c, l);
            return;
        }
    }

    static double price(String name, int mk) {
        if (prices == null) {
            try (Reader in = new InputStreamReader(ShoppingList.class.getResourceAsStream("/assets/factoryblueprints/prices.json"), StandardCharsets.UTF_8)) {
                prices = new Gson().fromJson(in, new TypeToken<Map<String, List<Double>>>() {}.getType());
            } catch (Exception e) {
                BlueprintMod.LOG.error("Could not read the prices", e);
                prices = Map.of();
            }
        }
        List<Double> p = prices.get(name);
        return p == null || mk < 1 || mk > p.size() || p.get(mk - 1) == null ? 0 : p.get(mk - 1);
    }

    static String money(double v) {
        String[] units = {"", "K", "M", "B", "T", "Qa"};
        int u = 0;
        while (v >= 1000 && u < units.length - 1) { v /= 1000; u++; }
        return "$" + String.format(Locale.ROOT, "%.2f", v).replaceAll("\\.?0+$", "") + units[u];
    }

    @Override
    int rows() { return lines.size(); }

    @Override
    String note() { return "Nothing to buy"; }

    @Override
    void buildRow(int row, int x, int y, int w) {
        if (placed == null) return;
        String name = lines.get(row).cell.name();
        boolean off = placed.hide.contains(name);
        plate(off ? "Hidden" : "Hide", off ? "button_green" : "button", x + w - 53, y + 2, 51, 15, () -> { mod.hide(placed, name); count(); refresh(); });
    }

    @Override
    void paintRow(Draw d, int i, int x, int y, int w) {
        Line l = lines.get(i);
        boolean done = l.done();
        boolean off = placed != null && placed.hide.contains(l.cell.name());
        int color = off ? 0x7E8BA0 : done ? 0x7CF089 : WHITE;
        d.sprite("card", x, y, w, 19);
        if (placed != null) w -= 53;
        d.item(pack.icon(l.cell.name(), l.cell.mk()), x + 5, y + 1);
        if (w < 270) {
            String count = l.got + "/" + l.need;
            int right = x + w - 6, split = right - d.font().width(count);
            d.text(l.name, x + 25, y + 1, split - x - 29, color);
            d.text(count, split, y + 1, right - split, color);
            d.text(done ? "done" : (l.left() > 0 ? "buy " + l.left() : "raise " + l.low) + "  " + (l.price == 0 ? "?" : money(l.rest)), x + 25, y + 10, w - 31, done || off ? color : GOLD);
            return;
        }
        int c1 = x + w * 50 / 100, c2 = x + w * 69 / 100;
        d.text(l.name, x + 25, y + 6, c1 - x - 28, color);
        d.text(l.got + " of " + l.need, c1, y + 6, c2 - c1 - 3, color);
        d.text(done ? "done" : (l.left() > 0 ? "buy " + l.left() + "  " : "raise " + l.low + "  ") + (l.price == 0 ? "?" : money(l.rest)), c2, y + 6, x + w - c2 - 5, done || off ? color : GOLD);
    }

    @Override
    void buildFoot() {
        boolean on = mod.floats(file, placed);
        showing = on;
        plate(on ? "Stop float" : "Float", on ? "button_red" : "button_green", x + w - 72, footY, 62, 20, () -> { mod.setFloat(on ? null : file, placed); refresh(); });
        plate("Back", "button", x + w - 122, footY, 46, 20, this::onClose);
        if (some()) plate("Show all", "button_green", x + w - 180, footY, 54, 20, () -> { mod.hide(placed, null); count(); refresh(); });
    }

    /** Some items of this blueprint are hidden in the world. */
    private boolean some() { return placed != null && !placed.hide.isEmpty(); }

    @Override
    void paintFoot(Draw d) {
        int room = w - (some() ? 200 : 142);
        var visible = lines.stream().filter(l -> placed == null || !placed.hide.contains(l.cell.name())).toList();
        double all = visible.stream().mapToDouble(l -> l.price * l.need).sum(), rest = visible.stream().mapToDouble(l -> l.rest).sum();
        String total = "Total " + money(all), buy = "Buy " + money(rest);
        if (d.font().width(total + "   " + buy) > room) {
            d.text(problems.isEmpty() ? total : problems, x + 14, footY + 1, room, WHITE);
            d.text(buy, x + 14, footY + 12, room, GOLD);
            return;
        }
        d.text(total + "   " + buy, x + 14, problems.isEmpty() ? footY + 6 : footY + 1, room, GOLD);
        d.text(problems, x + 14, footY + 12, room, WHITE);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreenAndShow(back); }
}

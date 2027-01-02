package benjisys.blueprints;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws one blueprint in the world and compares it with the blocks that are there. */
final class Overlay {
    enum Status { MISSING, RIGHT, CHECK_DIRECTION, WRONG_DIRECTION, IN_THE_WAY, EMPTY }

    private static final int GREEN = 0x4CE05A, GREY = 0xB0B0B0;
    static final String[] SIDES = {"north", "east", "south", "west"};
    private static final double LABEL_SHOW = 6, LABEL_HIDE = 7.5;
    /** Ticks a new block may look wrong before it gets a frame, and how long the plain block of the right machine may. A slow server shows the machine late. */
    private static final int SETTLE = 30, PATIENCE = 1200;
    /** From this many spots on, those further away than NEAR are looked at every STEPS ticks. */
    private static final int MANY = 2000, NEAR = 16, STEPS = 8;

    /** A machine that still has to be placed. dir is -1 when it has none. */
    record Target(BlockPos at, String type, String name, int mk, int dir, double distance) {}

    /** A machine that is not standing right yet. */
    record Left(BlockPos at, Blueprint.Cell cell, Status status) {}

    private static final class Spot {
        final Blueprint.Cell cell;
        final int dx, dz, dir, dir2;
        final String type;
        Status status;
        Entity label;
        double labelY;
        Ghosts.Ghost ghost;
        Ghosts.Frame frame;
        /** The block seen here last, and since when. */
        BlockState here;
        int since;
        boolean hidden;
        /** Drawn as one of the last ones. */
        boolean last;
        /** On another floor than the chosen one or one of the hidden items, so not drawn. */
        boolean faded;
        /** Level of the right machine standing here, 0 when there is none. */
        int level;
        final List<Ghosts.Mark> marks = new ArrayList<>(2);
        BlockPos at;

        Spot(Blueprint.Cell c, int turn) {
            cell = c;
            int x = c.x(), z = c.z();
            for (int i = 0; i < turn; i++) { int old = x; x = -z; z = old; }
            dx = x; dz = z;
            dir = (c.dir() + turn) & 3; dir2 = (c.dir2() + turn) & 3;
            type = c.name() == null ? null : PackMap.type(c.name());
            if (Big.of(c.name()) == null) return;
            List<int[]> all = Big.covers(c.name(), dir);
            corner = new BlockPos(all.stream().mapToInt(b -> b[0]).min().orElse(0), 0, all.stream().mapToInt(b -> b[1]).min().orElse(0));
            wide = all.stream().mapToInt(b -> b[0]).max().orElse(0) - corner.getX() + 1;
            deep = all.stream().mapToInt(b -> b[1]).max().orElse(0) - corner.getZ() + 1;
        }

        /** The corner with the lowest x and z of the blocks it stands on, seen from its own, and how many those are each way. */
        BlockPos corner = BlockPos.ZERO;
        int wide = 1, deep = 1;

        boolean glass() { return PackMap.GLASS.equals(type); }
    }

    final Blueprint print;
    private final ClientLevel level;
    private final PackMap pack;
    private final int gap;
    private final boolean preview;
    private final List<Spot> spots = new ArrayList<>();
    private BlockPos origin;
    /** At this many percent left or less, what is left glows red through everything. 0 is never. */
    int lastPercent;
    /** The only floor to show, from 0. -1 is all of them. */
    int floor = -1;
    /** Names of the items not to show. */
    Set<String> hide = new HashSet<>();
    /** Still compares, but draws nothing. */
    boolean hidden;
    private int ticks;
    private int revision, counted = -1, countedFloor;
    private Map<String, int[]> countedBag = Map.of();
    private java.util.Set<String> countedHide = java.util.Set.of();
    private List<ShoppingList.Line> shopping;

    List<ShoppingList.Line> shopping(Map<String, int[]> bag, int only, java.util.Set<String> hiddenKinds) {
        if (revision != counted || countedFloor != only || !countedHide.equals(hiddenKinds) || countedBag.size() != bag.size()
                || bag.entrySet().stream().anyMatch(e -> !java.util.Arrays.equals(e.getValue(), countedBag.get(e.getKey())))) {
            counted = revision;
            countedFloor = only;
            countedHide = java.util.Set.copyOf(hiddenKinds);
            countedBag = bag;
            shopping = ShoppingList.lines(print, this, bag, only, countedHide);
        }
        return shopping;
    }

    boolean decided(int only, java.util.Set<String> hiddenKinds, List<ShoppingList.Line> rows) {
        // Unread cells might all be built. Open only when even that would leave a shortage.
        int left = 0;
        for (ShoppingList.Line row : rows) left += row.left();
        if (left == 0) return true;
        for (Spot s : spots) if (s.type != null && s.status == null && (only < 0 || s.cell.floor() == only)
                && !hiddenKinds.contains(s.cell.name()) && --left == 0) return false;
        return true;
    }
    /** What the spots looked like together when they were all looked at last. */
    private String looks = "";
    private List<Left> left = List.of();
    private Ghosts.Scene scene;

    Overlay(ClientLevel level, PackMap pack, Blueprint print, BlockPos origin, int turn, int gap, boolean preview) {
        this.level = level; this.pack = pack; this.print = print; this.origin = origin; this.gap = gap; this.preview = preview;
        for (Blueprint.Cell c : print.cells()) spots.add(new Spot(c, turn));
        place();
    }

    boolean in(ClientLevel other) { return level == other; }

    BlockPos origin() { return origin; }

    void moveTo(BlockPos to) {
        if (to.equals(origin)) return;
        origin = to;
        place();
        for (Spot s : spots) {
            if (s.ghost != null) s.ghost = new Ghosts.Ghost(s.ghost.state(), s.at, s.ghost.color(), s.ghost.big());
            s.marks.replaceAll(m -> new Ghosts.Mark(s.at, m.x(), m.y(), m.z(), m.dir(), m.color(), m.size()));
        }
        scene = null;
    }

    private void place() {
        for (Spot s : spots) s.at = origin.offset(s.dx, s.cell.floor() * gap - (s.glass() ? 1 : 0), s.dz);
    }

    void remove() {
        for (Spot s : spots) clear(s);
    }

    /** Looks at the cells again and redraws the ones that changed. Called every tick. */
    void update(Vec3 eye) {
        ticks++;
        countLeft();
        boolean last = !left.isEmpty();
        String together = last + "/" + hidden + "/" + floor + "/" + hide;
        boolean all = spots.size() < MANY || !together.equals(looks);
        looks = together;
        for (int i = 0; i < spots.size(); i++) {
            Spot s = spots.get(i);
            BlockPos at = s.at;
            double distance = eye.distanceToSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
            if (!all && s.status != null && distance > NEAR * NEAR && (i + ticks) % STEPS != 0) continue;
            if (!preview && !level.hasChunkAt(at)) {
                if (faded(s) && !s.faded) {
                    s.faded = true;
                    clear(s);
                }
                continue;
            }
            BlockState state = level.getBlockState(at);
            PackMap.Machine m = state.isAir() ? null : pack.at(state);
            boolean other = state != s.here;
            if (other) {
                // What stood here before you came gets its frame at once.
                s.since = s.here == null ? ticks - PATIENCE : ticks;
                s.here = state;
            }
            // The lowest glass of a preview lies in the ground you point at.
            Status now = !preview || s.type == null ? check(s, state) : s.glass() && s.cell.floor() == 0 ? Status.RIGHT : Status.MISSING;
            boolean faded = faded(s);
            int have = now == Status.RIGHT || now == Status.CHECK_DIRECTION || now == Status.WRONG_DIRECTION ? m == null || PackMap.BELTS.contains(s.type) ? s.cell.mk() : m.mk() : 0;
            // Only what changed is drawn again, so nothing blinks while you walk.
            if (now != s.status || now == Status.IN_THE_WAY && other || hidden != s.hidden || have != s.level || last != s.last && (now == Status.MISSING || now == Status.WRONG_DIRECTION || now == Status.IN_THE_WAY) || faded != s.faded) {
                s.last = last;
                s.faded = faded;
                if (s.level != have) revision++;
                s.level = have;
                s.status = now;
                s.hidden = hidden;
                clear(s);
                draw(s);
            }
            if (!preview) label(s, at, Math.sqrt(distance));
        }
    }

    /** A block that was just placed gets a moment before it counts as wrong: a slow server shows the machine late. */
    private Status check(Spot s, BlockState state) {
        Status now = compare(s, state);
        if (s.type == null || now != Status.IN_THE_WAY && now != Status.WRONG_DIRECTION) return now;
        int age = ticks - s.since;
        if (pack.at(state) == null && pack.plain(s.cell.name(), s.cell.mk(), state)) return age < PATIENCE ? Status.RIGHT : now;
        return age < SETTLE && s.status != Status.IN_THE_WAY && s.status != Status.WRONG_DIRECTION ? Status.RIGHT : now;
    }

    private Status compare(Spot s, BlockState state) {
        if (s.type == null) return state.isAir() ? Status.EMPTY : Status.IN_THE_WAY;
        if (state.isAir()) return Status.MISSING;
        if (s.glass()) return Status.RIGHT;
        PackMap.Machine m = pack.at(state);
        if (m == null) return pack.directions(s.type, s.cell.mk()) == 0 ? Status.CHECK_DIRECTION : Status.IN_THE_WAY;
        // "belt" is a stopped conveyor of any speed.
        boolean same = PackMap.fits(s.type, m.type()) || PackMap.BELTS.contains(s.type) && m.type().equals("belt");
        if (!same) return Status.IN_THE_WAY;
        if (!hasDirection(s)) return s.type.equals("splitter") ? Status.CHECK_DIRECTION : Status.RIGHT;
        int known = pack.directions(m.type(), m.mk());
        if (known >= 4) return m.dir() == s.dir ? Status.RIGHT : Status.WRONG_DIRECTION;
        if (known >= 2 && ((m.dir() ^ s.dir) & 1) != 0) return Status.WRONG_DIRECTION;
        return Status.CHECK_DIRECTION;
    }

    private static boolean hasDirection(Spot s) {
        return switch (s.type) { case "seller", "booster", "lift", "dropper", "splitter", PackMap.GLASS -> false; default -> true; };
    }

    private boolean faded(Spot s) { return floor >= 0 && floor < print.floors() && s.cell.floor() != floor || !hide.isEmpty() && hide.contains(s.cell.name()); }

    private void draw(Spot s) {
        if (hidden || s.faded) return;
        if (s.status == Status.EMPTY) {
            s.marks.add(new Ghosts.Mark(s.at, 0.5f, 0.04f, 0.5f, -1, GREY, 2));
            return;
        }
        int color = color(s);
        float top = 1;
        if (s.type != null) {
            top = Math.max(0.55f, pack.height(s.type, s.cell.mk()));
            if (s.status == Status.MISSING) {
                BlockState ghost = pack.show(s.type, s.cell.mk(), s.dir);
                s.ghost = new Ghosts.Ghost(ghost == null ? glass("yellow") : ghost, s.at, s.last ? Ghosts.last() : Ghosts.normal(), pack.big(s.cell) ? new Ghosts.Thing(s.cell.name(), s.dir) : null);
                if (s.last) s.frame = new Ghosts.Frame(s.at.offset(s.corner), s.wide, s.deep, top, Tint.LAST.now(), true);
            }
        }
        if (s.status == Status.WRONG_DIRECTION || s.status == Status.IN_THE_WAY) {
            PackMap.Machine m = pack.at(s.here);
            // As high as what stands there now.
            top = m == null ? 1 : Math.max(0.55f, pack.height(m.type(), m.mk()));
            s.frame = new Ghosts.Frame(s.at, 1, 1, top, color, s.last);
        }
        double y = Math.max(top, s.status == Status.MISSING ? 0 : 1) + 0.12;
        s.labelY = y + 0.25;
        // A machine that stands right needs no arrow. It comes back when you take the machine away.
        if (s.type != null && s.status != Status.RIGHT) {
            if (hasDirection(s)) arrow(s, color, s.dir, y);
            if (s.type.equals("splitter")) { arrow(s, color, s.dir, y); arrow(s, color, s.dir2, y); }
        }
    }

    private void label(Spot s, BlockPos at, double distance) {
        boolean wanted = !hidden && !s.faded && !s.glass() && (s.status != Status.RIGHT || low(s)) && s.status != Status.EMPTY && distance < (s.label == null ? LABEL_SHOW : LABEL_HIDE);
        if (wanted == (s.label != null && !s.label.isRemoved())) return;
        if (s.label != null) s.label.discard();
        s.label = null;
        if (!wanted) return;
        s.label = Marker.label(level, label(s), color(s));
        put(s.label, at, new Vec3(0, s.labelY, 0));
        level.addEntity(s.label);
    }

    private static boolean low(Spot s) { return s.level > 0 && s.level < s.cell.mk(); }

    /** A conveyor that works here but is slower than the planned one. */
    private boolean slow(Spot s) {
        PackMap.Machine m = s.here == null ? null : pack.at(s.here);
        int have = m == null ? -1 : PackMap.BELTS.indexOf(m.type());
        return have >= 0 && have < PackMap.BELTS.indexOf(s.type);
    }

    private static int color(Spot s) {
        if (s.last && s.status == Status.MISSING) return Tint.LAST.now();
        return switch (s.status) {
            case RIGHT -> GREEN; case WRONG_DIRECTION -> Tint.TURN.now(); case IN_THE_WAY -> Tint.WRONG.now(); case CHECK_DIRECTION -> Tint.CHECK.now(); default -> Tint.ARROW.now();
        };
    }

    /** Everything to draw. Made again only after something changed. */
    Ghosts.Scene scene() {
        if (scene != null) return scene;
        scene = new Ghosts.Scene(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (Spot s : spots) {
            if (s.ghost != null) scene.ghosts().add(s.ghost);
            if (s.frame != null) scene.frames().add(s.frame);
            scene.marks().addAll(s.marks);
        }
        return scene;
    }

    private static BlockState glass(String color) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(color + "_stained_glass")).defaultBlockState();
    }

    private void arrow(Spot s, int color, int dir, double y) {
        float push = s.type.equals("splitter") ? 0.25f : 0;
        s.marks.add(new Ghosts.Mark(s.at, 0.5f + (dir == 1 ? push : dir == 3 ? -push : 0), (float) y, 0.5f + (dir == 2 ? push : dir == 0 ? -push : 0), dir, color, push > 0 ? 2 : 3.2f));
    }

    private String label(Spot s) {
        if (s.type == null) return "Leave empty\nRemove " + name(s.here);
        String name = s.cell.name() + (s.cell.mk() > 1 ? " Mk" + s.cell.mk() : "") + (s.cell.recipe().isEmpty() ? "" : "\n" + s.cell.recipe());
        if (low(s)) name = "Upgrade from Mk" + s.level + "\n" + name;
        if (slow(s)) name += "\nSlower than planned: " + name(s.here);
        return switch (s.status) {
            case WRONG_DIRECTION -> "Turn to " + SIDES[s.dir] + "\n" + name;
            case IN_THE_WAY -> "Wrong block: " + name(s.here) + "\nNeeds " + name;
            case CHECK_DIRECTION -> name + "\nCheck the arrow yourself";
            default -> name;
        };
    }

    /** One line about the cell at this block, or null when it is not part of the blueprint. */
    String describe(BlockPos at) {
        for (Spot s : spots) {
            if (!s.at.equals(at) || s.status == null || s.faded || s.glass() || s.status == Status.EMPTY || s.status == Status.RIGHT && !low(s) && !slow(s)) continue;
            return label(s).replace("\n", " | ") + (s.type != null && hasDirection(s) ? " | pushes " + SIDES[s.dir] : "");
        }
        return null;
    }

    /** The missing machines on this line. Missing glass at beside, where a normal click would build, has distance 0. */
    void targets(Vec3 from, Vec3 to, BlockPos beside, List<Target> out) {
        for (Spot s : spots) {
            // Where the server wants the click for a big machine is not known, so those are placed by hand.
            if (s.type == null || s.faded || Big.of(s.cell.name()) != null) continue;
            BlockPos at = s.at;
            if (s.glass() && at.equals(beside) && level.getBlockState(at).isAir()) {
                out.add(new Target(at, s.type, s.cell.name(), s.cell.mk(), -1, 0));
                continue;
            }
            // A machine of a tower waits for its glass, so it is not in the way while you build that.
            if (print.floors() > 1 && !s.glass() && level.getBlockState(at.below()).isAir()) continue;
            AABB box = new AABB(at).setMaxY(at.getY() + Math.clamp(pack.height(s.type, s.cell.mk()), 0.1f, 1f));
            Vec3 hit = box.clip(from, to).orElse(null);
            if (hit == null || !level.getBlockState(at).isAir()) continue;
            out.add(new Target(at, s.type, s.cell.name(), s.cell.mk(), hasDirection(s) ? s.dir : -1, from.distanceTo(hit)));
        }
    }

    /** What is left, once it is few enough. Empty before that and when all is done. */
    List<Left> last() {
        countLeft();
        return left;
    }

    private void countLeft() {
        left = List.of();
        if (preview || lastPercent == 0) return;
        List<Spot> open = new ArrayList<>();
        int all = 0;
        for (Spot s : spots) {
            if (s.type == null || faded(s)) continue;
            all++;
            if (s.status != Status.RIGHT && s.status != Status.CHECK_DIRECTION) open.add(s);
        }
        if (open.size() * 100 <= all * lastPercent) left = open.stream().map(s -> new Left(s.at, s.cell, s.status)).toList();
    }

    /** How many cells have each status. */
    Map<Status, Integer> totals() {
        Map<Status, Integer> n = new EnumMap<>(Status.class);
        for (Spot s : spots) if (s.status != null) n.merge(s.status, 1, Integer::sum);
        return n;
    }

    /** Level of the right machine on each cell, even if it still has to be turned. Cells without one are left out. */
    Map<Blueprint.Cell, Integer> standing() {
        Map<Blueprint.Cell, Integer> out = new HashMap<>();
        for (Spot s : spots) if (s.level > 0) out.put(s.cell, s.level);
        return out;
    }

    private String name(BlockState state) {
        PackMap.Machine m = pack.at(state);
        return m == null ? state.getBlock().getName().getString() : switch (m.type()) {
            case "furnace" -> "Smelter"; case "alloyer" -> "Alloy Furnace"; case "cutter" -> "Gem Cutter"; case "debris" -> "Netherite Generator";
            default -> Character.toUpperCase(m.type().charAt(0)) + m.type().substring(1).replace('_', ' ');
        };
    }

    private static void put(Entity e, BlockPos at, Vec3 offset) {
        e.setPos(at.getX() + 0.5 + offset.x, at.getY() + offset.y, at.getZ() + 0.5 + offset.z);
        e.setOldPosAndRot();
    }

    private void clear(Spot s) {
        scene = null;
        s.marks.clear();
        if (s.label != null) s.label.discard();
        s.label = null;
        s.ghost = null;
        s.frame = null;
    }
}

package benjisys.blueprints;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Reads the server's resource pack to learn which block state is which machine and which way it faces.
 * The server gives every machine, level and direction its own block state, so this is exact.
 */
final class PackMap {
    /** type is the pack's own name, for example furnace for a Smelter. */
    record Machine(String type, int mk, int dir, boolean plain) {}

    record Item(String type, int mk) {}

    /** Plain vanilla glass, the floors of a tower. The pack knows nothing about it. */
    static final String GLASS = "glass";

    static final List<String> BELTS = List.of("conveyor", "fast_conveyor", "express_conveyor", "hyper_conveyor", "warp_conveyor", "light_conveyor");

    /** Whether a machine of this type may stand where that one is planned: any conveyor does for a conveyor. */
    static boolean fits(String planned, String type) { return type.equals(planned) || BELTS.contains(planned) && BELTS.contains(type); }

    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("Netherite Generator", "debris"), Map.entry("Smelter", "furnace"), Map.entry("Alloy Furnace", "alloyer"),
            Map.entry("Gem Cutter", "cutter"), Map.entry("Mega Builder", "mega"), Map.entry("Particle Collider", "collider"),
            Map.entry("Quantum Printer", "printer"), Map.entry("Reality Engine", "reality"), Map.entry("Lightspeed Conveyor", "light_conveyor"));
    private static final Pattern BELT = Pattern.compile("(stopped_)?((?:[a-z]+_)?conveyor|belt)((?:_left|_right|_back)*)(?:_\\d+)?");
    private static final Pattern LEVEL = Pattern.compile("(.+?)_(\\d+)");

    private final Map<BlockState, Machine> machines = new HashMap<>();
    private final Map<String, Integer> directions = new HashMap<>();
    private final Map<String, ItemStack> icons = new HashMap<>();
    private final Map<String, Float> heights = new HashMap<>();

    private static final Map<String, String> TYPES = new java.util.concurrent.ConcurrentHashMap<>();

    static String type(String siteName) {
        String known = NAMES.get(siteName);
        return known != null ? known : TYPES.computeIfAbsent(siteName, n -> n.replace(" Generator", "").toLowerCase(Locale.ROOT).replace(' ', '_'));
    }

    static PackMap load() {
        PackMap map = new PackMap();
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        Map<String, Set<Integer>> seen = new HashMap<>();
        for (Map.Entry<Identifier, Resource> e : rm.listResources("blockstates", id -> id.getNamespace().equals("minecraft") && id.getPath().endsWith(".json")).entrySet()) {
            if (e.getValue().sourcePackId().equals("vanilla")) continue;
            String path = e.getKey().getPath();
            Identifier id = Identifier.fromNamespaceAndPath("minecraft", path.substring("blockstates/".length(), path.length() - 5));
            if (!BuiltInRegistries.BLOCK.containsKey(id)) continue;
            Block block = BuiltInRegistries.BLOCK.getValue(id);
            try (Reader in = e.getValue().openAsReader()) {
                JsonObject variants = JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("variants");
                if (variants == null) continue;
                for (Map.Entry<String, JsonElement> v : variants.entrySet()) {
                    JsonObject m = (v.getValue().isJsonArray() ? v.getValue().getAsJsonArray().get(0) : v.getValue()).getAsJsonObject();
                    String model = m.get("model").getAsString();
                    if (!model.startsWith("factorymc:block/")) continue;
                    // Models face south when they are not turned.
                    Machine machine = parse(model.substring("factorymc:block/".length()), (2 + (m.has("y") ? m.get("y").getAsInt() / 90 : 0)) & 3);
                    for (BlockState s : states(block, v.getKey())) map.machines.put(s, machine);
                    seen.computeIfAbsent(machine.type + machine.mk, k -> new HashSet<>()).add(machine.dir);
                    if (machine.plain) map.heights.computeIfAbsent(machine.type + machine.mk, k -> height(rm, model));
                }
            } catch (Exception ex) {
                BlueprintMod.LOG.warn("Skipping {}: {}", path, ex.toString());
            }
        }
        for (String name : Big.ALL.keySet()) {
            JsonObject shape = thing(type(name));
            if (shape != null) map.heights.put(type(name) + 1, size(shape, 1) * scale(name, shape) / 16);
        }
        map.readIcons(rm);
        seen.forEach((k, v) -> map.directions.put(k, v.size()));
        return map;
    }

    /** The server's own inventory picture of a machine. */
    ItemStack icon(String siteName, int mk) {
        String t = type(siteName);
        if (t.equals(GLASS)) return new ItemStack(Items.GLASS);
        for (String key : new String[] {t + "_" + mk, "gen_" + t, t}) {
            ItemStack s = icons.get(key);
            if (s != null) return s;
        }
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("paper")));
    }

    /** Whether this is the block the game itself puts down for the machine's item, before the server turns it into the machine. */
    boolean plain(String siteName, int mk, BlockState state) {
        return icon(siteName, mk).getItem() instanceof BlockItem b && state.is(b.getBlock());
    }

    /** Which machine this item is, or null. */
    static Item item(ItemStack s) {
        CustomModelData data = s.get(DataComponents.CUSTOM_MODEL_DATA);
        if (data == null || data.strings().isEmpty() || !data.strings().get(0).startsWith("factorymc:")) return s.is(Items.GLASS) ? new Item(GLASS, 1) : null;
        String key = data.strings().get(0).substring("factorymc:".length()).replaceFirst("^gen_", "");
        Matcher l = LEVEL.matcher(key);
        return l.matches() && l.group(2).length() == 1 ? new Item(l.group(1), Integer.parseInt(l.group(2))) : new Item(key, 1);
    }

    /** Machines among these items: type to how many of each level. */
    static Map<String, int[]> bag(Iterable<ItemStack> items) {
        Map<String, int[]> out = new HashMap<>();
        for (ItemStack s : items) {
            Item m = item(s);
            if (m != null) out.computeIfAbsent(m.type, k -> new int[10])[m.mk] += s.getCount();
        }
        return out;
    }

    private void readIcons(ResourceManager rm) {
        for (Map.Entry<Identifier, Resource> e : rm.listResources("items", id -> id.getNamespace().equals("minecraft") && id.getPath().endsWith(".json")).entrySet()) {
            if (e.getValue().sourcePackId().equals("vanilla")) continue;
            String path = e.getKey().getPath();
            Identifier id = Identifier.fromNamespaceAndPath("minecraft", path.substring("items/".length(), path.length() - 5));
            if (!BuiltInRegistries.ITEM.containsKey(id)) continue;
            try (Reader in = e.getValue().openAsReader()) {
                JsonObject model = JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("model");
                if (model == null || !model.has("cases")) continue;
                for (JsonElement c : model.getAsJsonArray("cases")) {
                    JsonElement when = c.getAsJsonObject().get("when");
                    if (!when.isJsonPrimitive() || !when.getAsString().startsWith("factorymc:")) continue;
                    ItemStack s = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
                    s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(when.getAsString()), List.of()));
                    icons.put(when.getAsString().substring("factorymc:".length()), s);
                }
            } catch (Exception ex) {
                BlueprintMod.LOG.warn("Skipping {}: {}", path, ex.toString());
            }
        }
    }

    private static Machine parse(String model, int dir) {
        Matcher b = BELT.matcher(model);
        if (b.matches()) return new Machine(b.group(2), 1, dir, b.group(1) == null && b.group(3).isEmpty());
        Matcher l = LEVEL.matcher(model);
        return l.matches() ? new Machine(l.group(1), Integer.parseInt(l.group(2)), dir, true) : new Machine(model, 1, dir, true);
    }

    /** The model of a big machine. The pack has no block for it: the server shows it as an item. Null when the pack has none. */
    static JsonObject thing(String type) {
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(Identifier.fromNamespaceAndPath("factorymc", "models/item/thing/" + type + "_1.json"))) {
            JsonObject shape = JsonParser.parseReader(in).getAsJsonObject();
            return shape.has("elements") && size(shape, 0) > 0 ? shape : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** How much larger than its file a big machine is, so that it fills the blocks it stands on. */
    static float scale(String siteName, JsonObject shape) { return Big.of(siteName).wide() * 16 / size(shape, 0); }

    static float size(JsonObject shape, int axis) { return edge(shape, axis, "to") - edge(shape, axis, "from"); }

    /** The lowest from or the highest to of all boxes. */
    static float edge(JsonObject shape, int axis, String corner) {
        float out = corner.equals("to") ? Float.NEGATIVE_INFINITY : Float.POSITIVE_INFINITY;
        for (JsonElement e : shape.getAsJsonArray("elements")) {
            float v = e.getAsJsonObject().getAsJsonArray(corner).get(axis).getAsFloat();
            out = corner.equals("to") ? Math.max(out, v) : Math.min(out, v);
        }
        return out;
    }

    private static float height(ResourceManager rm, String model) {
        float top = 0;
        try (Reader in = rm.openAsReader(Identifier.parse(model.replace(":", ":models/") + ".json"))) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("elements")) {
                top = Math.max(top, e.getAsJsonObject().getAsJsonArray("to").get(1).getAsFloat() / 16);
            }
        } catch (Exception e) {
            return 1;
        }
        return Math.min(top, 3);
    }

    private static List<BlockState> states(Block block, String key) {
        List<BlockState> out = new ArrayList<>(block.getStateDefinition().getPossibleStates());
        for (String part : key.split(",")) {
            int eq = part.indexOf('=');
            if (eq < 0) continue;
            Property<?> p = block.getStateDefinition().getProperty(part.substring(0, eq));
            if (p == null) return List.of();
            out.removeIf(s -> !name(s, p).equals(part.substring(eq + 1)));
        }
        return out;
    }

    private static <T extends Comparable<T>> String name(BlockState s, Property<T> p) {
        return p.getName(s.getValue(p));
    }

    boolean isEmpty() { return machines.isEmpty(); }

    Machine at(BlockState s) { return machines.get(s); }

    /** How many ways the pack can show this machine facing: 4 exact, 2 front and back look the same, 1 no direction, 0 unknown machine. */
    int directions(String type, int mk) { return directions.getOrDefault(type + mk, 0); }

    float height(String type, int mk) { return heights.getOrDefault(type + mk, 1f); }

    /** Whether the pack has a picture of this big machine. */
    boolean big(Blueprint.Cell c) { return Big.of(c.name()) != null && heights.containsKey(type(c.name()) + 1); }

    /** The block state that shows this machine, or null when the pack has none. */
    BlockState show(String type, int mk, int dir) {
        if (type.equals(GLASS)) return Blocks.GLASS.defaultBlockState();
        return shown.computeIfAbsent(type + "/" + mk + "/" + dir, k -> java.util.Optional.ofNullable(find(type, mk, dir))).orElse(null);
    }

    private final Map<String, java.util.Optional<BlockState>> shown = new HashMap<>();

    private BlockState find(String type, int mk, int dir) {
        BlockState best = null;
        int score = -1;
        for (Map.Entry<BlockState, Machine> e : machines.entrySet()) {
            Machine m = e.getValue();
            if (!m.type.equals(type) || !m.plain) continue;
            int s = (m.mk == mk ? 4 : 0) + (m.dir == dir ? 2 : ((m.dir ^ dir) & 1) == 0 ? 1 : 0);
            if (s > score) { score = s; best = e.getKey(); }
        }
        return best;
    }
}

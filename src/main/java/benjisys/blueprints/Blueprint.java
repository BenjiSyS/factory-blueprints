package benjisys.blueprints;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One Factory Studio file (format version 1), cut down to the part that has blocks. */
record Blueprint(String title, int width, int depth, int floors, List<Cell> cells) {
    /** Levels in the file are left out on purpose: lists, prices and models show the base machine, any level placed counts as right. */
    private static final int BASE = 1;
    /** The block every upper floor stands on. Not in the file: blueprints with more floors get a full layer of it under each floor. */
    static final String GLASS = "Glass";

    /** dir and dir2: 0 north, 1 east, 2 south, 3 west. An empty cell has name null. */
    record Cell(int x, int z, int floor, String name, int dir, int dir2, String recipe, int mk) {
        /** One blueprint has one cell of a name at each place. The made one reads the names as well, slow with thousands. */
        @Override
        public int hashCode() { return ((floor * 2 + (GLASS.equals(name) ? 1 : 0)) * 257 + z) * 257 + x; }
    }

    private record Known(long size, java.nio.file.attribute.FileTime time, Blueprint print) {}

    /** Read before and not changed since. The menu asks every second. */
    private static final Map<Path, Known> KNOWN = new java.util.concurrent.ConcurrentHashMap<>();

    static Blueprint read(Path file) throws IOException {
        long size = Files.size(file);
        java.nio.file.attribute.FileTime time = Files.getLastModifiedTime(file);
        Known known = KNOWN.get(file);
        if (known != null && known.size == size && known.time.equals(time)) return known.print;
        Blueprint print = parse(file, size);
        KNOWN.put(file, new Known(size, time, print));
        return print;
    }

    private static Blueprint parse(Path file, long size) throws IOException {
        if (size > 8_000_000) throw new IOException("file is too big");
        try {
            JsonObject doc = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            List<Cell> found = new ArrayList<>();
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, floor = 0;
            for (JsonElement f : doc.getAsJsonArray("floors")) {
                for (Map.Entry<String, JsonElement> e : f.getAsJsonObject().getAsJsonObject("tiles").entrySet()) {
                    String[] at = e.getKey().split(",");
                    JsonObject t = e.getValue().getAsJsonObject();
                    int x = Integer.parseInt(at[0].trim()), z = Integer.parseInt(at[1].trim());
                    int dir = number(t, "dir", 0) & 3;
                    String name = t.get("name").getAsString(), recipe = text(t, "recipe"), filter = text(t, "filterItem");
                    found.add(new Cell(x, z, floor, name, dir, number(t, "secondary", dir) & 3, recipe.isEmpty() && !filter.isEmpty() ? filter + " only" : recipe, BASE));
                    for (int[] c : Big.covers(name, dir)) {
                        minX = Math.min(minX, x + c[0]); minZ = Math.min(minZ, z + c[1]); maxX = Math.max(maxX, x + c[0]); maxZ = Math.max(maxZ, z + c[1]);
                    }
                }
                floor++;
            }
            if (found.isEmpty()) throw new IOException("the blueprint is empty");
            int w = maxX - minX + 1, d = maxZ - minZ + 1;
            if (w > 256 || d > 256 || floor > 32) throw new IOException("the blueprint is too big");
            List<Cell> cells = new ArrayList<>();
            Set<Integer> used = new HashSet<>();
            for (Cell c : found) {
                cells.add(new Cell(c.x - minX, c.z - minZ, c.floor, c.name, c.dir, c.dir2, c.recipe, c.mk));
                // What the server puts under the rest of a big machine is not known, so those blocks are not checked.
                for (int[] b : Big.covers(c.name, c.dir)) used.add((c.floor * d + c.z + b[1] - minZ) * w + c.x + b[0] - minX);
            }
            for (int f = 0; f < floor; f++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
                if (!used.contains((f * d + z) * w + x)) cells.add(new Cell(x, z, f, null, 0, 0, "", 0));
                if (floor > 1) cells.add(new Cell(x, z, f, GLASS, 0, 0, "", BASE));
            }
            String title = doc.has("name") && doc.get("name").isJsonPrimitive() ? doc.get("name").getAsString() : file.getFileName().toString();
            return new Blueprint(title, w, d, floor, cells);
        } catch (RuntimeException e) {
            throw new IOException("not a Factory Studio blueprint", e);
        }
    }

    private static String text(JsonObject o, String key) { return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : ""; }

    private static int number(JsonObject o, String key, int fallback) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsInt() : fallback;
    }
}

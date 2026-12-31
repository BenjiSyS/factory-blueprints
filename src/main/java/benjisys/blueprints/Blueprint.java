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
    record Cell(int x, int z, int floor, String name, int dir, int dir2, String recipe, int mk) {}

    static Blueprint read(Path file) throws IOException {
        if (Files.size(file) > 8_000_000) throw new IOException("file is too big");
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
                    found.add(new Cell(x, z, floor, t.get("name").getAsString(), dir, number(t, "secondary", dir) & 3,
                            t.has("recipe") && !t.get("recipe").isJsonNull() ? t.get("recipe").getAsString() : "", BASE));
                    minX = Math.min(minX, x); minZ = Math.min(minZ, z); maxX = Math.max(maxX, x); maxZ = Math.max(maxZ, z);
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
                used.add(((c.floor * d) + c.z - minZ) * w + c.x - minX);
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

    private static int number(JsonObject o, String key, int fallback) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsInt() : fallback;
    }
}

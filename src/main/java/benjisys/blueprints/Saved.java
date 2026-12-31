package benjisys.blueprints;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What stays after you leave: where each blueprint stands on each server. */
final class Saved {
    static final class Placement {
        String server, dimension, file;
        int x, y, z, turn;
        /** Its shopping list floats on the screen. */
        boolean floating;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** Blocks from one floor up to the next: the machine, two free blocks to walk and build in, the glass. */
    static final int MIN_GAP = 4;
    int floorGap = MIN_GAP;
    /** Right click on a ghost places that machine. */
    @SerializedName(value = "easyPlace", alternate = "clickPlace")
    boolean easyPlace;
    /** Show what is left once this few percent of a blueprint are left. */
    boolean showLast = true;
    int lastPercent = 10;
    /** Quarters a machine stands turned from the way you looked when placing it, learned per kind. */
    Map<String, Integer> learned = new HashMap<>();
    /** A file that is not placed yet whose list floats on the screen, or null. */
    String floating;
    List<Placement> placements = new ArrayList<>();

    static Saved load(Path file) {
        if (!Files.exists(file)) return new Saved();
        try {
            Saved s = GSON.fromJson(Files.readString(file), Saved.class);
            if (s != null && s.placements != null) {
                s.placements.removeIf(p -> p == null || p.server == null || p.dimension == null || p.file == null);
                if (s.learned == null) s.learned = new HashMap<>();
                s.lastPercent = Math.clamp(s.lastPercent, 1, 100);
                s.floorGap = Math.clamp(s.floorGap, MIN_GAP, 10);
                return s;
            }
        } catch (IOException | JsonParseException e) {
            BlueprintMod.LOG.warn("Could not read {}: {}", file, e.toString());
        }
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            BlueprintMod.LOG.warn("Could not keep the broken file", e);
        }
        return new Saved();
    }

    void save(Path file) {
        try {
            Path part = file.resolveSibling(file.getFileName() + ".part");
            Files.writeString(part, GSON.toJson(this));
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            BlueprintMod.LOG.error("Could not save blueprint positions", e);
        }
    }
}

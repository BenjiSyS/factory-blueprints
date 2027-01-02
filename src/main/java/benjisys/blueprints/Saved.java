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
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** What stays after you leave: where each blueprint stands on each server. */
final class Saved {
    static final class Placement {
        String server, dimension, file;
        int x, y, z, turn;
        /** Its shopping list floats on the screen. */
        boolean floating, paused;
        transient boolean pending, missing;
        transient int completeSince = -1;

        void manual(boolean show) {
            floating = show;
            paused = pending = missing = false;
            completeSince = -1;
        }

        boolean observe(boolean shortfall, boolean autoHide, int tick) {
            boolean before = floating;
            if (pending) manual(shortfall);
            if (!floating || !autoHide || shortfall) {
                missing = floating && autoHide && shortfall;
                completeSince = -1;
            } else if (missing) {
                if (completeSince < 0) completeSince = tick;
                else if (tick - completeSince >= 20) manual(false);
            }
            return before != floating;
        }
        /** Names of the items you do not want to see. */
        Set<String> hide = new HashSet<>();
        /** From before 1.6.0: the only items to show. Becomes hide as soon as the blueprint is read. */
        Set<String> only;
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
    /** A file that is not placed yet whose list floats on the screen, or null. */
    String floating;
    /** No list on the screen, even when one floats. */
    boolean listOff;
    boolean showList = true, hideList = true;
    /** Your own colours, see Tint. */
    Map<String, String> colours = new TreeMap<>();
    List<Placement> placements = new ArrayList<>();
    /** Numbers of the reports sent from here that are not finished yet. */
    Set<Long> reports = new LinkedHashSet<>();

    static Saved load(Path file) {
        if (!Files.exists(file)) return new Saved();
        try {
            Saved s = GSON.fromJson(Files.readString(file), Saved.class);
            if (s != null && s.placements != null) {
                s.placements.removeIf(p -> p == null || p.server == null || p.dimension == null || p.file == null);
                s.placements.forEach(p -> { if (p.hide == null) p.hide = new HashSet<>(); });
                if (s.listOff) for (Placement p : s.placements) if (p.floating) {
                    p.manual(false);
                    p.paused = true;
                }
                if (s.reports == null) s.reports = new LinkedHashSet<>();
                s.reports.remove(null);
                if (s.colours == null) s.colours = new TreeMap<>();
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

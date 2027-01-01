package benjisys.blueprints;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The machines that stand on more than one block. A file only has their front block, where the product comes out. */
record Big(int wide, int deep) {
    static final Map<String, Big> ALL = Map.of("Particle Collider", new Big(2, 2), "Quantum Printer", new Big(2, 2), "Time Forge", new Big(3, 2), "Reality Engine", new Big(3, 3));

    /** Null for a machine of one block. */
    static Big of(String siteName) { return siteName == null ? null : ALL.get(siteName); }

    /** x and z of every block a machine stands on, seen from its front block. The rest is behind it, two wide ones reach to the left. */
    static List<int[]> covers(String siteName, int dir) {
        Big b = of(siteName);
        if (b == null) return List.of(new int[2]);
        int fx = dir == 1 ? 1 : dir == 3 ? -1 : 0, fz = dir == 2 ? 1 : dir == 0 ? -1 : 0;
        List<int[]> out = new ArrayList<>();
        for (int back = 0; back < b.deep; back++) for (int left = b.wide == 3 ? -1 : 0; left < 2; left++) out.add(new int[] {fz * left - fx * back, -fx * left - fz * back});
        return out;
    }
}

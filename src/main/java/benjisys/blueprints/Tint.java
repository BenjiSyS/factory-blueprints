package benjisys.blueprints;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The colours you can change, 0xRRGGBB. */
enum Tint {
    MACHINE("Machines to place", "Ghost and outline", 0x89CFF0),
    ARROW("Arrows", "Required direction", 0xFFD83D),
    LAST("Last ones", "Remaining machines", 0xFF2A2A),
    TURN("Turn it", "Wrong direction", 0xFF2A2A),
    WRONG("Wrong block", "Blocked space", 0xB03CFF),
    CHECK("Check yourself", "Unknown direction", 0x58C8FF);

    private static final Pattern HEX = Pattern.compile("#?([0-9a-fA-F]{6}|[0-9a-fA-F]{3})");
    final String title, about;
    final int normal;
    private int now;

    Tint(String title, String about, int normal) { this.title = title; this.about = about; this.normal = now = normal; }

    int now() { return now; }

    void set(int rgb) { now = rgb & 0xFFFFFF; }

    /** Takes the saved colours over. What is missing there gets its normal one. */
    static void load(Map<String, String> saved) {
        for (Tint t : values()) {
            int c = read(saved.get(t.name()));
            t.now = c < 0 ? t.normal : c;
        }
    }

    /** -1 when this is not a colour like #89CFF0 or #8CF. */
    static int read(String hex) {
        Matcher m = HEX.matcher(hex == null ? "" : hex.strip());
        if (!m.matches()) return -1;
        String s = m.group(1);
        return Integer.parseInt(s.length() == 3 ? s.replaceAll("(.)", "$1$1") : s, 16);
    }

    static String hex(int rgb) { return String.format("#%06X", rgb & 0xFFFFFF); }

    /** part 0 is a, 1 is b. */
    static int mix(int a, int b, float part) {
        int out = 0;
        for (int i = 0; i <= 16; i += 8) out |= Math.round((a >> i & 255) * (1 - part) + (b >> i & 255) * part) << i;
        return out;
    }

    /** Hue, saturation and brightness, each from 0 to 1. */
    static float[] hsv(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255, max = Math.max(r, Math.max(g, b)), span = max - Math.min(r, Math.min(g, b));
        float h = span == 0 ? 0 : max == r ? (g - b) / (float) span : max == g ? 2 + (b - r) / (float) span : 4 + (r - g) / (float) span;
        return new float[] {(h / 6 + 1) % 1, max == 0 ? 0 : span / (float) max, max / 255f};
    }

    static int rgb(float h, float s, float v) {
        int out = 0;
        // Red, green and blue are the same curve, a third of the circle apart.
        for (float from : new float[] {5, 3, 1}) {
            float k = (from + h * 6) % 6;
            out = out << 8 | Math.round(255 * (v - v * s * Math.clamp(Math.min(k, 4 - k), 0f, 1f)));
        }
        return out;
    }
}

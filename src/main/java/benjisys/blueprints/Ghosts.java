package benjisys.blueprints;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
//?} else {
/*import net.minecraft.client.renderer.block.model.BakedQuad;
*///?}
import net.minecraft.client.Minecraft;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the machines that are still to be placed: real size, see-through and slightly blue, or red for the last ones.
 * Those get a baby blue line along the edge of their shape. Also draws the thin frames around mistakes and the last ones.
 */
public final class Ghosts {
    /** big is set for a machine of more than one block, it is drawn instead of the state. */
    record Ghost(BlockState state, BlockPos at, int color, Thing big) {}

    record Thing(String siteName, int dir) {}

    /** A thin frame around one machine, from its lowest x and z. through shows it behind other blocks too. */
    record Frame(BlockPos at, int wide, int deep, float height, int color, boolean through) {}

    /** An arrow lying flat, pointing in dir, or a cross when dir is -1. x, y and z are seen from the lowest corner of the block. */
    record Mark(BlockPos at, float x, float y, float z, int dir, int color, float size) {}

    /** All there is to draw. */
    record Scene(List<Ghost> ghosts, List<Mark> marks, List<Frame> frames) {}

    /** after: drawn when the others are there already. */
    private interface Out { void draw(boolean after, RenderType type, BiConsumer<PoseStack.Pose, VertexConsumer> how); }

    /** How solid a machine to place is, and one of the last ones. Only the first has an edge. */
    private static final int THIN = 0x60, SOLID = 0xB0;

    /** The colour of a machine to place: paler than its edge, so you still see the machine's own colours. */
    static int normal() { return THIN << 24 | Tint.mix(Tint.MACHINE.now(), 0xFFFFFF, 0.36f); }

    static int last() { return SOLID << 24 | Tint.mix(Tint.LAST.now(), 0xFFFFFF, 0.1f); }

    private static final int FULL_LIGHT = 0xF000F0;
    private static final int RANGE = 72, EDGE_RANGE = 48;
    /** How many faces may be drawn in full and in part, and how many arrows and frames. Only machines drawn in full have an edge. A small blueprint never gets there, a large one is drawn simpler further away. */
    private static final int FULL = 30_000, PART = 30_000, MARKS = 2_500, FRAMES = 400;
    private static final BlockState WHITE = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("snow_block")).defaultBlockState();
    private static final Map<Object, Mesh> MESHES = new HashMap<>();

    /** All faces, the three largest of every side, and the largest of every side. */
    private record Mesh(List<Face> all, List<Face> some, List<Face> few) {
        static Mesh of(List<Face> all) {
            List<Face> some = new ArrayList<>(), few = new ArrayList<>();
            for (Direction d : Direction.values()) {
                // The ground is below, nobody sees that side from far away.
                List<Face> side = all.stream().filter(f -> !f.low() && f.side() == d).sorted(java.util.Comparator.comparingDouble(f -> -f.size())).toList();
                some.addAll(side.subList(0, Math.min(3, side.size())));
                few.addAll(side.subList(0, Math.min(1, side.size())));
            }
            return new Mesh(all, some, few);
        }
    }

    /** One machine to draw in this picture, seen from the eye. */
    private record Seen(Ghost ghost, List<Face> faces, float x, float y, float z, float far, boolean edge) {}

    /** For the test: how much the last frame drew. */
    static volatile long lastMicros, lastEdgeMicros, lastFaces;

    /** Four corners of x, y, z, u, v, the way the face looks, and which way each corner goes when the machine gets thicker. */
    private record Face(float[] at, Vector3f out, float[] grow) {
        Face(float[] at, Vector3f out) {
            this(at, out, new float[12]);
            for (int i = 0; i < 4; i++) {
                int a = i * 5, b = (i + 3 & 3) * 5, c = (i + 1 & 3) * 5;
                Vector3f way = side(at, a, b).add(side(at, a, c)).add(out);
                grow[i * 3] = way.x; grow[i * 3 + 1] = way.y; grow[i * 3 + 2] = way.z;
            }
        }

        /** Lies on the ground, where it would flicker. Only the line around the machine needs it. */
        boolean low() { return at[1] < 0.01f && at[6] < 0.01f && at[11] < 0.01f && at[16] < 0.01f; }

        Direction side() {
            float x = Math.abs(out.x), y = Math.abs(out.y), z = Math.abs(out.z);
            if (y >= x && y >= z) return out.y > 0 ? Direction.UP : Direction.DOWN;
            return x >= z ? out.x > 0 ? Direction.EAST : Direction.WEST : out.z > 0 ? Direction.SOUTH : Direction.NORTH;
        }

        float size() { return new Vector3f(at[10] - at[0], at[11] - at[1], at[12] - at[2]).cross(new Vector3f(at[15] - at[5], at[16] - at[6], at[17] - at[7])).length(); }

        private static Vector3f side(float[] at, int to, int from) {
            Vector3f v = new Vector3f(at[to] - at[from], at[to + 1] - at[from + 1], at[to + 2] - at[from + 2]);
            return v.lengthSquared() < 1e-9f ? v.zero() : v.normalize();
        }
    }

    private Ghosts() {}

    private record View(Scene scene, Vec3 eye, Vector3f look, List<Seen> seen, List<Mark> marks) {}
    private static View previous;

    static void clearCache() { MESHES.clear(); previous = null; }

    /** The texture and the model of the white block that MESHES was made with. */
    private static Object texture, model;

    /** The game goes on drawing while it loads a pack and swaps textures and models only at the end, so what was remembered until then points at the wrong places. */
    private static void forgetOld() {
        Object t = sprite(new JsonObject(), "minecraft:block/snow"), m = quads(WHITE).stream().findFirst().orElse(null);
        if (t == texture && m == model) return;
        texture = t; model = m;
        clearCache();
    }

    /** Reproduce a draw with the old atlas after the pack-list refresh has already run. */
    static Runnable snapshotForTest() {
        Map<Object, Mesh> old = Map.copyOf(MESHES);
        Object oldTexture = texture, oldModel = model;
        return () -> {
            texture = oldTexture;
            model = oldModel;
            clearCache();
            MESHES.putAll(old);
        };
    }

    /** For the test: whether everything remembered is still what the game would draw now. */
    static boolean upToDate() {
        return !MESHES.isEmpty() && MESHES.entrySet().stream().allMatch(e -> {
            List<Face> now = e.getKey() instanceof Thing t ? mesh(t) : mesh((BlockState) e.getKey()), old = e.getValue().all;
            if (now.size() != old.size()) return false;
            for (int i = 0; i < now.size(); i++) if (!java.util.Arrays.equals(now.get(i).at, old.get(i).at)) return false;
            return true;
        });
    }

    static void register(Supplier<Scene> scene) {
        //? if >=26.1 {
        LevelRenderEvents.COLLECT_SUBMITS.register(c -> {
            draw(scene.get(), c.levelState().cameraRenderState.pos, (after, type, how) -> c.submitNodeCollector().order(after ? 1 : 0).submitCustomGeometry(c.poseStack(), type, how::accept));
        });
        //?} elif >=1.21.10 {
        /*net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> {
            draw(scene.get(), c.worldState().cameraRenderState.pos, (after, type, how) -> how.accept(c.matrices().last(), c.consumers().getBuffer(type)));
        });
        *///?} elif >=1.21.9 {
        /*submit = (stack, eye, out) -> {
            draw(scene.get(), eye, (after, type, how) -> out.order(after ? 1 : 0).submitCustomGeometry(stack, type, how::accept));
        };
        *///?} else {
        /*net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(c -> {
            draw(scene.get(), c.camera().getPosition(), (after, type, how) -> how.accept(c.matrixStack().last(), c.consumers().getBuffer(type)));
        });
        *///?}
    }

    //? if =1.21.9 {
    /*// Fabric has no world drawing event on 1.21.9, the WorldDraw mixin calls this instead.
    public interface Submit { void draw(PoseStack stack, Vec3 eye, net.minecraft.client.renderer.SubmitNodeCollector out); }
    public static Submit submit;
    *///?}

    private static RenderType type() {
        //? if >=1.21.11 {
        return RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        //?} else {
        /*return RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        *///?}
    }

    /** The same but on its own, so it can come after the machines. It does not hide what is behind it. */
    private static RenderType edge() {
        //? if >=1.21.11 {
        return RenderTypes.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS);
        //?} else {
        /*return RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS);
        *///?}
    }

    /** Drawn without looking at what is in front, like a name tag. */
    private static RenderType through() {
        //? if >=1.21.11 {
        return RenderTypes.textSeeThrough(TextureAtlas.LOCATION_BLOCKS);
        //?} else {
        /*return RenderType.textSeeThrough(TextureAtlas.LOCATION_BLOCKS);
        *///?}
    }

    private static void draw(Scene scene, Vec3 eye, Out out) {
        forgetOld();
        Vector3f look = look();
        View view = previous;
        if (view == null || scene != view.scene || !eye.equals(view.eye) || !look.equals(view.look)) {
            view = new View(scene, eye, look, scene.ghosts.isEmpty() ? List.of() : pick(scene.ghosts, eye, look),
                    near(scene.marks, Mark::at, MARKS, eye, look));
            previous = view;
        }
        List<Seen> seen = view.seen;
        List<Mark> marks = view.marks;
        if (seen.isEmpty()) lastFaces = lastMicros = lastEdgeMicros = 0;
        List<Frame> frames = near(scene.frames, Frame::at, FRAMES, eye, look), plain = frames.stream().filter(f -> !f.through).toList(), through = frames.stream().filter(Frame::through).toList();
        if (!seen.isEmpty() || !marks.isEmpty()) out.draw(false, type(), (pose, to) -> { draw(seen, pose, to); marks(marks, eye, pose, to); });
        if (!seen.isEmpty()) out.draw(true, edge(), (pose, to) -> edges(seen, pose, to));
        if (!plain.isEmpty()) out.draw(false, type(), (pose, to) -> frames(plain, eye, pose, to));
        if (!through.isEmpty()) out.draw(true, through(), (pose, to) -> frames(through, eye, pose, to));
    }

    private static Vector3f look() {
        //? if >=26.2 {
        return new Vector3f(0, 0, -1).rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
        //?} else {
        /*return new Vector3f(0, 0, -1).rotate(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        *///?}
    }

    /** shortcut: fixed angle that fits every field of view up to 110 on a wide screen, use the real one if somebody zooms out more. */
    private static boolean behind(float x, float y, float z, float far, Vector3f look) { return look.dot(x, y, z) < far * 0.3f - 3; }

    /** The largest distance at which everything up to there fits. cost is per block of distance. */
    private static int reach(int[] cost, int most) {
        int sum = 0;
        for (int i = 0; i < cost.length; i++) if ((sum += cost[i]) > most) return i;
        return cost.length;
    }

    /** What is in front of you, and of a very large number only the nearest. */
    private static <T> List<T> near(List<T> all, java.util.function.Function<T, BlockPos> at, int most, Vec3 eye, Vector3f look) {
        if (all.isEmpty()) return all;
        int[] cost = new int[RANGE];
        List<T> found = new ArrayList<>();
        List<Integer> rings = new ArrayList<>();
        for (T t : all) {
            BlockPos b = at.apply(t);
            float x = (float) (b.getX() + 0.5 - eye.x), y = (float) (b.getY() + 0.5 - eye.y), z = (float) (b.getZ() + 0.5 - eye.z), far = (float) Math.sqrt(x * x + y * y + z * z);
            if (far >= RANGE) continue;
            cost[(int) far]++;
            if (behind(x, y, z, far, look)) continue;
            found.add(t);
            rings.add((int) far);
        }
        int reach = reach(cost, most);
        if (reach == RANGE) return found;
        List<T> out = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) if (rings.get(i) < reach) out.add(found.get(i));
        return out;
    }

    /** What is in front of you, and how exactly to draw it. That depends only on the distance, so nothing changes while you look around. */
    private static List<Seen> pick(List<Ghost> all, Vec3 eye, Vector3f look) {
        int[] full = new int[RANGE], some = new int[RANGE], few = new int[RANGE];
        List<Seen> found = new ArrayList<>();
        for (Ghost g : all) {
            float x = (float) (g.at.getX() - eye.x), y = (float) (g.at.getY() - eye.y), z = (float) (g.at.getZ() - eye.z);
            float a = x + 0.5f, b = y + 0.5f, c = z + 0.5f, far = (float) Math.sqrt(a * a + b * b + c * c);
            if (far >= RANGE) continue;
            Mesh m = mesh(g);
            full[(int) far] += m.all.size();
            some[(int) far] += m.some.size();
            few[(int) far] += m.few.size();
            if (!behind(a, b, c, far, look)) found.add(new Seen(g, null, x, y, z, far, false));
        }
        int exact = reach(full, FULL), edge = Math.min(EDGE_RANGE, exact);
        for (int i = 0; i < exact; i++) some[i] = 0;
        // Even the cheapest level can exceed the whole budget in a tower. Keep complete distance rings.
        int limit = reach(few, 55_000);
        int part = reach(some, limit < RANGE ? PART / 3 : PART);
        List<Seen> out = new ArrayList<>(found.size());
        for (Seen s : found) {
            int ring = (int) s.far;
            if (ring >= limit) continue;
            Mesh m = mesh(s.ghost);
            out.add(new Seen(s.ghost, ring < exact ? m.all : ring < part ? m.some : m.few, s.x, s.y, s.z, s.far, ring < edge));
        }
        return out;
    }

    /**
     * The line around a machine. A slightly thicker copy of it is drawn behind it, so only its rim shows and follows every part of the shape.
     * Glass has no line: you can look through it, so the whole copy would show.
     */
    private static void edges(List<Seen> all, PoseStack.Pose pose, VertexConsumer out) {
        long start = System.nanoTime();
        float[] dot = white();
        if (dot == null) return;
        int line = 0xFF000000 | Tint.MACHINE.now();
        for (Seen s : all) {
            Ghost g = s.ghost;
            if (!s.edge || g.color >>> 24 != THIN || g.big == null && g.state.is(Blocks.GLASS)) continue;
            float x = s.x, y = s.y, z = s.z;
            // About as wide on the screen from everywhere.
            float thick = Math.clamp(s.far * 0.003f, 0.012f, 0.08f), ground = y + 0.006f;
            for (Face f : s.faces) {
                float[] q = f.at, more = f.grow;
                // Only what looks away: the rest would cover the machine.
                if (f.out.dot(x + q[0], y + q[1], z + q[2]) <= 0) continue;
                // Backwards, so it faces you: newer games make the other side of a face dark.
                for (int i = 15, k = 9; i >= 0; i -= 5, k -= 3) {
                    float px = x + q[i] + more[k] * thick, py = Math.max(y + q[i + 1] + more[k + 1] * thick, ground), pz = z + q[i + 2] + more[k + 2] * thick;
                    // Further away along the line of sight: the same place on the screen, but behind the machine's own parts. Never into the ground.
                    float push = 1 + 3 * thick / Math.max(0.5f, (float) Math.sqrt(px * px + py * py + pz * pz));
                    if (py * push < ground) push = Math.max(1, ground / py);
                    out.addVertex(pose, px * push, py * push, pz * push).setColor(line).setUv(dot[0], dot[1])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0, 1, 0);
                }
            }
        }
        lastEdgeMicros = (System.nanoTime() - start) / 1000;
    }

    private static Mesh mesh(Ghost g) {
        Object key = g.big != null ? g.big : g.state;
        Mesh m = MESHES.get(key);
        if (m == null) MESHES.put(key, m = Mesh.of(g.big != null ? mesh(g.big) : mesh(g.state)));
        return m;
    }

    /** One point in the middle of a white block, so the colour is even. */
    private static float[] white() {
        List<Face> white = MESHES.computeIfAbsent(WHITE, k -> Mesh.of(mesh(WHITE))).all;
        if (white.isEmpty()) return null;
        float[] q = white.get(0).at;
        return new float[] {(q[3] + q[13]) / 2, (q[4] + q[14]) / 2};
    }

    private static void marks(List<Mark> all, Vec3 eye, PoseStack.Pose pose, VertexConsumer out) {
        float[] dot = white();
        if (dot == null) return;
        Pen pen = new Pen(pose, out, dot[0], dot[1]);
        for (Mark m : all) {
            float x = (float) (m.at.getX() - eye.x) + m.x, y = (float) (m.at.getY() - eye.y) + m.y, z = (float) (m.at.getZ() - eye.z) + m.z, s = m.size;
            int color = 0xFF000000 | m.color;
            if (m.dir < 0) {
                pen.flat(color, x, y, z, 0.7071f, 0.7071f, s, 0.07f, -0.012f, -0.07f, -0.012f, -0.07f, 0.012f, 0.07f, 0.012f);
                pen.flat(color, x, y, z, 0.7071f, -0.7071f, s, 0.07f, -0.012f, -0.07f, -0.012f, -0.07f, 0.012f, 0.07f, 0.012f);
                continue;
            }
            float ahead = m.dir == 1 ? 1 : m.dir == 3 ? -1 : 0, south = m.dir == 2 ? 1 : m.dir == 0 ? -1 : 0;
            pen.flat(color, x, y, z, ahead, south, s, 0.095f, 0, 0, -0.09f, 0, 0, 0, 0.09f);
            pen.flat(color, x, y, z, ahead, south, s, 0, -0.035f, -0.09f, -0.035f, -0.09f, 0.035f, 0, 0.035f);
        }
    }

    private static void frames(List<Frame> all, Vec3 eye, PoseStack.Pose pose, VertexConsumer out) {
        float[] dot = white();
        if (dot == null) return;
        Pen pen = new Pen(pose, out, dot[0], dot[1]);
        for (Frame f : all) {
            double far = Math.sqrt(eye.distanceToSqr(Vec3.atCenterOf(f.at)));
            float x = (float) (f.at.getX() - eye.x), y = (float) (f.at.getY() - eye.y), z = (float) (f.at.getZ() - eye.z);
            // Thicker far away, so the lines never get thinner than a pixel or two.
            float o = 0.012f, t = Math.clamp((float) far * 0.0032f, 0.022f, 0.12f), x1 = x + f.wide + o, y1 = y + f.height + o, z1 = z + f.deep + o;
            x -= o; z -= o;
            y += 0.004f;
            pen.box(x, y, z, x1, y1, z1, 0x30000000 | f.color);
            int line = 0xF0000000 | f.color;
            for (int i = 0; i < 4; i++) {
                float ax = (i & 1) == 0 ? x : x1 - t, az = (i & 2) == 0 ? z : z1 - t, ay = (i & 2) == 0 ? y : y1 - t;
                pen.box(ax, y, az, ax + t, y1, az + t, line);
                pen.box(x + t, ay, (i & 1) == 0 ? z : z1 - t, x1 - t, ay + t, ((i & 1) == 0 ? z : z1 - t) + t, line);
                pen.box(ax, ay, z + t, ax + t, ay + t, z1 - t, line);
            }
        }
    }

    /** Draws boxes in one colour. Places are seen from the eye. */
    private record Pen(PoseStack.Pose pose, VertexConsumer out, float u, float v) {
        /** Only the sides you can see. Corners go against the clock, the see-through kind needs that. */
        void box(float x0, float y0, float z0, float x1, float y1, float z1, int color) {
            if (y1 < 0) face(color, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
            if (y0 > 0) face(color, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
            if (z1 < 0) face(color, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
            if (z0 > 0) face(color, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
            if (x1 < 0) face(color, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
            if (x0 > 0) face(color, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        }

        /** Four corners lying flat around x, y, z, each as far ahead and to the right. a and b say where ahead is. Seen from both sides. */
        void flat(int color, float x, float y, float z, float a, float b, float size, float... p) {
            for (int i = 0; i < 4; i++) {
                int k = (y < 0 ? i : 3 - i) * 2;
                float ahead = p[k] * size, right = p[k + 1] * size;
                out.addVertex(pose, x + a * ahead - b * right, y, z + b * ahead + a * right).setColor(color).setUv(u, v)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0, 1, 0);
            }
        }

        private void face(int color, float... p) {
            for (int i = 0; i < 12; i += 3) {
                out.addVertex(pose, p[i], p[i + 1], p[i + 2]).setColor(color).setUv(u, v)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0, 1, 0);
            }
        }
    }

    private static void draw(List<Seen> all, PoseStack.Pose pose, VertexConsumer out) {
        long start = System.nanoTime();
        int faces = 0;
        for (Seen s : all) {
            float x = s.x, y = s.y, z = s.z;
            for (Face f : s.faces) {
                float[] q = f.at;
                // Faces that look away are skipped: less to draw and easier to look through.
                if (f.out.dot(x + q[0], y + q[1], z + q[2]) >= 0 || f.low()) continue;
                faces++;
                for (int i = 0; i < 20; i += 5) {
                    out.addVertex(pose, x + q[i], y + q[i + 1], z + q[i + 2]).setColor(s.ghost.color)
                            .setUv(q[i + 3], q[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT)
                            .setNormal(pose, f.out.x, f.out.y, f.out.z);
                }
            }
        }
        lastFaces = faces;
        lastMicros = (System.nanoTime() - start) / 1000;
    }

    /** The game has no block for a big machine, so its faces are made here from the model file, like the game does it for blocks. */
    private static List<Face> mesh(Thing t) {
        List<Face> faces = new ArrayList<>();
        try {
            JsonObject shape = PackMap.thing(PackMap.type(t.siteName)), textures = shape.getAsJsonObject("textures");
            float scale = PackMap.scale(t.siteName, shape) / 16, low = PackMap.edge(shape, 1, "from"), midX = 0, midZ = 0;
            List<int[]> covers = Big.covers(t.siteName, t.dir);
            for (int[] c : covers) { midX += (float) c[0] / covers.size(); midZ += (float) c[1] / covers.size(); }
            // Models face south when they are not turned.
            Matrix4f place = new Matrix4f().translate(midX + 0.5f, 0, midZ + 0.5f).rotateY((float) Math.toRadians((2 - t.dir) * 90)).scale(scale).translate(-8, -low, -8);
            for (JsonElement one : shape.getAsJsonArray("elements")) {
                JsonObject e = one.getAsJsonObject();
                float[] a = numbers(e.getAsJsonArray("from")), b = numbers(e.getAsJsonArray("to"));
                Matrix4f m = e.has("rotation") ? new Matrix4f(place).mul(rotation(e.getAsJsonObject("rotation"))) : place;
                for (Map.Entry<String, JsonElement> side : e.getAsJsonObject("faces").entrySet()) {
                    JsonObject f = side.getValue().getAsJsonObject();
                    Direction d = Direction.byName(side.getKey());
                    float[] uv = f.has("uv") ? numbers(f.getAsJsonArray("uv")) : uv(d, a, b);
                    TextureAtlasSprite sprite = sprite(textures, f.get("texture").getAsString());
                    int shift = f.has("rotation") ? f.get("rotation").getAsInt() / 90 : 0;
                    float[] q = new float[20];
                    for (int i = 0; i < 4; i++) {
                        Vector3f p = m.transformPosition(corner(d, i, a, b));
                        int k = i + shift & 3;
                        q[i * 5] = p.x; q[i * 5 + 1] = p.y; q[i * 5 + 2] = p.z;
                        q[i * 5 + 3] = sprite.getU(uv[k < 2 ? 0 : 2] / 16); q[i * 5 + 4] = sprite.getV(uv[k == 0 || k == 3 ? 1 : 3] / 16);
                    }
                    faces.add(new Face(q, m.transformDirection(new Vector3f(d.getStepX(), d.getStepY(), d.getStepZ())).normalize()));
                }
            }
        } catch (RuntimeException ex) {
            BlueprintMod.LOG.warn("Cannot draw {}: {}", t.siteName, ex.toString());
        }
        return faces;
    }

    /** Corner i of a side, in the order the game gives the corners of the texture: upper left, lower left, lower right, upper right. */
    private static Vector3f corner(Direction d, int i, float[] a, float[] b) {
        boolean right = i > 1, low = i == 1 || i == 2;
        return switch (d) {
            case DOWN -> new Vector3f(right ? b[0] : a[0], a[1], low ? a[2] : b[2]);
            case UP -> new Vector3f(right ? b[0] : a[0], b[1], low ? b[2] : a[2]);
            case NORTH -> new Vector3f(right ? a[0] : b[0], low ? a[1] : b[1], a[2]);
            case SOUTH -> new Vector3f(right ? b[0] : a[0], low ? a[1] : b[1], b[2]);
            case WEST -> new Vector3f(a[0], low ? a[1] : b[1], right ? b[2] : a[2]);
            case EAST -> new Vector3f(b[0], low ? a[1] : b[1], right ? a[2] : b[2]);
        };
    }

    /** The part of the texture a side shows when the file does not say. */
    private static float[] uv(Direction d, float[] a, float[] b) {
        return switch (d) {
            case DOWN -> new float[] {a[0], 16 - b[2], b[0], 16 - a[2]};
            case UP -> new float[] {a[0], a[2], b[0], b[2]};
            case NORTH -> new float[] {16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]};
            case SOUTH -> new float[] {a[0], 16 - b[1], b[0], 16 - a[1]};
            case WEST -> new float[] {a[2], 16 - b[1], b[2], 16 - a[1]};
            case EAST -> new float[] {16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]};
        };
    }

    /** Files for older games turn a box around one axis, newer ones around all three. */
    private static Matrix4f rotation(JsonObject r) {
        float[] o = numbers(r.getAsJsonArray("origin")), by = new float[3];
        for (int i = 0; i < 3; i++) {
            String axis = "xyz".substring(i, i + 1);
            float degrees = r.has("axis") ? r.get("axis").getAsString().equals(axis) ? r.get("angle").getAsFloat() : 0 : r.has(axis) ? r.get(axis).getAsFloat() : 0;
            by[i] = (float) Math.toRadians(degrees);
        }
        return new Matrix4f().translate(o[0], o[1], o[2]).rotateZYX(by[2], by[1], by[0]).translate(-o[0], -o[1], -o[2]);
    }

    private static float[] numbers(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }

    private static TextureAtlasSprite sprite(JsonObject textures, String name) {
        for (int i = 0; i < 8 && name.startsWith("#"); i++) {
            JsonElement t = textures.get(name.substring(1));
            name = t.isJsonObject() ? t.getAsJsonObject().get("sprite").getAsString() : t.getAsString();
        }
        //? if >=1.21.9 {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(Identifier.parse(name));
        //?} else {
        /*return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(Identifier.parse(name));
        *///?}
    }

    private static List<BakedQuad> quads(BlockState state) {
        List<BakedQuad> quads = new ArrayList<>();
        //? if >=26.1 {
        List<BlockStateModelPart> parts = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(0), parts);
        for (BlockStateModelPart p : parts) {
            quads.addAll(p.getQuads(null));
            for (Direction d : Direction.values()) quads.addAll(p.getQuads(d));
        }
        //?} elif >=1.21.5 {
        /*for (var p : Minecraft.getInstance().getModelManager().getBlockModelShaper().getBlockModel(state).collectParts(RandomSource.create(0))) {
            quads.addAll(p.getQuads(null));
            for (Direction d : Direction.values()) quads.addAll(p.getQuads(d));
        }
        *///?} else {
        /*var p = Minecraft.getInstance().getModelManager().getBlockModelShaper().getBlockModel(state);
        quads.addAll(p.getQuads(state, null, RandomSource.create(0)));
        for (Direction d : Direction.values()) quads.addAll(p.getQuads(state, d, RandomSource.create(0)));
        *///?}
        return quads;
    }

    private static List<Face> mesh(BlockState state) {
        List<Face> faces = new ArrayList<>();
        for (BakedQuad quad : quads(state)) {
            float[] q = corners(quad);
            Vector3f a = new Vector3f(q[10] - q[0], q[11] - q[1], q[12] - q[2]), b = new Vector3f(q[15] - q[5], q[16] - q[6], q[17] - q[7]), out = a.cross(b);
            if (out.lengthSquared() < 1e-9f) continue;
            Direction d = quad.direction();
            if (out.dot(d.getStepX(), d.getStepY(), d.getStepZ()) < 0) out.negate();
            faces.add(new Face(q, out.normalize()));
        }
        return faces;
    }

    private static float[] corners(BakedQuad q) {
        float[] at = new float[20];
        for (int i = 0; i < 4; i++) {
            //? if >=1.21.11 {
            var p = q.position(i);
            long uv = q.packedUV(i);
            at[i * 5] = p.x(); at[i * 5 + 1] = p.y(); at[i * 5 + 2] = p.z();
            at[i * 5 + 3] = net.minecraft.client.model.geom.builders.UVPair.unpackU(uv);
            at[i * 5 + 4] = net.minecraft.client.model.geom.builders.UVPair.unpackV(uv);
            //?} else {
            /*// Eight numbers a corner: x, y, z, colour, u, v, light, normal.
            int[] v = q.vertices();
            for (int k = 0; k < 5; k++) at[i * 5 + k] = Float.intBitsToFloat(v[i * 8 + (k < 3 ? k : k + 1)]);
            *///?}
        }
        return at;
    }
}

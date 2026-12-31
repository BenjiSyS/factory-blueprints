package benjisys.blueprints;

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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Draws the machines that are still to be placed: real size, see-through and slightly blue, red for the last ones, or very faint on the floors you are not working on.
 * Also draws the thin frames around mistakes and the last ones.
 */
public final class Ghosts {
    record Ghost(BlockState state, BlockPos at, int color) {}

    /** A thin frame around one cell. through shows it behind other blocks too. */
    record Frame(BlockPos at, float height, int color, boolean through) {}

    private interface Out { void draw(RenderType type, BiConsumer<PoseStack.Pose, VertexConsumer> how); }

    static final int BLUE = 0x60B4DCFF, RED = 0xB0FF4038, FAINT = 0x24B4DCFF;
    private static final int FULL_LIGHT = 0xF000F0;
    private static final double RANGE = 72;
    private static final BlockState WHITE = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white_concrete")).defaultBlockState();
    private static final Map<BlockState, List<Face>> MESHES = new HashMap<>();

    /** For the test: how much the last frame drew. */
    static volatile long lastMicros, lastFaces;

    /** Four corners of x, y, z, u, v and the way the face looks. */
    private record Face(float[] at, Vector3f out) {}

    private Ghosts() {}

    static void clearCache() { MESHES.clear(); }

    static void register(Supplier<List<Ghost>> ghosts, Supplier<List<Frame>> frames) {
        //? if >=26.1 {
        LevelRenderEvents.COLLECT_SUBMITS.register(c -> {
            draw(ghosts.get(), frames.get(), c.levelState().cameraRenderState.pos, (type, how) -> c.submitNodeCollector().submitCustomGeometry(c.poseStack(), type, how::accept));
        });
        //?} elif >=1.21.10 {
        /*net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> {
            draw(ghosts.get(), frames.get(), c.worldState().cameraRenderState.pos, (type, how) -> how.accept(c.matrices().last(), c.consumers().getBuffer(type)));
        });
        *///?} elif >=1.21.9 {
        /*submit = (stack, eye, out) -> {
            draw(ghosts.get(), frames.get(), eye, (type, how) -> out.submitCustomGeometry(stack, type, how::accept));
        };
        *///?} else {
        /*net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(c -> {
            draw(ghosts.get(), frames.get(), c.camera().getPosition(), (type, how) -> how.accept(c.matrixStack().last(), c.consumers().getBuffer(type)));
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

    /** Drawn without looking at what is in front, like a name tag. */
    private static RenderType through() {
        //? if >=1.21.11 {
        return RenderTypes.textSeeThrough(TextureAtlas.LOCATION_BLOCKS);
        //?} else {
        /*return RenderType.textSeeThrough(TextureAtlas.LOCATION_BLOCKS);
        *///?}
    }

    private static void draw(List<Ghost> ghosts, List<Frame> frames, Vec3 eye, Out out) {
        List<Frame> plain = frames.stream().filter(f -> !f.through).toList(), through = frames.stream().filter(Frame::through).toList();
        if (!ghosts.isEmpty()) out.draw(type(), (pose, to) -> draw(ghosts, eye, pose, to));
        if (!plain.isEmpty()) out.draw(type(), (pose, to) -> frames(plain, eye, pose, to));
        if (!through.isEmpty()) out.draw(through(), (pose, to) -> frames(through, eye, pose, to));
    }

    private static void frames(List<Frame> all, Vec3 eye, PoseStack.Pose pose, VertexConsumer out) {
        List<Face> white = MESHES.computeIfAbsent(WHITE, Ghosts::mesh);
        if (white.isEmpty()) return;
        // One point in the middle of a white block, so the colour is even.
        float[] q = white.get(0).at;
        Pen pen = new Pen(pose, out, (q[3] + q[13]) / 2, (q[4] + q[14]) / 2);
        for (Frame f : all) {
            double far = Math.sqrt(eye.distanceToSqr(Vec3.atCenterOf(f.at)));
            if (far > RANGE) continue;
            float x = (float) (f.at.getX() - eye.x), y = (float) (f.at.getY() - eye.y), z = (float) (f.at.getZ() - eye.z);
            // Thicker far away, so the lines never get thinner than a pixel or two.
            float o = 0.012f, t = Math.clamp((float) far * 0.0032f, 0.022f, 0.12f), x1 = x + 1 + o, y1 = y + f.height + o, z1 = z + 1 + o;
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

        private void face(int color, float... p) {
            for (int i = 0; i < 12; i += 3) {
                out.addVertex(pose, p[i], p[i + 1], p[i + 2]).setColor(color).setUv(u, v)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose, 0, 1, 0);
            }
        }
    }

    private static void draw(List<Ghost> all, Vec3 eye, PoseStack.Pose pose, VertexConsumer out) {
        long start = System.nanoTime();
        int faces = 0;
        for (Ghost g : all) {
            if (eye.distanceToSqr(Vec3.atCenterOf(g.at)) > RANGE * RANGE) continue;
            float x = (float) (g.at.getX() - eye.x), y = (float) (g.at.getY() - eye.y), z = (float) (g.at.getZ() - eye.z);
            for (Face f : MESHES.computeIfAbsent(g.state, Ghosts::mesh)) {
                float[] q = f.at;
                // Faces that look away are skipped: less to draw and easier to look through.
                if (f.out.dot(x + q[0], y + q[1], z + q[2]) >= 0) continue;
                faces++;
                for (int i = 0; i < 20; i += 5) {
                    out.addVertex(pose, x + q[i], y + q[i + 1], z + q[i + 2]).setColor(g.color)
                            .setUv(q[i + 3], q[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT)
                            .setNormal(pose, f.out.x, f.out.y, f.out.z);
                }
            }
        }
        lastFaces = faces;
        lastMicros = (System.nanoTime() - start) / 1000;
    }

    private static List<Face> mesh(BlockState state) {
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
        List<Face> faces = new ArrayList<>();
        for (BakedQuad quad : quads) {
            float[] q = corners(quad);
            // Faces lying on the ground would flicker against it.
            if (q[1] < 0.01f && q[6] < 0.01f && q[11] < 0.01f && q[16] < 0.01f) continue;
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

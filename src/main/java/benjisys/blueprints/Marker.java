package benjisys.blueprints;

import benjisys.blueprints.mixin.TextDisplayAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
//? if >=26.2 {
import net.minecraft.world.entity.EntityTypes;
//?} else {
/*import net.minecraft.world.entity.EntityType;
*///?}
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Vanilla display entities that exist only on this client. The server never hears about them. */
final class Marker {
    private static int nextId = -1_700_000_000;

    private Marker() {}

    /** Text lying flat, its top pointing in dir. */
    static Entity flat(ClientLevel level, String text, int color, float size, int dir) {
        Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(-90 * dir)).rotateX((float) Math.toRadians(-90));
        return text(level, text, color, turn.transform(new Vector3f(-0.0125f * size, -0.125f * size, 0)), turn, size, "fixed", 0);
    }

    /** Text that always faces the player. */
    static Entity label(ClientLevel level, String text, int color) {
        return text(level, text, color, new Vector3f(), new Quaternionf(), 0.45f, "center", 0x90000000);
    }

    private static Entity text(ClientLevel level, String text, int color, Vector3f move, Quaternionf turn, float size, String billboard, int background) {
        CompoundTag tag = base(move, turn, new Vector3f(size));
        tag.putString("billboard", billboard);
        tag.putInt("background", background);
        //? if >=26.2 {
        Display.TextDisplay e = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
        //?} else {
        /*Display.TextDisplay e = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
        *///?}
        finish(level, e, tag);
        ((TextDisplayAccess) e).blueprints$setText(Component.literal(text).withColor(color));
        return e;
    }

    private static CompoundTag base(Vector3f move, Quaternionf turn, Vector3f scale) {
        CompoundTag t = new CompoundTag(), light = new CompoundTag(), tag = new CompoundTag();
        t.put("translation", floats(move.x, move.y, move.z));
        t.put("left_rotation", floats(turn.x, turn.y, turn.z, turn.w));
        t.put("scale", floats(scale.x, scale.y, scale.z));
        t.put("right_rotation", floats(0, 0, 0, 1));
        light.putInt("sky", 15);
        light.putInt("block", 15);
        tag.put("transformation", t);
        tag.put("brightness", light);
        tag.putFloat("view_range", 2);
        return tag;
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) list.add(FloatTag.valueOf(v));
        return list;
    }

    private static Entity finish(ClientLevel level, Entity e, CompoundTag tag) {
        //? if >=1.21.6 {
        e.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag));
        //?} else {
        /*e.load(tag);
        *///?}
        e.setId(nextId++);
        return e;
    }
}

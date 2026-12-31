package benjisys.blueprints;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
//? if >=26.1 {
import net.minecraft.world.inventory.ContainerInput;
//?} else {
/*import net.minecraft.world.inventory.ClickType;
*///?}
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Right click on a ghost: takes that machine in the hand and lets the game place it there. One click, one block, normal reach. */
public final class EasyPlace {
    private static final class Placed {
        final BlockPos at;
        final String type;
        final int look, tick;
        /** The way the server's machine faces, -1 until it is there, and since when. */
        int dir = -1, since;
        /** What the game itself put there before the server answered. */
        BlockState guess;

        Placed(BlockPos at, String type, int look, int tick) { this.at = at; this.type = type; this.look = look; this.tick = tick; }
    }

    private static BlueprintMod mod;
    private static final List<Placed> recent = new ArrayList<>();
    private static int ticks;
    /** The hotbar slot this mod chose last, -1 once you chose another one. */
    private static int taken = -1;

    static void start(BlueprintMod m) { mod = m; }

    /** Called when the game is about to use the item in the hand. True stops the game from doing that. */
    public static boolean stops(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (mod == null || !mod.clicks() || player == null || mc.level == null || player.isSpectator() || player.containerMenu != player.inventoryMenu) return false;
        double reach = player.blockInteractionRange();
        Vec3 eye = player.getEyePosition();
        HitResult hit = mc.hitResult;
        double far = hit == null || hit.getType() == HitResult.Type.MISS ? reach : Math.min(reach, eye.distanceTo(hit.getLocation()));
        BlockPos beside = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b.getBlockPos().relative(b.getDirection()) : null;
        List<Overlay.Target> line = mod.targets(eye, eye.add(player.getViewVector(1).scale(far)), beside);
        if (line.isEmpty()) return false;
        Overlay.Target t = pick(line, player);
        // The server needs a moment to show the machine. Do not place a second one meanwhile.
        if (recent.stream().anyMatch(p -> p.at.equals(t.at()) && ticks - p.tick < 10)) return true;

        int slot = find(player.getInventory(), t);
        if (slot < 0) return no("You have no " + t.name() + " with you");
        int look = look(player);
        int face = t.dir() < 0 ? look : face(t);
        if (look != face) return no("Face " + Overlay.SIDES[face] + " to place this " + t.name());

        if (inside(player, t)) return no("Step back, you are standing where this " + t.name() + " goes");

        BlockPos below = t.at().below();
        BlockHitResult on = t.at().equals(beside) ? (BlockHitResult) hit : null;
        if (on == null || !on.getBlockPos().equals(below)) {
            // The point of that spot nearest to the eye, so a machine you can see is not called too far away.
            Vec3 top = new Vec3(Math.clamp(eye.x, t.at().getX() + 0.1, t.at().getX() + 0.9), t.at().getY(), Math.clamp(eye.z, t.at().getZ() + 0.1, t.at().getZ() + 0.9));
            if (!mc.level.getBlockState(below).isAir()) on = new BlockHitResult(top, Direction.UP, below, false);
            else if (on == null) return no(t.type().equals(PackMap.GLASS) ? "Aim at the side of the block next to it" : "There is no block under it to place it on");
            if (eye.distanceTo(on.getLocation()) > reach) return no("Too far away");
        }
        hold(mc, player, slot);
        taken = selected(player.getInventory());
        mc.hitResult = on;
        recent.removeIf(p -> p.at.equals(t.at()));
        recent.add(new Placed(t.at(), t.type(), look, ticks));
        return false;
    }

    /** The nearest ghost you can place right now, else the nearest one you carry the machine for. A machine you took in the hand yourself goes first. */
    private static Overlay.Target pick(List<Overlay.Target> line, LocalPlayer player) {
        Inventory bag = player.getInventory();
        PackMap.Item hand = selected(bag) == taken ? null : PackMap.item(bag.getItem(selected(bag)));
        List<Overlay.Target> mine = hand == null ? List.of() : line.stream().filter(t -> t.type().equals(hand.type())).toList();
        if (mine.isEmpty()) mine = line.stream().filter(t -> find(bag, t) >= 0).toList();
        if (mine.isEmpty()) return line.get(0);
        return mine.stream().filter(t -> (t.dir() < 0 || face(t) == look(player)) && !inside(player, t)).findFirst().orElse(mine.get(0));
    }

    /** The way to look so the machine ends up as planned. */
    private static int face(Overlay.Target t) { return (t.dir() - mod.turn(t.type())) & 3; }

    private static boolean inside(LocalPlayer player, Overlay.Target t) { return player.getBoundingBox().intersects(new AABB(t.at())); }

    /** Why the last click placed nothing. */
    static String why = "";

    private static boolean no(String why) {
        EasyPlace.why = why;
        BlueprintMod.say(why);
        return true;
    }

    /** The slot with this machine, the level closest to the planned one first. */
    private static int find(Inventory bag, Overlay.Target t) {
        int best = -1, off = Integer.MAX_VALUE;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            PackMap.Item m = PackMap.item(bag.getItem(i));
            if (m == null || !m.type().equals(t.type())) continue;
            int d = Math.abs(m.mk() - t.mk());
            if (d < off) { best = i; off = d; }
        }
        return best;
    }

    private static void hold(Minecraft mc, LocalPlayer player, int slot) {
        Inventory bag = player.getInventory();
        if (Inventory.isHotbarSlot(slot)) { select(bag, slot); return; }
        int free = free(bag);
        select(bag, free);
        // In the player's own window the slots 9 to 35 have the same number as in the inventory.
        //? if >=26.1 {
        mc.gameMode.handleContainerInput(player.inventoryMenu.containerId, slot, free, ContainerInput.SWAP, player);
        //?} else {
        /*mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, slot, free, ClickType.SWAP, player);
        *///?}
    }

    /** An empty hotbar slot, else one with another machine, so your tools stay where they are. */
    private static int free(Inventory bag) {
        for (int i = 0; i < Inventory.getSelectionSize(); i++) if (bag.getItem(i).isEmpty()) return i;
        for (int i = 0; i < Inventory.getSelectionSize(); i++) if (PackMap.item(bag.getItem(i)) != null) return i;
        return bag.getSuitableHotbarSlot();
    }

    static void select(Inventory bag, int slot) {
        //? if >=1.21.5 {
        bag.setSelectedSlot(slot);
        //?} else {
        /*bag.selected = slot;
        *///?}
    }

    private static int selected(Inventory bag) {
        //? if >=1.21.5 {
        return bag.getSelectedSlot();
        //?} else {
        /*return bag.selected;
        *///?}
    }

    private static int look(LocalPlayer player) { return (player.getDirection().get2DDataValue() + 2) & 3; }

    /**
     * The server does not say which way a machine ends up when you place it, so the first one of each kind teaches it:
     * how many quarters the machine stands turned from the way you looked.
     */
    static void tick(Minecraft mc) {
        ticks++;
        if (mc.player != null && selected(mc.player.getInventory()) != taken) taken = -1;
        recent.removeIf(p -> {
            int age = ticks - p.tick;
            BlockState now = mc.level == null ? null : mc.level.getBlockState(p.at);
            if (p.guess == null) p.guess = now;
            PackMap.Machine m = now == null ? null : mod.pack.at(now);
            // A slow server may need seconds to replace the game's own guess.
            if (m == null || !m.type().equals(p.type)) return age > 200;
            if (PackMap.BELTS.contains(p.type) || mod.pack.directions(m.type(), m.mk()) < 4) return age > 10;
            if (m.dir() != p.dir) { p.dir = m.dir(); p.since = ticks; }
            // Learned right away, before you can turn the machine by hand. The guess can look like a machine too: only believe it when it stays.
            if (ticks - p.since < (now.equals(p.guess) ? 60 : 4)) return false;
            mod.learn(p.type, (p.dir - p.look) & 3);
            return age > 10;
        });
    }
}

package benjisys.blueprints;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

/** A colour wheel with a bar for the brightness beside it. */
final class Wheel extends AbstractWidget {
    private static final Identifier DISC = Identifier.fromNamespaceAndPath("factoryblueprints", "wheel");
    private static final int SIZE = 256, BAR = 14, GAP = 12;
    private static boolean ready;
    private final IntConsumer changed;
    private float hue, sat, bright;
    private boolean onBar;

    /** size: of the wheel. The bar makes it wider. */
    Wheel(int x, int y, int size, int rgb, IntConsumer changed) {
        super(x, y, size + GAP + BAR, size, Component.literal("Colour wheel"));
        this.changed = changed;
        set(rgb);
        if (!ready) make();
        ready = true;
    }

    static int wide(int size) { return size + GAP + BAR; }

    void set(int rgb) {
        float[] c = Tint.hsv(rgb);
        // Grey and black have no hue: the mark stays where it was.
        if (c[1] > 0) hue = c[0];
        if (c[2] > 0) sat = c[1];
        bright = c[2];
    }

    private static void make() {
        NativeImage disc = new NativeImage(SIZE, SIZE, true);
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
            double dx = (x + 0.5) * 2 / SIZE - 1, dy = (y + 0.5) * 2 / SIZE - 1, far = Math.sqrt(dx * dx + dy * dy);
            int alpha = (int) Math.round(255 * Math.clamp((1 - far) * SIZE / 4, 0, 1));
            disc.setPixel(x, y, alpha << 24 | Tint.rgb(hue(dx, dy), (float) Math.min(1, far), 1));
        }
        //? if >=26.4 {
        /*Minecraft.getInstance().getTextureManager().registerProvider(DISC, new net.minecraft.client.renderer.texture.TextureProvider2d() {
            @Override
            public net.minecraft.client.renderer.texture.TextureContents prepareState(net.minecraft.server.packs.resources.ResourceManager rm, Identifier id) {
                NativeImage copy = new NativeImage(SIZE, SIZE, false);
                copy.copyFrom(disc);
                return new net.minecraft.client.renderer.texture.TextureContents(copy, null);
            }
        });
        *///?} elif >=1.21.5 {
        Minecraft.getInstance().getTextureManager().register(DISC, new net.minecraft.client.renderer.texture.DynamicTexture(() -> "colour wheel", disc));
        //?} else {
        /*Minecraft.getInstance().getTextureManager().register(DISC, new net.minecraft.client.renderer.texture.DynamicTexture(disc));
        *///?}
    }

    private static float hue(double dx, double dy) { return (float) ((Math.atan2(dy, dx) / (2 * Math.PI) + 1) % 1); }

    private void drag(double x, double y) {
        double r = height / 2.0, dx = (x - getX() - r) / r, dy = (y - getY() - r) / r;
        if (onBar) bright = (float) Math.clamp(1 - (y - getY()) / height, 0, 1);
        else {
            hue = hue(dx, dy);
            sat = (float) Math.min(1, Math.sqrt(dx * dx + dy * dy));
            // A black wheel would hide every colour you pick.
            if (bright == 0) bright = 1;
        }
        changed.accept(Tint.rgb(hue, sat, bright));
    }

    private void press(double x, double y) {
        onBar = x > getX() + height + GAP / 2.0;
        drag(x, y);
    }

    //? if >=1.21.9 {
    @Override
    public void onClick(net.minecraft.client.input.MouseButtonEvent e, boolean twice) { press(e.x(), e.y()); }

    @Override
    protected void onDrag(net.minecraft.client.input.MouseButtonEvent e, double dx, double dy) { drag(e.x(), e.y()); }
    //?} else {
    /*@Override
    public void onClick(double x, double y) { press(x, y); }

    @Override
    protected void onDrag(double x, double y, double dx, double dy) { drag(x, y); }
    *///?}

    //? if >=26.4 {
    /*@Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g) { paint(new Draw(g, Minecraft.getInstance().font)); }
    *///?} elif >=26.1 {
    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) { paint(new Draw(g, Minecraft.getInstance().font)); }
    //?} else {
    /*@Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) { paint(new Draw(g, Minecraft.getInstance().font)); }
    *///?}

    private void paint(Draw d) {
        int size = height, bar = getX() + size + GAP;
        d.picture(DISC, getX(), getY(), size, size, 0xFF000000 | Tint.rgb(0, 0, Math.max(0.15f, bright)));
        double turn = hue * 2 * Math.PI, far = sat * (size / 2.0 - 3);
        knob(d, getX() + size / 2 + (int) Math.round(Math.cos(turn) * far), getY() + size / 2 + (int) Math.round(Math.sin(turn) * far));
        d.sprite("track", bar - 1, getY() - 1, BAR + 2, size + 2);
        d.g().fillGradient(bar + 1, getY() + 3, bar + BAR - 1, getY() + size - 3, 0xFF000000 | Tint.rgb(hue, sat, 1), 0xFF000000);
        knob(d, bar + BAR / 2, getY() + 3 + Math.round((1 - bright) * (size - 6)));
    }

    private void knob(Draw d, int x, int y) {
        d.fill(x - 6, y - 6, 12, 12, 0xFFFFFFFF);
        d.fill(x - 5, y - 5, 10, 10, 0xFF10151D);
        d.fill(x - 4, y - 4, 8, 8, 0xFF000000 | Tint.rgb(hue, sat, bright));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}

package benjisys.blueprints;

import net.minecraft.client.gui.Font;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The few drawing calls the windows need, the same on every game version. */
//? if >=26.1 {
record Draw(GuiGraphicsExtractor g, Font font) {
//?} else {
/*record Draw(GuiGraphics g, Font font) {
*///?}
    void sprite(String name, int x, int y, int w, int h) {
        Identifier id = Identifier.fromNamespaceAndPath("factoryblueprints", name);
        //? if >=26.4 {
        /*g.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, id, x, y, w, h);
        *///?} elif >=1.21.6 {
        g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, w, h);
        //?} else {
        /*g.blitSprite(net.minecraft.client.renderer.RenderType::guiTextured, id, x, y, w, h);
        *///?}
    }

    /** Text cut off at width w. */
    /** A whole texture at this size. */
    void picture(Identifier id, int x, int y, int w, int h, int tint) {
        //? if >=26.4 {
        /*g.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, id, x, y, 0f, 0f, w, h, w, h, tint);
        *///?} elif >=1.21.6 {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, w, h, tint);
        //?} else {
        /*g.blit(net.minecraft.client.renderer.RenderType::guiTextured, id, x, y, 0f, 0f, w, h, w, h, tint);
        *///?}
    }

    /** Text cut off at width w. */
    void text(String s, int x, int y, int w, int color) {
        String cut = font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - font.width("...")) + "...";
        //? if >=26.1 {
        g.text(font, cut, x, y, 0xFF000000 | color, true);
        //?} else {
        /*g.drawString(font, cut, x, y, 0xFF000000 | color, true);
        *///?}
    }

    void item(ItemStack stack, int x, int y) {
        //? if >=26.1 {
        g.item(stack, x, y);
        //?} else {
        /*g.renderItem(stack, x, y);
        *///?}
    }

    void fill(int x, int y, int w, int h, int argb) { g.fill(x, y, x + w, y + h, argb); }
}

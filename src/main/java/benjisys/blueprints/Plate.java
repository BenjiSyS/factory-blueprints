package benjisys.blueprints;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

/** A riveted steel button. */
final class Plate extends AbstractButton {
    private final String look;
    private final Runnable run;

    Plate(String text, String look, int x, int y, int w, int h, Runnable run) {
        super(x, y, w, h, Component.literal(text));
        this.look = look; this.run = run;
    }

    //? if >=1.21.9 {
    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers input) { run.run(); }
    //?} else {
    /*@Override
    public void onPress() { run.run(); }
    *///?}

    //? if >=26.4 {
    /*@Override
    protected void extractContents(GuiGraphicsExtractor g) { paint(new Draw(g, Minecraft.getInstance().font)); }
    *///?} elif >=26.1 {
    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) { paint(new Draw(g, Minecraft.getInstance().font)); }
    //?} elif >=1.21.11 {
    /*@Override
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partial) { paint(new Draw(g, Minecraft.getInstance().font)); }
    *///?} else {
    /*@Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) { paint(new Draw(g, Minecraft.getInstance().font)); }
    *///?}

    private void paint(Draw d) {
        boolean on = isHovered() || isFocused();
        d.sprite(on && look.equals("button") ? "button_hover" : look, getX(), getY(), getWidth(), getHeight());
        String s = getMessage().getString();
        d.text(s, getX() + (getWidth() - d.font().width(s) + 1) / 2, getY() + (getHeight() - 8) / 2, getWidth(), on ? 0xFFF08A : 0xFFFFFF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}

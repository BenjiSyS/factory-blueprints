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
    /** What a right click does. Null for most buttons. */
    Runnable back;
    String icon;
    int dot;
    Boolean enabledState;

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

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean twice) { return back(e.x(), e.y(), e.button()) || super.mouseClicked(e, twice); }
    //?} else {
    /*@Override
    public boolean mouseClicked(double x, double y, int button) { return back(x, y, button) || super.mouseClicked(x, y, button); }
    *///?}

    private boolean back(double x, double y, int button) {
        if (back == null || button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT || !isMouseOver(x, y)) return false;
        playDownSound(Minecraft.getInstance().getSoundManager());
        back.run();
        return true;
    }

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
        if (icon != null) {
            d.sprite(icon, getX() + (getWidth() - 12) / 2, getY() + (getHeight() - 12) / 2, 12, 12);
            return;
        }
        String s = enabledState == null ? getMessage().getString() : enabledState ? "On" : "Off";
        if (dot != 0) {
            int x = getX() + (getWidth() - d.font().width(s) - 13) / 2;
            d.fill(x, getY() + (getHeight() - 10) / 2, 10, 10, 0xFF10151D);
            d.fill(x + 1, getY() + (getHeight() - 8) / 2, 8, 8, dot);
            d.text(s, x + 13, getY() + (getHeight() - 8) / 2, getWidth() - 13, on ? 0xFFF08A : 0xFFFFFF);
            return;
        }
        d.text(s, getX() + (getWidth() - d.font().width(s) + 1) / 2, getY() + (getHeight() - 8) / 2, getWidth(), on ? 0xFFF08A : 0xFFFFFF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}

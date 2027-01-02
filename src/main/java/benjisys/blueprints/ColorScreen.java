package benjisys.blueprints;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;

/** Pick one colour: on the wheel, or as a hex code. */
final class ColorScreen extends SteelScreen {
    private final SettingsScreen back;
    private final BlueprintMod mod;
    private final Tint tint;
    private Wheel wheel;
    private EditBox code;
    private boolean typing = true;

    ColorScreen(SettingsScreen back, BlueprintMod mod, Tint tint) {
        super(tint.title, 32);
        this.back = back; this.mod = mod; this.tint = tint;
    }

    private int size() { return Math.min(listH - 20, listW - 150); }

    private int side() { return listX + 12 + Wheel.wide(size()) + 16; }

    @Override
    protected void init() {
        super.init();
        wheel = addRenderableWidget(new Wheel(listX + 12, listY + (listH - size()) / 2, size(), tint.now(), rgb -> { tint.set(rgb); show(); }));
        code = new EditBox(font, side() + 8, listY + 74, 70, 12, net.minecraft.network.chat.Component.literal("Hex code"));
        code.setBordered(false);
        code.setMaxLength(7);
        code.setResponder(s -> {
            int rgb = Tint.read(s);
            code.setTextColor(rgb < 0 ? 0xFFFF8A8A : 0xFFFFFFFF);
            if (!typing || rgb < 0) return;
            tint.set(rgb);
            wheel.set(rgb);
        });
        show();
        addRenderableWidget(code);
    }

    /** Writes the colour of the wheel in the box. */
    private void show() {
        typing = false;
        code.setValue(Tint.hex(tint.now()));
        typing = true;
    }

    @Override
    void paintFoot(Draw d) {
        int at = side(), room = listX + listW - at - 10;
        d.text(tint.about, x + 14, footY + 6, w - 190, SOFT);
        d.sprite("frame", at, listY + 14, Math.min(room, 84), 34);
        d.fill(at + 3, listY + 17, Math.min(room, 84) - 6, 28, 0xFF000000 | tint.now());
        d.text("Hex code", at, listY + 56, room, SOFT);
        d.sprite("card", at, listY + 68, Math.min(room, 84), 20);
    }

    @Override
    void buildFoot() {
        plate("Normal colour", "button", x + w - 158, footY, 82, 20, () -> { tint.set(tint.normal); wheel.set(tint.normal); show(); });
        plate("Done", "button_green", x + w - 72, footY, 62, 20, this::onClose);
    }

    @Override
    public void onClose() {
        mod.recolor();
        Minecraft.getInstance().setScreenAndShow(back);
    }

    @Override
    int rows() { return 0; }

    @Override
    String note() { return ""; }

    @Override
    void buildRow(int row, int x, int y, int w) {}

    @Override
    void paintRow(Draw d, int row, int x, int y, int w) {}
}

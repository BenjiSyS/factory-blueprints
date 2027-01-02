package benjisys.blueprints;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

/** The window both screens share: steel frame, striped title, a blueprint sheet with a scrolling list, buttons below. */
abstract class SteelScreen extends Screen {
    static final int WHITE = 0xFFFFFF, SOFT = 0xD5E6F7, GOLD = 0xFFD83D;
    private static final int TITLE = 24;
    int x, y, w, h, listX, listY, listW, listH, footY;
    private final int rowH;
    private int first;

    void top() { first = 0; }

    SteelScreen(String title, int rowH) {
        super(Component.literal(title));
        this.rowH = rowH;
    }

    abstract int rows();

    abstract void buildRow(int row, int x, int y, int w);

    abstract void paintRow(Draw d, int row, int x, int y, int w);

    abstract void buildFoot();

    abstract String note();

    /** Height of the part with the buttons. */
    int foot() { return 34; }

    void paintFoot(Draw d) {}

    @Override
    protected void init() {
        w = Math.min(width - 12, 400);
        h = Math.min(height - 12, 270);
        x = (width - w) / 2; y = (height - h) / 2;
        listX = x + 10; listY = y + 12 + TITLE; listW = w - 20; footY = y + h - foot() + 4;
        listH = footY - 6 - listY;
        first = Math.clamp(first, 0, Math.max(0, rows() - fit()));
        for (int i = 0; i < shown(); i++) buildRow(first + i, rowX(), rowY(i), rowW());
        addRenderableWidget(new Plate("x", "button_red", x + w - 28, y + 11, 18, 18, this::onClose));
        buildFoot();
    }

    private int fit() { return Math.max(1, (listH - 10) / rowH); }

    private int shown() { return Math.min(fit(), rows() - first); }

    private int rowX() { return listX + 6; }

    private int rowY(int i) { return listY + 6 + i * rowH; }

    private int rowW() { return listW - 12 - (rows() > fit() ? 9 : 0); }

    Plate plate(String text, String look, int x, int y, int w, int h, Runnable run) { return addRenderableWidget(new Plate(text, look, x, y, w, h, run)); }

    void refresh() { rebuildWidgets(); }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double up) {
        int to = Math.clamp(first - (int) Math.signum(up), 0, Math.max(0, rows() - fit()));
        if (to != first) { first = to; rebuildWidgets(); }
        return true;
    }

    //? if >=26.4 {
    /*@Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        paint(new Draw(g, font));
        super.extractRenderState(g);
    }
    *///?} elif >=26.1 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        paint(new Draw(g, font));
        super.extractRenderState(g, mouseX, mouseY, partial);
    }
    //?} elif >=1.21.6 {
    /*@Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        paint(new Draw(g, font));
        super.render(g, mouseX, mouseY, partial);
    }
    *///?} else {
    /*// These versions blur everything drawn before the background, so the window comes after it.
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        paint(new Draw(g, font));
    }
    *///?}

    private void paint(Draw d) {
        d.sprite("window", x, y, w, h);
        d.sprite("stripes", x + 10, y + 11, w - 40, 18);
        d.fill(x + 10, y + 11, font.width(getTitle().getString()) + 14, 18, 0xFF4A5A6A);
        d.text(getTitle().getString(), x + 16, y + 16, w - 60, GOLD);
        d.sprite("grid", listX + 2, listY + 2, listW - 4, listH - 4);
        d.fill(listX + 2, listY + 2, listW - 4, listH - 4, 0x70102A50);
        d.sprite("frame", listX, listY, listW, listH);
        for (int i = 0; i < shown(); i++) paintRow(d, first + i, rowX(), rowY(i), rowW());
        paintFoot(d);
        if (rows() == 0) d.text(note(), listX + 12, listY + listH / 2 - 4, listW - 24, WHITE);
        if (rows() > fit()) {
            int track = listH - 12, thumb = Math.max(16, track * fit() / rows());
            d.sprite("track", listX + listW - 14, listY + 6, 8, track);
            d.sprite("thumb", listX + listW - 14, listY + 6 + (track - thumb) * first / (rows() - fit()), 8, thumb);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

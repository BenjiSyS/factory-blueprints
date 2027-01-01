package benjisys.blueprints;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.MultiLineEditBox;
//? if <1.21.6 {
/*import net.minecraft.network.chat.Component;
*///?}

/** Write what is wrong or what you want, and send it. */
final class ReportScreen extends SteelScreen {
    // Kept when the window closes, so nobody has to type it twice.
    private static String draft = "";
    private static boolean idea, sending;
    private static String status = "";
    private final MenuScreen menu;
    private MultiLineEditBox box;
    /** A clicked button takes the focus; the next tick gives it back, so you can go on typing. */
    private boolean refocus;

    ReportScreen(MenuScreen menu) {
        super("Bug / feature", 32);
        this.menu = menu;
        if (!sending) status = "";
    }

    @Override
    protected void init() {
        super.init();
        // The counter of the box is drawn below it, the scroll bar on its right.
        int bx = listX + 6, by = listY + 18, bw = listW - 20, bh = listH - 38;
        //? if >=1.21.6 {
        box = MultiLineEditBox.builder().setX(bx).setY(by).setShowBackground(false).build(font, bw, bh, getTitle());
        //?} else {
        /*box = new MultiLineEditBox(font, bx, by, bw, bh, Component.empty(), getTitle()) {
            @Override
            protected void renderBackground(net.minecraft.client.gui.GuiGraphics g) {}
        };
        *///?}
        box.setCharacterLimit(Online.MAX_TEXT);
        box.setValue(draft);
        box.setValueListener(s -> draft = s);
        addRenderableWidget(box);
        setInitialFocus(box);
    }

    @Override
    int foot() { return 74; }

    @Override
    void buildFoot() {
        int half = (w - 24) / 2, a = x + 10, b = x + 14 + half;
        plate("Something is wrong", idea ? "button" : "button_green", a, footY, half, 20, () -> choose(false));
        plate("I have an idea", idea ? "button_green" : "button", b, footY, half, 20, () -> choose(true));
        plate("Back", "button", a, footY + 40, half, 20, this::onClose);
        plate("Send", "button_green", b, footY + 40, half, 20, this::send);
    }

    private void choose(boolean wish) {
        idea = wish;
        refocus = true;
        refresh();
    }

    @Override
    public void tick() {
        if (refocus) setFocused(box);
        refocus = false;
    }

    @Override
    void paintFoot(Draw d) {
        d.text(idea ? "What should the mod be able to do?" : "What went wrong, and what did you do just before?", listX + 10, listY + 7, listW - 20, GOLD);
        d.fill(listX + 6, listY + 18, listW - 20, listH - 38, 0x90081830);
        String along = "Shown on a public page with: " + Minecraft.getInstance().getUser().getName() + ", version " + Online.version();
        d.text(status.isEmpty() ? along : status, x + 12, footY + 26, w - 24, status.isEmpty() ? SOFT : GOLD);
    }

    private void send() {
        if (sending) return;
        refocus = true;
        String text = draft.strip();
        if (text.length() < 5) { status = "Write a few words first."; return; }
        sending = true;
        status = "Sending...";
        Minecraft mc = Minecraft.getInstance();
        Online.report(idea, mc.getUser().getName(), text).thenAccept(problem -> mc.execute(() -> {
            sending = false;
            status = problem == null ? "Sent, thank you. The chat tells you when it is done." : problem;
            if (problem != null) return;
            draft = "";
            box.setValue("");
        }));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double up) { return box.mouseScrolled(mouseX, mouseY, sideways, up); }

    @Override
    public void onClose() { Minecraft.getInstance().setScreenAndShow(menu); }

    @Override
    int rows() { return 0; }

    @Override
    String note() { return ""; }

    @Override
    void buildRow(int row, int x, int y, int w) {}

    @Override
    void paintRow(Draw d, int row, int x, int y, int w) {}
}

package cat.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;

/** Przesuwanie elementów myszą, zmiana rozmiaru kółkiem. */
public class HudEditScreen extends CatScreen {
    private String dragging;
    private double grabX, grabY;
    private int guideX = -1, guideY = -1;

    @Override
    protected void init() {
        buttons.clear();
        button(() -> "Gotowe", width / 2 - 82, height / 2 + 14, 80, 20, this::close).color = Ui.GREEN;
        button(() -> "Resetuj", width / 2 + 2, height / 2 + 14, 80, 20, () -> CatClient.config.resetPositions());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        if (client.world == null) super.renderBackground(ctx, mx, my, delta);
        else ctx.fill(0, 0, width, height, 0x60000000);
    }

    private String at(double mx, double my) {
        String found = null;
        for (var e : Mods.ALL.entrySet()) {
            var m = CatClient.config.mods.get(e.getKey());
            if (!e.getValue().hud() || !m.on) continue;
            int[] b = Hud.bounds(e.getKey(), m, width, height, true);
            if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) found = e.getKey();
        }
        return found;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        frame();
        super.render(ctx, mx, my, delta);
        for (int x = width / 2 % 20; x < width; x += 20) ctx.fill(x, 0, x + 1, height, 0x18FFFFFF);
        for (int y = height / 2 % 20; y < height; y += 20) ctx.fill(0, y, width, y + 1, 0x18FFFFFF);
        if (dragging != null && guideX >= 0) ctx.fill(guideX, 0, guideX + 1, height, Ui.ACCENT);
        if (dragging != null && guideY >= 0) ctx.fill(0, guideY, width, guideY + 1, Ui.ACCENT);
        ctx.drawCenteredTextWithShadow(textRenderer, "Przeciągaj elementy myszą", width / 2, height / 2 - 14, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Kółko myszy zmienia rozmiar", width / 2, height / 2 - 2, 0xFFC0B8D8);
        drawButtons(ctx, mx, my);
        Hud.draw(ctx, true);
        String hover = dragging != null ? dragging : at(mx, my);
        for (var e : Mods.ALL.entrySet()) {
            var m = CatClient.config.mods.get(e.getKey());
            if (!e.getValue().hud() || !m.on) continue;
            int[] b = Hud.bounds(e.getKey(), m, width, height, true);
            boolean h = e.getKey().equals(hover);
            float pulse = 0.7f + 0.3f * (float) Math.sin(Ui.time() * 7f);
            ctx.drawStrokedRectangle(b[0], b[1], b[2], b[3], h ? Ui.alpha(0xFFFFFF80, pulse) : 0x50FFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        String key = at(click.x(), click.y());
        if (key == null) return super.mouseClicked(click, doubled);
        int[] b = Hud.bounds(key, CatClient.config.mods.get(key), width, height, true);
        dragging = key;
        grabX = click.x() - b[0];
        grabY = click.y() - b[1];
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(click, dx, dy);
        var m = CatClient.config.mods.get(dragging);
        int[] b = Hud.bounds(dragging, m, width, height, true);
        int x = (int) (click.x() - grabX), y = (int) (click.y() - grabY);
        guideX = guideY = -1;
        // Przyciąganie do krawędzi i środka ekranu.
        if (Math.abs(x - 5) < 4) x = guideX = 5;
        else if (Math.abs(x + b[2] / 2 - width / 2) < 4) { x = width / 2 - b[2] / 2; guideX = width / 2; }
        if (Math.abs(y - 5) < 4) y = guideY = 5;
        else if (Math.abs(y + b[3] / 2 - height / 2) < 4) { y = height / 2 - b[3] / 2; guideY = height / 2; }
        m.x = x >= width - b[2] - 3 ? Mods.RIGHT : Math.max(0, x);
        m.y = Math.max(0, Math.min(height - b[3], y));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        String key = at(mx, my);
        if (key != null) CatClient.config.mods.get(key).resize(v > 0 ? 0.25f : -0.25f);
        return true;
    }

    @Override
    public void close() {
        CatClient.config.save();
        client.setScreen(new MenuScreen());
    }
}

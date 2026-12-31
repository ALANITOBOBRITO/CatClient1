package cat.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class MenuScreen extends Screen {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFF5555, 0xFF55FF55, 0xFF55FFFF, 0xFFFFAA00, 0xFFFF55FF};
    private String search = "";
    private Config.Mod dragging;

    public MenuScreen() { super(Text.literal("Cat Client")); }

    @Override
    protected void init() {
        var field = new TextFieldWidget(textRenderer, width / 2 - 130, 30, 180, 20, Text.literal("Search"));
        field.setText(search);
        field.setChangedListener(s -> { if (!s.equals(search)) { search = s; clearAndInit(); setFocused(children().get(0)); } });
        addDrawableChild(field);
        button(CatClient.config.dark ? "Light" : "Dark", width / 2 + 55, 30, 75, () -> CatClient.config.dark ^= true);
        int y = 56;
        for (var e : CatClient.config.mods.entrySet()) {
            if (!e.getKey().toLowerCase().contains(search.toLowerCase())) continue;
            var m = e.getValue();
            button(e.getKey() + (m.on ? ": ON" : ": OFF"), width / 2 - 130, y, 100, () -> m.on ^= true);
            if (!e.getKey().equals("Zoom")) {
                button("Color", width / 2 - 28, y, 38, () -> m.color = next(m.color));
                button("Size", width / 2 + 12, y, 34, () -> m.scale = m.scale >= 2f ? 0.75f : m.scale + 0.25f);
                button("BG", width / 2 + 48, y, 24, () -> m.background ^= true);
                button("Shadow", width / 2 + 74, y, 56, () -> m.shadow ^= true);
            }
            y += 22;
        }
    }

    private static int next(int c) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == c) return COLORS[(i + 1) % COLORS.length];
        return COLORS[0];
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> { action.run(); clearAndInit(); })
                .dimensions(x, y, w, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        boolean dark = CatClient.config.dark;
        ctx.fill(width / 2 - 140, 8, width / 2 + 140, 172, dark ? 0xE0181820 : 0xE0F0F0F5);
        ctx.drawCenteredTextWithShadow(textRenderer, "Cat Client (drag the HUD text to move it)", width / 2, 16,
                dark ? 0xFFFFFFFF : 0xFF5040A0);
        super.render(ctx, mouseX, mouseY, delta);
        CatClient.drawHud(ctx);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (var e : CatClient.config.mods.entrySet()) {
            var m = e.getValue();
            String s = CatClient.text(e.getKey());
            if (m.on && s != null && click.x() >= m.x && click.x() <= m.x + textRenderer.getWidth(s) * m.scale
                    && click.y() >= m.y && click.y() <= m.y + 10 * m.scale) {
                dragging = m;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(click, dx, dy);
        dragging.x = (int) click.x();
        dragging.y = (int) click.y();
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return super.mouseReleased(click);
    }

    @Override
    public void close() { CatClient.config.save(); super.close(); }

    @Override
    public boolean shouldPause() { return false; }
}

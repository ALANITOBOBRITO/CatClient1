package cat.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.List;

public abstract class CatScreen extends Screen {
    record Btn(String label, int x, int y, int w, Runnable action) {
        boolean over(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + 20; }
    }
    final List<Btn> buttons = new ArrayList<>();

    CatScreen() { super(Text.literal("Cat Client")); }

    static void round(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 2, y, x + w - 2, y + h, color);
        ctx.fill(x, y + 2, x + 2, y + h - 2, color);
        ctx.fill(x + w - 2, y + 2, x + w, y + h - 2, color);
    }

    void drawButtons(DrawContext ctx, int mx, int my) {
        for (var b : buttons) {
            round(ctx, b.x, b.y, b.w, 20, b.over(mx, my) ? 0xFF7C5CFF : 0xE0302552);
            ctx.drawCenteredTextWithShadow(textRenderer, b.label, b.x + b.w / 2, b.y + 6, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (var b : List.copyOf(buttons))
            if (click.button() == 0 && b.over(click.x(), click.y())) {
                b.action.run();
                return true;
            }
        return super.mouseClicked(click, doubled);
    }
}

package cat.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public abstract class CatScreen extends Screen {
    static class Btn {
        final Supplier<String> label;
        final int x, y, w, h;
        final Runnable action;
        int color = 0;
        float hover, delay = -1;

        Btn(Supplier<String> label, int x, int y, int w, int h, Runnable action) {
            this.label = label;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.action = action;
        }
        boolean over(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    final List<Btn> buttons = new ArrayList<>();
    private long last = System.nanoTime();
    /** Sekundy od otwarcia ekranu i od poprzedniej klatki. */
    float age, dt;

    CatScreen() { super(Text.literal("Cat Client")); }

    Btn button(Supplier<String> label, int x, int y, int w, int h, Runnable action) {
        var b = new Btn(label, x, y, w, h, action);
        buttons.add(b);
        return b;
    }

    void frame() {
        long now = System.nanoTime();
        dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        age += dt;
    }

    void drawButtons(DrawContext ctx, int mx, int my) {
        for (var b : buttons) {
            float in = b.delay < 0 ? 1f : Ui.easeBack((age - b.delay) / 0.45f);
            if (in <= 0f) continue;
            b.hover = Ui.approach(b.hover, b.over(mx, my) ? 1f : 0f, 16f, dt);
            int slide = b.delay < 0 ? 0 : Math.round((1f - in) * (width / 2f + b.w));
            int x = b.x - slide, y = b.y - Math.round(b.hover);
            int color = Ui.mix(b.color != 0 ? b.color : Ui.buttonColor(), Ui.ACCENT, b.hover);
            Ui.block(ctx, x, y, b.w, b.h, color);
            if (b.hover > 0.05f) ctx.drawStrokedRectangle(x, y, b.w, b.h, Ui.alpha(0xFFFFFFFF, b.hover));
            ctx.drawCenteredTextWithShadow(textRenderer, b.label.get(), x + b.w / 2, y + (b.h - 8) / 2,
                    Ui.mix(0xFFFFFFFF, 0xFFFFFFA0, b.hover));
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (var b : List.copyOf(buttons))
            if (click.button() == 0 && b.over(click.x(), click.y())) {
                Ui.click();
                b.action.run();
                return true;
            }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean shouldPause() { return false; }
}

package cat.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.particle.ParticlesMode;

public class MenuScreen extends CatScreen {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFF5555, 0xFF55FF55, 0xFF55FFFF, 0xFFFFAA00, 0xFFFF55FF};
    private String search = "", selected = "FPS";
    private Config.Mod dragging;


    @Override
    protected void init() {
        buttons.clear();
        var field = new TextFieldWidget(textRenderer, width / 2 - 130, 30, 180, 20, Text.literal("Szukaj"));
        field.setText(search);
        field.setChangedListener(s -> { if (!s.equals(search)) { search = s; clearAndInit(); setFocused(children().get(0)); } });
        addDrawableChild(field);
        button(CatClient.config.dark ? "Jasny" : "Ciemny", width / 2 + 55, 30, 75, () -> CatClient.config.dark ^= true);
        int i = 0;
        for (var e : CatClient.config.mods.entrySet()) {
            String key = e.getKey();
            if (!label(key).toLowerCase().contains(search.toLowerCase())) continue;
            var m = e.getValue();
            int x = width / 2 - 168 + (i % 3) * 114, y = 56 + (i / 3) * 22;
            button((m.on ? "§a● " : "§7○ ") + label(key), x, y, 90, () -> m.on ^= true);
            if (CatClient.text(key) != null) button("⚙", x + 91, y, 20, () -> selected = key);
            i++;
        }
        var m = CatClient.config.mods.get(selected);
        if (m != null) {
            button("Kolor", width / 2 - 110, 172, 52, () -> m.color = next(m.color));
            button("Skala " + m.scale, width / 2 - 55, 172, 62, () -> m.scale = m.scale >= 2f ? 0.75f : m.scale + 0.25f);
            button("Tło", width / 2 + 10, 172, 40, () -> m.background ^= true);
            button("Cień", width / 2 + 53, 172, 40, () -> m.shadow ^= true);
        }
        button("Profil: " + Config.profile(), width / 2 - 110, 196, 100, () -> Config.nextProfile());
        button("Zwiększ FPS", width / 2 - 7, 196, 100, () -> {
            var o = client.options;
            o.getViewDistance().setValue(8);
            o.getEntityShadows().setValue(false);
            o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
            o.getParticles().setValue(ParticlesMode.MINIMAL);
            o.write();
        });
    }

    private static String label(String key) {
        return switch (key) {
            case "Coordinates" -> "Współrzędne";
            case "Keystrokes" -> "Klawisze";
            case "Zoom" -> "Przybliżenie";
            case "Direction" -> "Kierunek";
            case "Clock" -> "Zegar";
            case "Memory" -> "Pamięć";
            case "Armor" -> "Zbroja";
            case "Effects" -> "Efekty";
            case "Sprint" -> "Auto sprint";
            default -> key;
        };
    }

    private static int next(int c) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == c) return COLORS[(i + 1) % COLORS.length];
        return COLORS[0];
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        buttons.add(new Btn(label, x, y, w, () -> { action.run(); clearAndInit(); }));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        boolean dark = CatClient.config.dark;
        round(ctx, width / 2 - 176, 7, 352, 217, 0xFF7C5CFF);
        round(ctx, width / 2 - 175, 8, 350, 215, dark ? 0xF014101F : 0xF0F0ECFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Cat Client (przeciągaj napisy myszą)", width / 2, 16,
                dark ? 0xFFFFFFFF : 0xFF5040A0);
        super.render(ctx, mouseX, mouseY, delta);
        drawButtons(ctx, mouseX, mouseY);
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
    public void close() {
        CatClient.config.save();
        client.setScreen(client.world == null ? new CatTitleScreen() : null);
    }

    @Override
    public boolean shouldPause() { return false; }
}

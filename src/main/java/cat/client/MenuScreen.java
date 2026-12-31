package cat.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MenuScreen extends CatScreen {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFF5555, 0xFFFFAA00, 0xFFFFFF55, 0xFF55FF55, 0xFF55FFFF, 0xFF5C8DFF, 0xFFB388FF, 0xFFFF7AC8};
    private static final String[] TABS = {"Wszystkie", "Ekran", "Gra"};
    private static final int CARD = 28;

    private final Map<String, float[]> anim = new HashMap<>();
    private TextFieldWidget field;
    private String search = "", selected, message = "";
    private int tab, px, py, pw, ph;
    private float scroll, scrollTo, page, tabY = -1, messageAge = 9f;

    @Override
    protected void init() {
        buttons.clear();
        pw = Math.min(360, width - 8);
        ph = Math.min(218, height - 12);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        field = new TextFieldWidget(textRenderer, px + pw - 124, py + 9, 114, 16, Text.literal("Szukaj"));
        field.setPlaceholder(Text.literal("Szukaj..."));
        field.setText(search);
        field.setChangedListener(s -> { search = s; selected = null; scrollTo = 0; });
        addSelectableChild(field);
        int x = px + 8, y = py + ph - 10;
        button(() -> Ui.dark() ? "Motyw: noc" : "Motyw: dzień", x, y - 18, 84, 17, () -> CatClient.config.dark ^= true);
        button(() -> "Profil: " + Config.profile(), x, y - 37, 84, 17, () -> { Config.nextProfile(); say("Wczytano profil " + Config.profile()); });
        button(() -> "Więcej FPS", x, y - 56, 84, 17, this::boost);
        button(() -> "Układ ekranu", x, y - 75, 84, 17, () -> client.setScreen(new HudEditScreen())).color = 0xFF6D45C9;
    }

    private void say(String s) { message = s; messageAge = 0f; }

    private void boost() {
        var o = client.options;
        o.getViewDistance().setValue(8);
        o.getEntityShadows().setValue(false);
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getParticles().setValue(ParticlesMode.MINIMAL);
        o.write();
        say("Ustawiono lekką grafikę");
    }

    private List<String> visible() {
        var out = new ArrayList<String>();
        Mods.ALL.forEach((k, i) -> {
            if ((tab == 0 || (tab == 1) == i.hud()) && i.name().toLowerCase().contains(search.toLowerCase())) out.add(k);
        });
        return out;
    }

    private int listX() { return px + 100; }
    private int listY() { return py + 32; }
    private int listW() { return pw - 110; }
    private int listH() { return ph - 42; }
    private int cardW() { return (listW() - 12) / 2; }
    private int maxScroll() { return Math.max(0, (visible().size() + 1) / 2 * (CARD + 3) - listH() + 3); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        frame();
        super.render(ctx, mx, my, delta);
        float s = 0.7f + 0.3f * Ui.easeBack(age / 0.3f);
        var mat = ctx.getMatrices();
        mat.pushMatrix();
        mat.translate(width / 2f, height / 2f);
        mat.scale(s, s);
        mat.translate(-width / 2f, -height / 2f);

        Ui.panel(ctx, px, py, pw, ph);
        Ui.cat(ctx, px + 10, py + 9, 1, Ui.time());
        ctx.drawText(textRenderer, "CAT CLIENT", px + 30, py + 13, Ui.rainbow(0f), true);
        field.render(ctx, mx, my, delta);

        float want = py + 32 + tab * 18;
        tabY = tabY < 0 ? want : Ui.approach(tabY, want, 18f, dt);
        Ui.slot(ctx, px + 8, Math.round(tabY), 84, 16, Ui.ACCENT);
        for (int i = 0; i < TABS.length; i++)
            ctx.drawText(textRenderer, TABS[i], px + 14, py + 36 + i * 18, i == tab ? 0xFFFFFFFF : Ui.softColor(), i == tab);
        drawButtons(ctx, mx, my);

        messageAge += dt;
        if (messageAge < 2.5f) ctx.drawCenteredTextWithShadow(textRenderer, message, width / 2,
                py + ph + 2 - Math.round(Ui.easeOut(messageAge / 0.3f) * 9), Ui.alpha(0xFF8CFF8C, Math.max(0.05f, (2.5f - messageAge) * 2)));

        Ui.slot(ctx, listX(), listY(), listW(), listH(), Ui.slotColor());
        ctx.enableScissor(listX() + 1, listY() + 1, listX() + listW() - 1, listY() + listH() - 1);
        page = Ui.approach(page, selected == null ? 0f : 1f, 14f, dt);
        int shift = Math.round(page * listW());
        if (page < 0.99f) list(ctx, mx, my, -shift);
        if (selected != null) details(ctx, mx, my, listW() - shift);
        ctx.disableScissor();
        mat.popMatrix();
    }

    private void list(DrawContext ctx, int mx, int my, int shift) {
        scrollTo = Math.max(0, Math.min(maxScroll(), scrollTo));
        scroll = Ui.approach(scroll, scrollTo, 16f, dt);
        var keys = visible();
        if (keys.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, "Kot nic nie znalazł", listX() + listW() / 2 + shift, listY() + 40, Ui.softColor());
        boolean inside = selected == null && in(mx, my, listX(), listY(), listW(), listH());
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            int x = cardX(i) + shift, y = cardY(i);
            var a = anim.computeIfAbsent(key, k -> new float[]{0f, CatClient.config.mods.get(k).on ? 1f : 0f});
            a[0] = Ui.approach(a[0], inside && in(mx, my, x, y, cardW(), CARD) ? 1f : 0f, 16f, dt);
            a[1] = Ui.approach(a[1], CatClient.config.mods.get(key).on ? 1f : 0f, 14f, dt);
            if (y > listY() + listH() || y + CARD < listY()) continue;
            int rise = Math.round((1f - Ui.easeOut((age - 0.1f - i * 0.025f) / 0.35f)) * 40);
            y += rise;
            Ui.block(ctx, x, y, cardW(), CARD, Ui.light(Ui.panelColor(), 0.12f * a[0]));
            if (a[0] > 0.05f) ctx.drawStrokedRectangle(x, y, cardW(), CARD, Ui.alpha(Ui.ACCENT, a[0]));
            var info = Mods.ALL.get(key);
            ctx.drawItem(new ItemStack(info.icon()), x + 5, y + 6 - Math.round(Math.abs((float) Math.sin(Ui.time() * 6f)) * 3 * a[0]));
            ctx.drawText(textRenderer, info.name(), x + 25, y + 4, Ui.textColor(), Ui.dark());
            ctx.drawText(textRenderer, "Ustaw", x + 25, y + 15, Ui.softColor(), false);
            Ui.toggle(ctx, x + cardW() - 29, y + 13, a[1]);
        }
        int max = maxScroll();
        if (max > 0) {
            int h = Math.max(16, listH() * listH() / (listH() + max)), y = listY() + 2 + Math.round((listH() - 4 - h) * scroll / max);
            ctx.fill(listX() + listW() - 5 + shift, y, listX() + listW() - 2 + shift, y + h, Ui.ACCENT);
        }
    }

    private int cardX(int i) { return listX() + 3 + i % 2 * (cardW() + 3); }
    private int cardY(int i) { return listY() + 3 + i / 2 * (CARD + 3) - Math.round(scroll); }

    // Strona ustawień jednego moda. Te same współrzędne służą do rysowania i klikania.
    private int swatchX(int i) { return listX() + 10 + i * 19; }
    private int row(int i) { return listY() + 48 + i * 24; }

    private void small(DrawContext ctx, String label, int x, int y, int w, int mx, int my) {
        boolean hover = in(mx, my, x, y, w, 16);
        Ui.block(ctx, x, y, w, 16, hover ? Ui.ACCENT : Ui.buttonColor());
        ctx.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + 4, 0xFFFFFFFF);
    }

    private void details(DrawContext ctx, int mx, int my, int shift) {
        var info = Mods.ALL.get(selected);
        var m = CatClient.config.mods.get(selected);
        int x = listX() + shift, right = x + listW();
        ctx.drawItem(new ItemStack(info.icon()), x + 10, listY() + 7);
        ctx.drawText(textRenderer, info.name(), x + 32, listY() + 11, Ui.textColor(), Ui.dark());
        small(ctx, "Wróć", right - 48, listY() + 7, 40, mx, my);
        int y = listY() + 27;
        for (var line : textRenderer.wrapLines(Text.literal(info.desc()), listW() - 20)) {
            ctx.drawText(textRenderer, line, x + 10, y, Ui.softColor(), false);
            y += 9;
        }
        option(ctx, "Włączony", x, right, row(0), m.on, "d0");
        if (!info.hud()) return;
        for (int i = 0; i <= COLORS.length; i++) {
            boolean picked = i == COLORS.length ? m.rainbow : !m.rainbow && m.color == COLORS[i];
            int lift = in(mx, my, swatchX(i), row(1) - 2, 17, 17) ? 1 : 0;
            Ui.block(ctx, swatchX(i) + shift, row(1) - 2 - lift, 17, 17, i == COLORS.length ? Ui.rainbow(0f) : COLORS[i]);
            if (picked) ctx.drawStrokedRectangle(swatchX(i) + shift - 1, row(1) - 3 - lift, 19, 19, Ui.dark() ? 0xFFFFFFFF : 0xFF000000);
        }
        option(ctx, "Tło", x, right, row(2), m.background, "d2");
        option(ctx, "Cień tekstu", x, right, row(3), m.shadow, "d3");
        ctx.drawText(textRenderer, "Rozmiar: " + Math.round(m.scale * 100) + "%", x + 10, row(4) + 2, Ui.textColor(), Ui.dark());
        small(ctx, "-", right - 52, row(4) - 2, 20, mx, my);
        small(ctx, "+", right - 28, row(4) - 2, 20, mx, my);
    }

    private void option(DrawContext ctx, String label, int x, int right, int y, boolean on, String id) {
        var a = anim.computeIfAbsent(id, k -> new float[]{0f, on ? 1f : 0f});
        a[1] = Ui.approach(a[1], on ? 1f : 0f, 14f, dt);
        ctx.drawText(textRenderer, label, x + 10, y + 2, Ui.textColor(), Ui.dark());
        Ui.toggle(ctx, right - 34, y, a[1]);
    }

    private boolean clickDetails(double mx, double my) {
        var m = CatClient.config.mods.get(selected);
        int right = listX() + listW();
        if (in(mx, my, right - 48, listY() + 7, 40, 16)) { selected = null; return true; }
        if (in(mx, my, listX(), row(0) - 4, listW(), 20)) { m.on ^= true; return true; }
        if (!Mods.ALL.get(selected).hud()) return false;
        for (int i = 0; i <= COLORS.length; i++)
            if (in(mx, my, swatchX(i), row(1) - 2, 17, 17)) {
                m.rainbow = i == COLORS.length;
                if (!m.rainbow) m.color = COLORS[i];
                return true;
            }
        if (in(mx, my, listX(), row(2) - 4, listW(), 20)) { m.background ^= true; return true; }
        if (in(mx, my, listX(), row(3) - 4, listW(), 20)) { m.shadow ^= true; return true; }
        if (in(mx, my, right - 52, row(4) - 2, 20, 16)) { m.resize(-0.25f); return true; }
        if (in(mx, my, right - 28, row(4) - 2, 20, 16)) { m.resize(0.25f); return true; }
        return false;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = 0; i < TABS.length; i++)
            if (in(mx, my, px + 8, py + 32 + i * 18, 84, 16)) {
                tab = i;
                selected = null;
                scrollTo = 0;
                Ui.click();
                return true;
            }
        if (in(mx, my, listX(), listY(), listW(), listH())) {
            if (selected != null) {
                if (clickDetails(mx, my)) Ui.click();
                return true;
            }
            var keys = visible();
            for (int i = 0; i < keys.size(); i++) {
                int x = cardX(i), y = cardY(i);
                if (!in(mx, my, x, y, cardW(), CARD)) continue;
                if (mx >= x + cardW() - 32 || click.button() == 1) CatClient.config.mods.get(keys.get(i)).on ^= true;
                else {
                    selected = keys.get(i);
                    for (String id : List.of("d0", "d2", "d3")) anim.remove(id);
                }
                Ui.click();
                break;
            }
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (selected == null) scrollTo -= (float) v * 24;
        return true;
    }

    @Override
    public void close() {
        CatClient.config.save();
        client.setScreen(client.world == null ? new CatTitleScreen() : null);
    }
}

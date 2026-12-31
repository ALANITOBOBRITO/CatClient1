package cat.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import java.time.LocalTime;
import java.util.Random;

public class CatTitleScreen extends CatScreen {
    private static final String[] SPLASHES = {
        "Miau!", "100% kota w kocie!", "Mruczy szybciej!", "Creepery się boją!", "Teraz z ogonem!",
        "9 żyć w hardcore!", "Kliknij kota!", "Pixel po pixelu!"
    };
    private static boolean shown;
    private final Random random = new Random();
    private String splash = SPLASHES[random.nextInt(SPLASHES.length)];
    private final float[][] petals = new float[46][];
    private int catX, catY;
    private float jump = 9f;

    public CatTitleScreen() {
        // Pełne wejście tylko raz; przy powrocie z opcji menu jest od razu gotowe.
        if (shown) age = 3f;
        for (int i = 0; i < petals.length; i++)
            petals[i] = new float[]{random.nextFloat(), random.nextFloat(), 0.03f + random.nextFloat() * 0.06f, random.nextFloat() * 6f, 1 + random.nextInt(3)};
    }

    @Override
    protected void init() {
        buttons.clear();
        int x = width / 2 - 100, y = Math.max(92, height / 4 + 48);
        button(() -> "Tryb jednoosobowy", x, y, 200, 20, () -> client.setScreen(new SelectWorldScreen(this))).delay = 0.7f;
        button(() -> "Tryb wieloosobowy", x, y + 24, 200, 20, () -> client.setScreen(new MultiplayerScreen(this))).delay = 0.8f;
        var cat = button(() -> "Cat Client", x, y + 48, 98, 20, () -> client.setScreen(new MenuScreen()));
        cat.delay = 0.9f;
        cat.color = 0xFF6D45C9;
        button(() -> "Opcje", x + 102, y + 48, 98, 20, () -> client.setScreen(new OptionsScreen(this, client.options))).delay = 0.95f;
        button(() -> "Wyjdź z gry", x, y + 76, 200, 20, () -> client.scheduleStop()).delay = 1.05f;
        catX = x + 160;
        catY = y - Ui.CAT_H * 2;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderPanoramaBackground(ctx, delta);
        ctx.fillGradient(0, 0, width, height, 0x60180A38, 0xB0180A38);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // Animacja czeka, aż zniknie ekran ładowania.
        frame();
        if (client.getOverlay() != null) age = shown ? 3f : 0f;
        else if (age > 2f) shown = true;

        float t = Ui.time();
        for (float[] p : petals) {
            float py = (p[1] + t * p[2]) % 1f, px = (p[0] + (float) Math.sin(t * 0.6f + p[3]) * 0.03f + t * 0.01f) % 1f;
            int s = (int) p[4], sx = (int) (px * width), sy = (int) (py * (height + 10)) - 5;
            ctx.fill(sx, sy, sx + s, sy + s, s == 3 ? 0xC0F5B7D8 : 0x90D9A5F5);
        }

        int px = width >= 400 ? 5 : 4, top = Math.max(16, height / 8);
        Ui.logo(ctx, "CAT CLIENT", width / 2, top, px, age);
        if (age > 1.6f) {
            float s = (1f + 0.06f * (float) Math.sin(t * 6f)) * Ui.easeBack((age - 1.6f) / 0.4f);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(width / 2f + Ui.logoWidth("CAT CLIENT", px) / 2f - 24, top + 7 * px + 6);
            ctx.getMatrices().rotate(-0.17f);
            ctx.getMatrices().scale(s, s);
            ctx.drawCenteredTextWithShadow(textRenderer, splash, 0, 0, 0xFFFFFF00);
            ctx.getMatrices().popMatrix();
        }

        super.render(ctx, mouseX, mouseY, delta);
        drawButtons(ctx, mouseX, mouseY);

        if (age > 1.3f) {
            jump += dt;
            float drop = 1f - Ui.bounce((age - 1.3f) / 0.7f);
            float hop = jump < 0.45f ? (float) Math.sin(jump / 0.45f * Math.PI) * 14f : 0f;
            Ui.cat(ctx, catX, catY + 2 - Math.round(drop * (catY + 40) + hop), 2, t);
            if (jump < 1.2f) ctx.drawCenteredTextWithShadow(textRenderer, "Miau!", catX + 11,
                    catY - 14 - Math.round(jump * 10), Ui.alpha(0xFFFFFFFF, Math.max(0.05f, 1.2f - jump)));
        }

        ctx.drawTextWithShadow(textRenderer, "Cat Client 1.0.0 • Minecraft 1.21.11", 4, height - 11, 0xFFFFFFFF);
        int h = LocalTime.now().getHour();
        String hello = (h >= 18 || h < 5 ? "Dobry wieczór, " : "Dzień dobry, ") + client.getSession().getUsername() + "!";
        ctx.drawTextWithShadow(textRenderer, hello, width - 4 - textRenderer.getWidth(hello), height - 11, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        if (click.x() >= catX && click.x() < catX + 24 && click.y() >= catY && click.y() < catY + 28) {
            jump = 0f;
            splash = SPLASHES[random.nextInt(SPLASHES.length)];
            Ui.click();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}

package cat.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class CatTitleScreen extends CatScreen {

    @Override
    protected void init() {
        buttons.clear();
        button("Tryb jednoosobowy", 0, () -> client.setScreen(new SelectWorldScreen(this)));
        button("Tryb wieloosobowy", 1, () -> client.setScreen(new MultiplayerScreen(this)));
        button("Opcje", 2, () -> client.setScreen(new OptionsScreen(this, client.options)));
        button("Ustawienia Cat Client", 3, () -> client.setScreen(new MenuScreen()));
        button("Wyjdź z gry", 4, () -> client.scheduleStop());
    }

    private void button(String label, int row, Runnable action) {
        buttons.add(new Btn(label, width / 2 - 100, height / 4 + 40 + row * 24, 200, action));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        boolean dark = CatClient.config.dark;
        ctx.fillGradient(0, 0, width, height, dark ? 0xFF14101F : 0xFFF4F0FF, dark ? 0xFF3A2470 : 0xFFB9A6F0);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(width / 2f, height / 4f);
        ctx.getMatrices().scale(3f, 3f);
        ctx.drawCenteredTextWithShadow(textRenderer, "Cat Client", 0, 0, dark ? 0xFFFFFFFF : 0xFF3A2470);
        ctx.getMatrices().popMatrix();
        super.render(ctx, mouseX, mouseY, delta);
        drawButtons(ctx, mouseX, mouseY);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}

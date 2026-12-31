package cat.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayDeque;

public class CatClient implements ClientModInitializer {
    public static Config config;
    public static KeyBinding zoomKey, menuKey, lookKey;
    public static boolean looking;
    public static float lookYaw, lookPitch;
    private static Perspective before;
    private static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    private static boolean wasDown;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        var cat = KeyBinding.Category.create(Identifier.of("catclient", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Menu Cat Client", GLFW.GLFW_KEY_RIGHT_SHIFT, cat));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Przybliżenie", GLFW.GLFW_KEY_C, cat));
        lookKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Freelook", GLFW.GLFW_KEY_LEFT_ALT, cat));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean want = mc.player != null && lookKey.isPressed() && config.mods.get("Freelook").on;
            if (want && !looking) {
                before = mc.options.getPerspective();
                lookYaw = mc.player.getYaw();
                lookPitch = mc.player.getPitch();
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            } else if (!want && looking) mc.options.setPerspective(before);
            looking = want;
            while (menuKey.wasPressed()) mc.setScreen(new MenuScreen());
            if (mc.currentScreen instanceof TitleScreen) mc.setScreen(new CatTitleScreen());
        });
        HudElementRegistry.addLast(Identifier.of("catclient", "hud"), (ctx, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == GLFW.GLFW_PRESS;
            long now = System.currentTimeMillis();
            if (down && !wasDown && mc.currentScreen == null) clicks.add(now);
            wasDown = down;
            while (!clicks.isEmpty() && now - clicks.peek() > 1000) clicks.poll();
            if (!(mc.currentScreen instanceof MenuScreen)) drawHud(ctx);
        });
    }

    static String text(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var o = mc.options;
        return switch (name) {
            case "FPS" -> "FPS: " + mc.getCurrentFps();
            case "CPS" -> "CPS: " + clicks.size();
            case "Coordinates" -> mc.player == null ? "XYZ" : "XYZ: " + mc.player.getBlockPos().toShortString();
            case "Keystrokes" -> (o.forwardKey.isPressed() ? "[W]" : " W ") + (o.leftKey.isPressed() ? "[A]" : " A ")
                    + (o.backKey.isPressed() ? "[S]" : " S ") + (o.rightKey.isPressed() ? "[D]" : " D ");
            default -> null;
        };
    }

    static void drawHud(DrawContext ctx) {
        var font = MinecraftClient.getInstance().textRenderer;
        config.mods.forEach((name, m) -> {
            String s = text(name);
            if (!m.on || s == null) return;
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(m.x, m.y);
            ctx.getMatrices().scale(m.scale, m.scale);
            if (m.background) ctx.fill(-2, -2, font.getWidth(s) + 2, 10, 0x80000000);
            ctx.drawText(font, s, 0, 0, m.color, m.shadow);
            ctx.getMatrices().popMatrix();
        });
    }
}

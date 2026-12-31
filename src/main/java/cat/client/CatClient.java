package cat.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class CatClient implements ClientModInitializer {
    public static Config config;
    public static KeyBinding zoomKey, menuKey, lookKey;
    public static boolean looking;
    public static float lookYaw, lookPitch;
    private static Perspective before;
    private static boolean sprinting;
    private static double lastX, lastZ;
    private static float zoom;
    private static long zoomTime = System.nanoTime();

    @Override
    public void onInitializeClient() {
        config = Config.load();
        var cat = KeyBinding.Category.create(Identifier.of("catclient", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Menu Cat Client", GLFW.GLFW_KEY_RIGHT_SHIFT, cat));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Przybliżenie", GLFW.GLFW_KEY_C, cat));
        lookKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Freelook", GLFW.GLFW_KEY_LEFT_ALT, cat));
        ClientTickEvents.END_CLIENT_TICK.register(CatClient::tick);
        HudElementRegistry.addLast(Identifier.of("catclient", "hud"), (ctx, tick) -> Hud.frame(ctx));
    }

    private static void tick(MinecraftClient mc) {
        boolean want = mc.player != null && lookKey.isPressed() && config.mods.get("Freelook").on;
        if (want && !looking) {
            before = mc.options.getPerspective();
            lookYaw = mc.player.getYaw();
            lookPitch = mc.player.getPitch();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else if (!want && looking) mc.options.setPerspective(before);
        looking = want;

        boolean sprint = mc.player != null && config.mods.get("Sprint").on;
        if (sprint) mc.options.sprintKey.setPressed(true);
        else if (sprinting) mc.options.sprintKey.setPressed(false);
        sprinting = sprint;

        if (mc.player != null) {
            double dx = mc.player.getX() - lastX, dz = mc.player.getZ() - lastZ;
            Hud.speed = Math.sqrt(dx * dx + dz * dz) * 20;
            lastX = mc.player.getX();
            lastZ = mc.player.getZ();
        }
        while (menuKey.wasPressed()) mc.setScreen(new MenuScreen());
        if (mc.currentScreen instanceof TitleScreen) mc.setScreen(new CatTitleScreen());
    }

    /** Dzielnik pola widzenia: płynnie od 1 (normalnie) do 4 (przybliżenie). */
    public static float zoomFactor() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - zoomTime) / 1e9f);
        zoomTime = now;
        zoom = Ui.approach(zoom, zoomKey.isPressed() && config.mods.get("Zoom").on ? 1f : 0f, 14f, dt);
        return zoom < 0.002f ? 1f : 1f + 3f * zoom;
    }
}

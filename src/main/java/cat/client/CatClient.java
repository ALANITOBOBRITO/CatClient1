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
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.entity.EquipmentSlot;

public class CatClient implements ClientModInitializer {
    public static Config config;
    public static KeyBinding zoomKey, menuKey, lookKey;
    public static boolean looking;
    public static float lookYaw, lookPitch;
    private static Perspective before;
    private static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    private static boolean wasDown, sprinting;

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
            boolean sprint = mc.player != null && config.mods.get("Sprint").on;
            if (sprint) mc.options.sprintKey.setPressed(true);
            else if (sprinting) mc.options.sprintKey.setPressed(false);
            sprinting = sprint;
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
            case "Ping" -> {
                var net = mc.getNetworkHandler();
                var me = net == null || mc.player == null ? null : net.getPlayerListEntry(mc.player.getUuid());
                yield "Ping: " + (me == null ? "-" : me.getLatency() + " ms");
            }
            case "Direction" -> "Kierunek: " + (mc.player == null ? "-" : mc.player.getHorizontalFacing().asString());
            case "Clock" -> "Godzina: " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            case "Memory" -> "RAM: " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576 + " MB";
            case "Armor" -> {
                var sb = new StringBuilder("Zbroja:");
                if (mc.player != null) for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    var item = mc.player.getEquippedStack(slot);
                    sb.append(' ').append(item.isDamageable() ? String.valueOf(item.getMaxDamage() - item.getDamage()) : "-");
                }
                yield sb.toString();
            }
            case "Effects" -> {
                var sb = new StringBuilder("Efekty:");
                if (mc.player != null) for (var e : mc.player.getStatusEffects())
                    sb.append(' ').append(e.getEffectType().value().getName().getString()).append(' ').append(e.getDuration() / 20).append('s');
                yield sb.toString();
            }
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

package cat.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.lwjgl.glfw.GLFW;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

final class Hud {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private static boolean leftDown, rightDown;
    private static final float[] press = new float[7];
    private static long last = System.nanoTime();
    private static float dt, danger;
    static double speed;

    private Hud() {}

    /** Wywoływane raz na klatkę przez grę. */
    static void frame(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long nano = System.nanoTime();
        dt = Math.min(0.1f, (nano - last) / 1e9f);
        last = nano;

        long window = mc.getWindow().getHandle(), now = System.currentTimeMillis();
        boolean l = GLFW.glfwGetMouseButton(window, 0) == GLFW.GLFW_PRESS, r = GLFW.glfwGetMouseButton(window, 1) == GLFW.GLFW_PRESS;
        boolean playing = mc.currentScreen == null;
        if (l && !leftDown && playing) left.add(now);
        if (r && !rightDown && playing) right.add(now);
        leftDown = l;
        rightDown = r;
        for (var q : List.of(left, right)) while (!q.isEmpty() && now - q.peek() > 1000) q.poll();

        var o = mc.options;
        boolean[] keys = {o.forwardKey.isPressed(), o.leftKey.isPressed(), o.backKey.isPressed(), o.rightKey.isPressed(),
                l && playing, r && playing, o.jumpKey.isPressed()};
        for (int i = 0; i < 7; i++) press[i] = Ui.approach(press[i], keys[i] ? 1f : 0f, keys[i] ? 40f : 12f, dt);

        boolean low = CatClient.config.mods.get("LowHealth").on && mc.player != null && mc.player.getHealth() > 0 && mc.player.getHealth() <= 6f;
        danger = Ui.approach(danger, low ? 1f : 0f, 5f, dt);
        if (danger > 0.02f) {
            int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
            float pulse = danger * (0.6f + 0.4f * (float) Math.sin(Ui.time() * 6f));
            for (int i = 0; i < 12; i++)
                ctx.drawStrokedRectangle(i * 2, i * 2, w - i * 4, h - i * 4, Ui.alpha(0xA0FF2020, pulse * (1f - i / 12f)));
        }
        if (!(mc.currentScreen instanceof HudEditScreen)) draw(ctx, false);
    }

    static void draw(DrawContext ctx, boolean editing) {
        for (String key : Mods.ALL.keySet()) {
            var m = CatClient.config.mods.get(key);
            if (Mods.ALL.get(key).hud() && m.on) drawOne(ctx, key, m, editing);
        }
    }

    /** Prostokąt elementu na ekranie: x, y, szerokość, wysokość. */
    static int[] bounds(String key, Config.Mod m, int screenW, int screenH, boolean editing) {
        int[] s = size(key, editing);
        int w = Math.round((s[0] + 6) * m.scale), h = Math.round((s[1] + 6) * m.scale);
        return new int[]{Math.max(0, Math.min(m.x, screenW - w)), Math.max(0, Math.min(m.y, screenH - h)), w, h};
    }

    private static void drawOne(DrawContext ctx, String key, Config.Mod m, boolean editing) {
        int[] s = size(key, editing);
        if (s[0] == 0) return;
        int[] b = bounds(key, m, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), editing);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(b[0], b[1]);
        ctx.getMatrices().scale(m.scale, m.scale);
        if (m.background && !key.equals("Keystrokes") && !key.equals("Cat")) {
            ctx.fill(0, 0, s[0] + 6, s[1] + 6, 0x70000000);
            ctx.fill(0, s[1] + 5, s[0] + 6, s[1] + 6, Ui.alpha(color(m), 0.7f));
        }
        ctx.getMatrices().translate(3f, 3f);
        paint(ctx, key, m, editing);
        ctx.getMatrices().popMatrix();
    }

    static int color(Config.Mod m) { return m.rainbow ? Ui.rainbow(0f) : m.color; }

    private static int[] size(String key, boolean editing) {
        var font = MinecraftClient.getInstance().textRenderer;
        switch (key) {
            case "Keystrokes": return new int[]{62, 78};
            case "Cat": return new int[]{Ui.CAT_W * 2, Ui.CAT_H * 2};
            case "Armor": {
                int n = armor(editing).size();
                return n == 0 ? new int[]{0, 0} : new int[]{44, n * 17 - 1};
            }
            default: {
                int w = 0;
                var lines = lines(key, editing);
                for (String l : lines) w = Math.max(w, font.getWidth(l));
                return new int[]{w, lines.size() * 10 - 2};
            }
        }
    }

    private static void paint(DrawContext ctx, String key, Config.Mod m, boolean editing) {
        var font = MinecraftClient.getInstance().textRenderer;
        int color = color(m);
        switch (key) {
            case "Keystrokes" -> {
                key(ctx, m, 0, "W", 21, 0, 20, 20);
                key(ctx, m, 1, "A", 0, 21, 20, 20);
                key(ctx, m, 2, "S", 21, 21, 20, 20);
                key(ctx, m, 3, "D", 42, 21, 20, 20);
                key(ctx, m, 4, "LPM", 0, 42, 30, 20);
                key(ctx, m, 5, "PPM", 32, 42, 30, 20);
                key(ctx, m, 6, "", 0, 63, 62, 14);
            }
            case "Cat" -> Ui.cat(ctx, 0, 0, 2, Ui.time());
            case "Armor" -> {
                int y = 0;
                for (ItemStack item : armor(editing)) {
                    ctx.drawItem(item, 0, y);
                    if (item.isDamageable()) {
                        float left = 1f - (float) item.getDamage() / item.getMaxDamage();
                        int c = left > 0.5f ? Ui.mix(0xFFFFFF55, 0xFF55FF55, left * 2 - 1) : Ui.mix(0xFFFF5555, 0xFFFFFF55, left * 2);
                        ctx.drawText(font, Math.round(left * 100) + "%", 19, y + 4, c, m.shadow);
                    } else ctx.drawText(font, "x" + item.getCount(), 19, y + 4, color, m.shadow);
                    y += 17;
                }
            }
            default -> {
                int y = 0;
                for (String l : lines(key, editing)) {
                    ctx.drawText(font, l, 0, y, color, m.shadow);
                    y += 10;
                }
            }
        }
    }

    private static void key(DrawContext ctx, Config.Mod m, int i, String label, int x, int y, int w, int h) {
        float p = press[i];
        int c = color(m), d = Math.round(p);
        if (m.background) ctx.fill(x, y + d, x + w, y + h + d, Ui.mix(0x80000000, Ui.alpha(c, 0.85f), p));
        ctx.drawStrokedRectangle(x, y + d, w, h, Ui.alpha(c, 0.35f + 0.65f * p));
        var font = MinecraftClient.getInstance().textRenderer;
        int text = Ui.mix(c, m.background ? 0xFF101010 : 0xFFFFFFFF, p);
        if (label.isEmpty()) ctx.fill(x + w / 2 - 12, y + h / 2 - 1 + d, x + w / 2 + 12, y + h / 2 + 1 + d, text);
        else ctx.drawText(font, label, x + (w - font.getWidth(label)) / 2 + 1, y + (h - 8) / 2 + d, text, m.shadow && p < 0.5f);
    }

    private static List<ItemStack> armor(boolean editing) {
        var out = new ArrayList<ItemStack>();
        var player = MinecraftClient.getInstance().player;
        if (player != null) for (var slot : SLOTS) {
            ItemStack item = player.getEquippedStack(slot);
            if (!item.isEmpty()) out.add(item);
        }
        if (out.isEmpty() && editing) for (var i : List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS))
            out.add(new ItemStack(i));
        return out;
    }

    private static List<String> lines(String key, boolean editing) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var p = mc.player;
        if (key.equals("Effects")) {
            var out = new ArrayList<String>();
            if (p != null) for (var e : p.getStatusEffects()) {
                int s = e.getDuration() / 20;
                out.add(e.getEffectType().value().getName().getString() + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "")
                        + (e.getDuration() < 0 ? "" : " " + s / 60 + ":" + String.format("%02d", s % 60)));
            }
            if (out.isEmpty() && editing) out.add("Szybkość 2 1:30");
            return out;
        }
        return List.of(switch (key) {
            case "FPS" -> mc.getCurrentFps() + " FPS";
            case "CPS" -> left.size() + " | " + right.size() + " CPS";
            case "Ping" -> {
                var net = mc.getNetworkHandler();
                var me = net == null || p == null ? null : net.getPlayerListEntry(p.getUuid());
                yield "Ping: " + (me == null ? "-" : me.getLatency() + " ms");
            }
            case "Coordinates" -> p == null ? "XYZ: 0, 64, 0" : "XYZ: " + p.getBlockPos().toShortString();
            case "Direction" -> "Kierunek: " + (p == null ? "północ" : switch (p.getHorizontalFacing()) {
                case NORTH -> "północ";
                case SOUTH -> "południe";
                case EAST -> "wschód";
                default -> "zachód";
            });
            case "Speed" -> String.format("%.1f bl./s", speed);
            case "Clock" -> LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            case "Session" -> {
                int s = (int) Ui.time();
                yield String.format("Grasz: %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
            }
            case "Day" -> "Dzień: " + (mc.world == null ? 1 : mc.world.getTimeOfDay() / 24000 + 1);
            case "Server" -> {
                var server = mc.getCurrentServerEntry();
                yield server == null ? "Świat lokalny" : server.address;
            }
            case "Memory" -> {
                var r = Runtime.getRuntime();
                yield "RAM: " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB";
            }
            default -> key;
        });
    }
}

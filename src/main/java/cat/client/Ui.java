package cat.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

/** Rysowanie w stylu Minecrafta i proste animacje. */
final class Ui {
    static final int ACCENT = 0xFF8B5CF6, GREEN = 0xFF5FAE3A;
    private static final long START = System.nanoTime();

    private Ui() {}

    /** Czas w sekundach od startu gry. */
    static float time() { return (System.nanoTime() - START) / 1e9f; }

    static boolean dark() { return CatClient.config.dark; }
    static int panelColor() { return dark() ? 0xFF2C2A36 : 0xFFC6C6C6; }
    static int slotColor() { return dark() ? 0xFF1D1B25 : 0xFF9A9A9A; }
    static int buttonColor() { return dark() ? 0xFF4A4658 : 0xFF8A8A8A; }
    static int textColor() { return dark() ? 0xFFFFFFFF : 0xFF303030; }
    static int softColor() { return dark() ? 0xFFA9A4BC : 0xFF555555; }

    static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
    static float approach(float v, float target, float speed, float dt) {
        return v + (target - v) * (1f - (float) Math.exp(-speed * dt));
    }
    static float easeOut(float t) { t = 1f - clamp(t); return 1f - t * t * t; }
    static float easeBack(float t) {
        t = clamp(t) - 1f;
        return 1f + 2.4f * t * t * t + 1.4f * t * t;
    }
    static float bounce(float t) {
        t = clamp(t);
        if (t < 0.3636f) return 7.5625f * t * t;
        if (t < 0.7272f) { t -= 0.5454f; return 7.5625f * t * t + 0.75f; }
        if (t < 0.9090f) { t -= 0.8181f; return 7.5625f * t * t + 0.9375f; }
        t -= 0.9545f;
        return 7.5625f * t * t + 0.984375f;
    }

    static int mix(int a, int b, float t) {
        t = clamp(t);
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            out |= Math.round(x + (y - x) * t) << s;
        }
        return out;
    }
    static int light(int c, float t) { return mix(c, c & 0xFF000000 | 0xFFFFFF, t); }
    static int shade(int c, float t) { return mix(c, c & 0xFF000000, t); }
    static int alpha(int c, float a) { return c & 0xFFFFFF | Math.round((c >>> 24) * clamp(a)) << 24; }
    static int rainbow(float offset) {
        return java.awt.Color.HSBtoRGB((time() * 0.15f + offset) % 1f, 0.6f, 1f) | 0xFF000000;
    }

    /** Wypukła płytka: czarna ramka, jasna krawędź u góry, ciemna na dole. */
    static void block(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + h, 0xFF000000);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, light(color, 0.3f));
        ctx.fill(x + 2, y + 2, x + w - 1, y + h - 1, shade(color, 0.4f));
        ctx.fill(x + 2, y + 2, x + w - 2, y + h - 3, color);
    }

    /** Wklęsłe pole, jak miejsce na przedmiot w ekwipunku. */
    static void slot(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + h, shade(color, 0.5f));
        ctx.fill(x + 1, y + 1, x + w, y + h, light(color, 0.18f));
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
    }

    /** Duży panel z grubszą krawędzią. */
    static void panel(DrawContext ctx, int x, int y, int w, int h) {
        int c = panelColor();
        ctx.fill(x + 2, y, x + w - 2, y + h, 0xFF000000);
        ctx.fill(x, y + 2, x + w, y + h - 2, 0xFF000000);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000);
        ctx.fill(x + 2, y + 2, x + w - 2, y + h - 2, light(c, 0.35f));
        ctx.fill(x + 4, y + 4, x + w - 2, y + h - 2, shade(c, 0.45f));
        ctx.fill(x + 4, y + 4, x + w - 4, y + h - 4, c);
    }

    /** Przełącznik; t od 0 (wyłączony) do 1 (włączony). */
    static void toggle(DrawContext ctx, int x, int y, float t) {
        slot(ctx, x, y, 24, 12, mix(0xFF6B3434, GREEN, t));
        block(ctx, x + Math.round(12 * t), y - 1, 12, 14, 0xFFB8B8B8);
    }

    static void click() {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master((SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private static String[] glyph(char c) {
        return switch (c) {
            case 'C' -> new String[]{"#####", "##...", "##...", "##...", "#####"};
            case 'A' -> new String[]{"#####", "##.##", "#####", "##.##", "##.##"};
            case 'T' -> new String[]{"######", "..##..", "..##..", "..##..", "..##.."};
            case 'L' -> new String[]{"##...", "##...", "##...", "##...", "#####"};
            case 'I' -> new String[]{"##", "##", "##", "##", "##"};
            case 'E' -> new String[]{"#####", "##...", "####.", "##...", "#####"};
            case 'N' -> new String[]{"##..##", "###.##", "######", "##.###", "##..##"};
            default -> new String[]{"...", "...", "...", "...", "..."};
        };
    }

    static int logoWidth(String text, int px) {
        int w = -px;
        for (char c : text.toCharArray()) w += (glyph(c)[0].length() + 1) * px;
        return w;
    }

    /** Napis z bloków: litery spadają po kolei, a potem lekko falują. */
    static void logo(DrawContext ctx, String text, int cx, int y, int px, float t) {
        int x = cx - logoWidth(text, px) / 2, i = 0;
        for (char c : text.toCharArray()) {
            String[] g = glyph(c);
            float in = (t - i * 0.07f) / 0.8f;
            if (in > 0) {
                int gy = y - Math.round((1f - bounce(in)) * (y + 7 * px))
                        + Math.round((float) Math.sin(t * 2f - i * 0.6f) * 1.5f * clamp(t - 1.6f));
                for (int layer = 0; layer < 2; layer++)
                    for (int r = 0; r < g.length; r++)
                        for (int q = 0; q < g[r].length(); q++) {
                            if (g[r].charAt(q) != '#') continue;
                            int bx = x + q * px, by = gy + r * px;
                            if (layer == 0) {
                                ctx.fill(bx - 1, by - 1, bx + px + 1, by + px + px / 2 + 2, 0xFF120A24);
                                continue;
                            }
                            int seed = (q * 31 + r * 17 + i * 13) * 7919 >> 3 & 3;
                            int col = shade(mix(0xFFE9DDFF, 0xFF8B5CF6, r / 4f), seed * 0.045f);
                            boolean below = r + 1 < g.length && g[r + 1].charAt(q) == '#';
                            ctx.fill(bx, by, bx + px, by + px, col);
                            if (!below) ctx.fill(bx, by + px, bx + px, by + px + px / 2 + 1, 0xFF4A2A93);
                            boolean above = r > 0 && g[r - 1].charAt(q) == '#';
                            if (!above) ctx.fill(bx, by, bx + px, by + 1, 0xFFFFFFFF);
                        }
            }
            x += (g[0].length() + 1) * px;
            i++;
        }
    }

    private static final String[] CAT = {
        ".K.......K.",
        "KPK.....KPK",
        "KOOKKKKKOOK",
        "KODOODOODOK",
        "KOEOOOOOEOK",
        "KOEOONOOEOK",
        "KOWWWNWWWOK",
        ".KOOWWWOOK.",
        ".KOOOOOOOK.",
        "KOODWWWDOOK",
        "KOOOWWWOOOK",
        "KODOWWWODOK",
        "KOWKOOOKWOK",
        ".KKKKKKKKK."
    };
    static final int CAT_W = 15, CAT_H = 14;

    /** Siedzący kot (15 x 14 pikseli): mruga, oddycha i macha ogonem. */
    static void cat(DrawContext ctx, int x, int y, int px, float t) {
        boolean blink = t % 3.7f < 0.14f || t % 7.4f > 7.1f;
        int breath = Math.sin(t * 2.2f) > 0 ? 0 : 1;
        float swing = (float) Math.sin(t * 2.6f);
        for (int i = 0; i < 7; i++) {
            int tx = x + (10 + Math.min(i, 3) + Math.round(swing * Math.max(0, i - 2) * 0.4f)) * px, ty = y + (12 - i) * px;
            ctx.fill(tx - px / 2, ty - px / 2, tx + px * 3 / 2, ty + px, 0xFF2A160C);
            ctx.fill(tx, ty, tx + px, ty + px, i == 6 ? 0xFFFFF3E0 : 0xFFE8923A);
        }
        for (int r = 0; r < CAT.length; r++)
            for (int q = 0; q < CAT[r].length(); q++) {
                int c = switch (CAT[r].charAt(q)) {
                    case 'K' -> 0xFF2A160C;
                    case 'O' -> 0xFFE8923A;
                    case 'D' -> 0xFFC06A20;
                    case 'W' -> 0xFFFFF3E0;
                    case 'P', 'N' -> 0xFFF59AA8;
                    case 'E' -> blink ? (r == 5 ? 0xFF2A160C : 0xFFE8923A) : (r == 4 ? 0xFF6FE07A : 0xFF123A18);
                    default -> 0;
                };
                int yy = y + r * px + (r < 8 ? breath * px / 2 : 0);
                if (c != 0) ctx.fill(x + q * px, yy, x + (q + 1) * px, yy + px, c);
            }
    }
}

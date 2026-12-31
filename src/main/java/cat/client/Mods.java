package cat.client;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import java.util.LinkedHashMap;
import java.util.Map;

/** Lista wszystkich modów klienta: nazwa, opis, kategoria, ikona i miejsce startowe. */
final class Mods {
    static final int RIGHT = 100000;
    record Info(String name, String desc, boolean hud, Item icon, boolean on, int x, int y) {}
    static final Map<String, Info> ALL = new LinkedHashMap<>();

    private static void hud(String key, String name, String desc, Item icon, boolean on, int x, int y) {
        ALL.put(key, new Info(name, desc, true, icon, on, x, y));
    }
    private static void game(String key, String name, String desc, Item icon, boolean on) {
        ALL.put(key, new Info(name, desc, false, icon, on, 5, 5));
    }

    static {
        hud("FPS", "FPS", "Liczba klatek na sekundę.", Items.REDSTONE, true, 5, 5);
        hud("CPS", "CPS", "Kliknięcia na sekundę: lewy i prawy przycisk.", Items.DIAMOND_SWORD, true, 5, 21);
        hud("Ping", "Ping", "Opóźnienie połączenia z serwerem.", Items.ENDER_PEARL, true, 5, 37);
        hud("Coordinates", "Współrzędne", "Twoja pozycja w świecie.", Items.MAP, true, 5, 53);
        hud("Keystrokes", "Klawisze", "Animowane WASD, spacja i przyciski myszy.", Items.LEVER, true, 5, 71);
        hud("Armor", "Zbroja", "Ikony i wytrzymałość zbroi oraz przedmiotu.", Items.DIAMOND_CHESTPLATE, true, RIGHT, 90);
        hud("Effects", "Efekty", "Aktywne efekty mikstur i ich czas.", Items.POTION, true, 5, 170);
        hud("Cat", "Kotek", "Mały kot, który siedzi na Twoim ekranie.", Items.COD, true, RIGHT, 5);
        hud("Direction", "Kierunek", "Strona świata, w którą patrzysz.", Items.COMPASS, false, 5, 186);
        hud("Speed", "Prędkość", "Prędkość ruchu w blokach na sekundę.", Items.SUGAR, false, 5, 202);
        hud("Clock", "Zegar", "Prawdziwa godzina.", Items.CLOCK, false, 110, 5);
        hud("Session", "Czas gry", "Jak długo grasz od włączenia Minecrafta.", Items.BREAD, false, 110, 21);
        hud("Day", "Dzień", "Numer dnia w świecie.", Items.SUNFLOWER, false, 110, 37);
        hud("Server", "Serwer", "Adres serwera, na którym jesteś.", Items.NAME_TAG, false, 110, 53);
        hud("Memory", "Pamięć", "Zużycie pamięci RAM przez grę.", Items.CHEST, false, 110, 71);
        game("Zoom", "Przybliżenie", "Płynne przybliżenie. Klawisz: C.", Items.SPYGLASS, true);
        game("LowHealth", "Alarm zdrowia", "Czerwone krawędzie, gdy masz 3 serca lub mniej.", Items.GOLDEN_APPLE, true);
        game("Sprint", "Auto sprint", "Biegasz bez trzymania Ctrl.", Items.FEATHER, false);
        game("Freelook", "Freelook", "Rozglądanie się: lewy Alt. Zakazane na części serwerów!", Items.ENDER_EYE, false);
    }

    private Mods() {}
}

package cat.client;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public static class Mod {
        public boolean on = true, shadow = true, background = true;
        public int x, y, color = 0xFFFFFFFF;
        public float scale = 1f;
        Mod() {}
        Mod(int y) { x = 5; this.y = y; }
    }
    public boolean dark = true;
    public Map<String, Mod> mods = new LinkedHashMap<>();

    static Path dir() { return FabricLoader.getInstance().getConfigDir(); }
    static int profile() {
        try { return Integer.parseInt(Files.readString(dir().resolve("catclient-profile.txt")).trim()); }
        catch (Exception e) { return 1; }
    }
    static Path path() { return dir().resolve("catclient" + profile() + ".json"); }
    static void nextProfile() {
        CatClient.config.save();
        try { Files.writeString(dir().resolve("catclient-profile.txt"), String.valueOf(profile() % 3 + 1)); }
        catch (Exception e) { e.printStackTrace(); }
        CatClient.config = load();
    }

    static Config load() {
        Config c = null;
        try { c = new Gson().fromJson(Files.readString(path()), Config.class); } catch (Exception ignored) {}
        if (c == null) c = new Config();
        int y = 5;
        for (String n : new String[]{"FPS", "CPS", "Coordinates", "Keystrokes", "Ping", "Direction", "Clock", "Memory", "Armor", "Effects", "Sprint", "Zoom", "Freelook"}) {
            Mod m = new Mod(y);
            if (n.equals("Freelook") || n.equals("Sprint")) m.on = false;
            c.mods.putIfAbsent(n, m);
            y += 16;
        }
        return c;
    }

    public void save() {
        try { Files.writeString(path(), new Gson().toJson(this)); }
        catch (Exception e) { e.printStackTrace(); }
    }
}

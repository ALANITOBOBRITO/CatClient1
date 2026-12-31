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

    static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("catclient.json"); }

    static Config load() {
        Config c = null;
        try { c = new Gson().fromJson(Files.readString(path()), Config.class); } catch (Exception ignored) {}
        if (c == null) c = new Config();
        int y = 5;
        for (String n : new String[]{"FPS", "CPS", "Coordinates", "Keystrokes", "Zoom"}) {
            c.mods.putIfAbsent(n, new Mod(y));
            y += 16;
        }
        return c;
    }

    public void save() {
        try { Files.writeString(path(), new Gson().toJson(this)); }
        catch (Exception e) { e.printStackTrace(); }
    }
}

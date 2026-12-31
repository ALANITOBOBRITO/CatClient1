package cat.client;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public static class Mod {
        public boolean on = true, shadow = true, background = true, rainbow;
        public int x, y, color = 0xFFFFFFFF;
        public float scale = 1f;
        void resize(float by) { scale = Math.max(0.5f, Math.min(3f, scale + by)); }
    }
    public boolean dark = true;
    public Map<String, Mod> mods = new LinkedHashMap<>();

    static Path dir() { return FabricLoader.getInstance().getConfigDir(); }
    static int profile() {
        try { return Integer.parseInt(Files.readString(dir().resolve("catclient-profile.txt")).trim()); }
        catch (Exception e) { return 1; }
    }
    static Path path() { return dir().resolve("catclient-v2-" + profile() + ".json"); }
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
        if (c.mods == null) c.mods = new LinkedHashMap<>();
        for (var e : Mods.ALL.entrySet()) {
            if (c.mods.get(e.getKey()) != null) continue;
            Mod m = new Mod();
            m.on = e.getValue().on();
            m.x = e.getValue().x();
            m.y = e.getValue().y();
            c.mods.put(e.getKey(), m);
        }
        return c;
    }

    void resetPositions() {
        Mods.ALL.forEach((k, i) -> {
            Mod m = mods.get(k);
            m.x = i.x();
            m.y = i.y();
            m.scale = 1f;
        });
    }

    public void save() {
        try { Files.writeString(path(), new Gson().toJson(this)); }
        catch (Exception e) { e.printStackTrace(); }
    }
}

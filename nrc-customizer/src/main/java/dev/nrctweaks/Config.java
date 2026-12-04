package dev.nrctweaks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Persistent settings, stored globally in .minecraft/config/nrctweaks.json (independent of world/server). */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nrctweaks.json");
    private static Config instance;

    /** item id -> resource pack file name. Missing = vanilla / whatever the player's own packs provide. */
    public Map<String, String> itemPacks = new LinkedHashMap<>();
    public boolean skyEnabled = false;
    public String sky = "vanilla";

    public static Config get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) {
                    if (c.itemPacks == null) c.itemPacks = new LinkedHashMap<>();
                    if (c.sky == null) c.sky = "vanilla";
                    return c;
                }
            }
        } catch (Exception e) {
            NrcTweaks.LOGGER.error("Could not read config, using defaults", e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            NrcTweaks.LOGGER.error("Could not save config", e);
        }
    }
}

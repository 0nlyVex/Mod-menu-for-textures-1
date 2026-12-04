package dev.nrctweaks;

import net.minecraft.resources.Identifier;

import java.util.List;

/** The built-in anime skies. Each has 6 cube faces (1024x1024) and a 640x360 preview in assets/nrctweaks/textures/sky/. */
public record Skybox(String id, String name) {
    public static final String VANILLA = "vanilla";
    public static final String[] FACES = {"north", "south", "east", "west", "up", "down"};

    public static final List<Skybox> ALL = List.of(
            new Skybox("anime_sunset", "Anime Sunset"),
            new Skybox("sakura", "Sakura Sky"),
            new Skybox("anime_night", "Anime Night"),
            new Skybox("galaxy", "Galaxy Sky"),
            new Skybox("purple_dream", "Purple Dream"),
            new Skybox("blue_anime", "Blue Anime Sky"),
            new Skybox("demon", "Demon Sky"),
            new Skybox("japanese", "Japanese Sky"));

    public Identifier face(String face) {
        return Identifier.fromNamespaceAndPath(NrcTweaks.MOD_ID, "textures/sky/" + id + "/" + face + ".png");
    }

    public Identifier preview() {
        return Identifier.fromNamespaceAndPath(NrcTweaks.MOD_ID, "textures/sky/preview/" + id + ".png");
    }

    public static Skybox byId(String id) {
        for (Skybox s : ALL) if (s.id.equals(id)) return s;
        return null;
    }

    public static Skybox active() {
        Config c = Config.get();
        return c.skyEnabled ? byId(c.sky) : null;
    }
}

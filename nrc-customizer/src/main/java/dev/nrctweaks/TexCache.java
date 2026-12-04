package dev.nrctweaks;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;

/** Loads PNGs from resource packs as GUI textures (used for the live previews). */
public final class TexCache {
    public record Tex(Identifier id, int w, int h) {}

    private static final Map<String, Tex> CACHE = new HashMap<>();
    private static final Tex MISSING = new Tex(null, 0, 0);

    public static Tex get(PackScanner.PackInfo pack, String rel) {
        String key = pack.name() + "|" + rel + "|" + pack.path().toFile().lastModified();
        Tex t = CACHE.get(key);
        if (t != null) return t == MISSING ? null : t;
        try {
            byte[] data = PackScanner.read(pack, rel);
            if (data == null) { CACHE.put(key, MISSING); return null; }
            NativeImage img = NativeImage.read(new ByteArrayInputStream(data));
            Identifier id = Identifier.fromNamespaceAndPath(NrcTweaks.MOD_ID, "preview/" + Integer.toHexString(key.hashCode()));
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "nrctweaks preview", img));
            t = new Tex(id, img.getWidth(), img.getHeight());
            CACHE.put(key, t);
            return t;
        } catch (Exception e) {
            NrcTweaks.LOGGER.warn("Preview failed for {} / {}", pack.name(), rel);
            CACHE.put(key, MISSING);
            return null;
        }
    }

    public static void clear() { CACHE.clear(); }
}

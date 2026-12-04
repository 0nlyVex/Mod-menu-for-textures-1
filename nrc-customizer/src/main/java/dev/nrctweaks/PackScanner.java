package dev.nrctweaks;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Finds installed resource packs (folder .minecraft/resourcepacks) and which item textures each one contains. */
public final class PackScanner {
    public record PackInfo(String name, Path path, boolean zip) {}

    public static final String GENERATED_DIR = "nrc_customizer_auto";
    private static final String PREFIX = "assets/minecraft/textures/";

    public static Path packFolder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("resourcepacks");
    }

    public static List<PackInfo> listPacks() {
        List<PackInfo> out = new ArrayList<>();
        Path dir = packFolder();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> s = Files.list(dir)) {
            s.sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).forEach(p -> {
                String n = p.getFileName().toString();
                if (n.equals(GENERATED_DIR)) return;
                if (Files.isDirectory(p)) out.add(new PackInfo(n, p, false));
                else if (n.toLowerCase(Locale.ROOT).endsWith(".zip")) out.add(new PackInfo(n, p, true));
            });
        } catch (IOException e) {
            NrcTweaks.LOGGER.error("Could not list resource packs", e);
        }
        return out;
    }

    /** Only packs that really contain at least one matching texture are listed for an item. */
    public static Map<CustomItem, List<PackInfo>> scan() {
        Map<CustomItem, List<PackInfo>> result = new EnumMap<>(CustomItem.class);
        for (CustomItem i : CustomItem.values()) result.put(i, new ArrayList<>());
        for (PackInfo p : listPacks()) {
            Set<String> have = p.zip() ? zipEntries(p.path()) : null;
            for (CustomItem i : CustomItem.values()) {
                for (String f : i.files) {
                    boolean ok = p.zip() ? have.contains(PREFIX + f) : Files.isRegularFile(p.path().resolve(PREFIX + f));
                    if (ok) { result.get(i).add(p); break; }
                }
            }
        }
        return result;
    }

    private static Set<String> zipEntries(Path zip) {
        Set<String> names = new HashSet<>();
        try (ZipFile z = new ZipFile(zip.toFile())) {
            Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) names.add(en.nextElement().getName());
        } catch (IOException e) {
            NrcTweaks.LOGGER.warn("Could not read pack {}", zip.getFileName());
        }
        return names;
    }

    /** @return PNG bytes of assets/minecraft/textures/<rel> inside the pack, or null. */
    public static byte[] read(PackInfo p, String rel) {
        try {
            if (p.zip()) {
                try (ZipFile z = new ZipFile(p.path().toFile())) {
                    ZipEntry e = z.getEntry(PREFIX + rel);
                    if (e == null) return null;
                    try (InputStream in = z.getInputStream(e)) { return in.readAllBytes(); }
                }
            }
            Path f = p.path().resolve(PREFIX + rel);
            return Files.isRegularFile(f) ? Files.readAllBytes(f) : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static PackInfo find(String name) {
        for (PackInfo p : listPacks()) if (p.name().equals(name)) return p;
        return null;
    }
}

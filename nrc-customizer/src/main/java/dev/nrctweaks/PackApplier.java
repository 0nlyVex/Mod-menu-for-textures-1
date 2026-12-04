package dev.nrctweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Applies the per-item choices: builds a small generated resource pack (resourcepacks/nrc_customizer_auto)
 * from the selected textures, puts it on top of the pack list and reloads resources.
 */
public final class PackApplier {
    private static final String PACK_ID = "file/" + PackScanner.GENERATED_DIR;

    public static void apply() {
        Config cfg = Config.get();
        Path dir = PackScanner.packFolder().resolve(PackScanner.GENERATED_DIR);
        try {
            if (Files.exists(dir)) deleteRecursive(dir);
            boolean any = false;
            for (CustomItem item : CustomItem.values()) {
                String packName = cfg.itemPacks.get(item.id);
                if (packName == null) continue;
                PackScanner.PackInfo pack = PackScanner.find(packName);
                if (pack == null) continue;
                for (String rel : item.files) {
                    byte[] data = PackScanner.read(pack, rel);
                    if (data == null) continue;
                    Path target = dir.resolve("assets/minecraft/textures/" + rel);
                    Files.createDirectories(target.getParent());
                    Files.write(target, data);
                    any = true;
                }
            }
            if (any) {
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("pack.mcmeta"),
                        "{\"pack\":{\"description\":\"NRC Customizer (automatisch erzeugt)\",\"min_format\":65,\"max_format\":99}}");
            }
            reload(any);
        } catch (IOException e) {
            NrcTweaks.LOGGER.error("Could not build generated resource pack", e);
        }
    }

    private static void reload(boolean enabled) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            PackRepository repo = mc.getResourcePackRepository();
            repo.reload();
            List<String> selected = new ArrayList<>(repo.getSelectedIds());
            selected.remove(PACK_ID);
            if (enabled) selected.add(PACK_ID); // last = highest priority
            repo.setSelected(selected);
            mc.options.updateResourcePacks(repo);
            mc.reloadResourcePacks();
        });
    }

    private static void deleteRecursive(Path p) throws IOException {
        try (Stream<Path> s = Files.walk(p)) {
            s.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
        }
    }
}

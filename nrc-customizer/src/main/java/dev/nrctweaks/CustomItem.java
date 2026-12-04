package dev.nrctweaks;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The seven customizable items and the texture files (relative to assets/minecraft/textures/) that belong to each. */
public enum CustomItem {
    TOTEM("totem", "Totem of Undying", Items.TOTEM_OF_UNDYING, "item/totem_of_undying.png"),
    OBSIDIAN("obsidian", "Obsidian", Items.OBSIDIAN, "block/obsidian.png"),
    END_CRYSTAL("end_crystal", "End Crystal", Items.END_CRYSTAL,
            "item/end_crystal.png", "entity/end_crystal/end_crystal.png"),
    RESPAWN_ANCHOR("respawn_anchor", "Respawn Anchor", Items.RESPAWN_ANCHOR,
            "block/respawn_anchor_top.png", "block/respawn_anchor_top_off.png", "block/respawn_anchor_bottom.png",
            "block/respawn_anchor_side0.png", "block/respawn_anchor_side1.png", "block/respawn_anchor_side2.png",
            "block/respawn_anchor_side3.png", "block/respawn_anchor_side4.png"),
    GLOWSTONE("glowstone", "Glowstone", Items.GLOWSTONE, "block/glowstone.png"),
    GOLDEN_APPLE("golden_apple", "Golden Apple", Items.GOLDEN_APPLE, "item/golden_apple.png"),
    ENDER_PEARL("ender_pearl", "Ender Pearl", Items.ENDER_PEARL, "item/ender_pearl.png");

    public final String id;
    public final String title;
    public final Item item;
    public final String[] files;

    CustomItem(String id, String title, Item item, String... files) {
        this.id = id;
        this.title = title;
        this.item = item;
        this.files = files;
    }

    public String primary() { return files[0]; }
}

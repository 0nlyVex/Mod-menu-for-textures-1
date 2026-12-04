package dev.nrctweaks;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.*;

/** Dark, animated customizer menu: sidebar with categories (7 items + Anime Sky) and a content panel. */
public class CustomizerScreen extends Screen {
    private static final int W = 620, H = 360, SIDE = 160;
    private static final int BG = 0x0E0E11, PANEL = 0x17171C, CARD = 0x202027, CARD_HOVER = 0x2B2B35, ACCENT = 0x7C5CFF, TEXT = 0xFFFFFF, MUTED = 0x9A9AA6;

    private record Btn(int x, int y, int w, int h, Runnable action) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Btn> buttons = new ArrayList<>();
    private final Map<String, Float> hover = new HashMap<>();
    private Map<CustomItem, List<PackScanner.PackInfo>> packs = new EnumMap<>(CustomItem.class);
    private int category = 0; // 0..6 items, 7 = sky
    private float slide = 0f, open = 0f, scroll = 0f, scrollTarget = 0f;
    private long last = System.nanoTime();
    private int left, top;

    public CustomizerScreen() { super(Component.literal("NRC Customizer")); }

    @Override
    protected void init() {
        TexCache.clear();
        packs = PackScanner.scan();
    }

    @Override public boolean isPauseScreen() { return false; }

    private static int argb(float a, int rgb) { return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF); }

    private float anim(String key, boolean target, float dt) {
        float v = hover.getOrDefault(key, 0f);
        v += ((target ? 1f : 0f) - v) * Math.min(1f, dt * 14f);
        hover.put(key, v);
        return v;
    }

    private static int lerpRgb(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Rounded rectangle (radius ~3px) built from three overlapping fills. */
    private static void round(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 3, y, x + w - 3, y + h, color);
        g.fill(x, y + 3, x + w, y + h - 3, color);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
    }

    private boolean button(GuiGraphics g, String key, int x, int y, int w, int h, int base, boolean active, int mx, int my,
                           float dt, float alpha, Runnable action, Runnable content) {
        boolean over = mx >= x && mx < x + w && my >= y && my < y + h;
        float hv = anim(key, over || active, dt);
        int c = lerpRgb(base, active ? ACCENT : CARD_HOVER, active ? Math.max(hv, .85f) : hv);
        round(g, x, y, w, h, argb(alpha, c));
        if (content != null) content.run();
        buttons.add(new Btn(x, y, w, h, action));
        return over;
    }

    private void text(GuiGraphics g, String s, int x, int y, int rgb, float alpha) {
        g.drawString(this.font, s, x, y, argb(alpha, rgb));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        open += (1f - open) * Math.min(1f, dt * 10f);
        slide += (0f - slide) * Math.min(1f, dt * 12f);
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 16f);
        buttons.clear();

        g.fill(0, 0, this.width, this.height, argb(.55f * open, 0x000000));
        left = (this.width - W) / 2;
        top = (this.height - H) / 2 + (int) ((1f - open) * 14);
        float a = open;

        round(g, left - 2, top - 2, W + 4, H + 4, argb(a, 0x000000));
        round(g, left, top, W, H, argb(a, BG));
        round(g, left + 6, top + 6, SIDE - 6, H - 12, argb(a, PANEL));
        round(g, left + SIDE + 6, top + 6, W - SIDE - 12, H - 12, argb(a, PANEL));

        text(g, "NRC Customizer", left + 18, top + 16, TEXT, a);
        text(g, "Tweaks & Skys", left + 18, top + 28, MUTED, a);

        // ----- sidebar -----
        int y = top + 46;
        CustomItem[] items = CustomItem.values();
        for (int i = 0; i <= items.length; i++) {
            final int idx = i;
            final int rowY = y;
            boolean sky = i == items.length;
            String label = sky ? "Anime Sky" : items[i].title;
            button(g, "cat" + i, left + 12, y, SIDE - 18, 28, CARD, category == i, mx, my, dt, a, () -> {
                if (category != idx) { category = idx; slide = 1f; scroll = scrollTarget = 0; }
            }, () -> {
                if (!sky) g.renderItem(new ItemStack(items[idx].item), left + 18, rowY + 6);
                text(g, label, left + (sky ? 22 : 40), rowY + 10, TEXT, a);
            });
            y += 32;
        }
        String key = KeyBindingHelper.getBoundKeyOf(NrcTweaks.OPEN_KEY).getDisplayName().getString();
        text(g, "Menue-Taste: " + key, left + 14, top + H - 22, MUTED, a);

        // ----- content (slides in on category change) -----
        int cx = left + SIDE + 16 + (int) (slide * 28), cy = top + 16;
        int cw = W - SIDE - 32, ch = H - 32;
        float ca = a * (1f - slide * .8f);
        if (category < items.length) renderItem(g, items[category], cx, cy, cw, ch, mx, my, dt, ca);
        else renderSky(g, cx, cy, cw, ch, mx, my, dt, ca);
    }

    // ------------------------------------------------------------------ item page
    private void renderItem(GuiGraphics g, CustomItem item, int x, int y, int w, int h, int mx, int my, float dt, float a) {
        Config cfg = Config.get();
        String sel = cfg.itemPacks.get(item.id);
        text(g, item.title, x, y, TEXT, a);
        text(g, "Waehle fuer dieses Item ein eigenes Resource Pack.", x, y + 12, MUTED, a);

        // live preview box
        int px = x, py = y + 30, ps = 120;
        round(g, px, py, ps, ps, argb(a, CARD));
        PackScanner.PackInfo selPack = sel == null ? null : PackScanner.find(sel);
        TexCache.Tex tex = selPack == null ? null : TexCache.get(selPack, item.primary());
        if (tex != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), px + 12, py + 12, 0f, 0f, ps - 24, ps - 24,
                    tex.w(), tex.h(), tex.w(), tex.h());
        } else {
            g.pose().pushMatrix();
            g.pose().translate(px + 20, py + 20);
            g.pose().scale(5f, 5f);
            g.renderItem(new ItemStack(item.item), 0, 0);
            g.pose().popMatrix();
        }
        text(g, selPack == null ? "Standard" : "Vorschau", px + 6, py + ps + 6, MUTED, a);
        if (selPack != null) text(g, trim(selPack.name(), 18), px + 6, py + ps + 18, TEXT, a);

        button(g, "reset" + item.id, px, py + ps + 38, ps, 22, CARD, false, mx, my, dt, a, () -> {
            cfg.itemPacks.remove(item.id);
            cfg.save();
            PackApplier.apply();
        }, () -> text(g, "Zuruecksetzen", px + 22, py + ps + 44, TEXT, a));

        // pack list
        int lx = x + ps + 16, ly = y + 30, lw = w - ps - 16, lh = h - 38;
        List<PackScanner.PackInfo> list = packs.getOrDefault(item, List.of());
        int rowH = 34;
        int total = (list.size() + 1) * rowH;
        scrollTarget = Math.max(0, Math.min(scrollTarget, Math.max(0, total - lh)));
        g.enableScissor(lx, ly, lx + lw, ly + lh);
        int ry = ly - (int) scroll;
        // row 0: default
        listRow(g, "def" + item.id, lx, ry, lw, rowH - 4, sel == null, mx, my, dt, a, ly, lh, () -> {
            cfg.itemPacks.remove(item.id);
            cfg.save();
            PackApplier.apply();
        }, null, "Standard (Vanilla)", "Keine Aenderung");
        ry += rowH;
        for (PackScanner.PackInfo p : list) {
            final PackScanner.PackInfo pk = p;
            listRow(g, "p" + item.id + p.name(), lx, ry, lw, rowH - 4, p.name().equals(sel), mx, my, dt, a, ly, lh, () -> {
                cfg.itemPacks.put(item.id, pk.name());
                cfg.save();
                PackApplier.apply();
            }, TexCache.get(p, item.primary()), trim(p.name(), 34), p.zip() ? "ZIP-Pack" : "Ordner-Pack");
            ry += rowH;
        }
        g.disableScissor();
        if (list.isEmpty()) {
            text(g, "Keine Packs mit passender Textur gefunden.", lx + 8, ly + rowH + 6, MUTED, a);
            text(g, "Lege Packs in .minecraft/resourcepacks ab.", lx + 8, ly + rowH + 18, MUTED, a);
        }
    }

    private void listRow(GuiGraphics g, String key, int x, int y, int w, int h, boolean selected, int mx, int my, float dt, float a,
                         int clipY, int clipH, Runnable action, TexCache.Tex thumb, String title, String sub) {
        boolean visible = y + h > clipY && y < clipY + clipH;
        if (!visible) return;
        boolean over = mx >= x && mx < x + w && my >= Math.max(y, clipY) && my < Math.min(y + h, clipY + clipH) && my >= y;
        float hv = anim(key, over || selected, dt);
        int c = lerpRgb(CARD, selected ? ACCENT : CARD_HOVER, selected ? Math.max(.55f, hv * .8f) : hv);
        round(g, x, y, w, h, argb(a, c));
        if (thumb != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, thumb.id(), x + 6, y + 5, 0f, 0f, 20, 20, thumb.w(), thumb.h(), thumb.w(), thumb.h());
        } else {
            round(g, x + 6, y + 5, 20, 20, argb(a, 0x0E0E11));
        }
        text(g, title, x + 34, y + 6, TEXT, a);
        text(g, sub, x + 34, y + 17, selected ? 0xE6E0FF : MUTED, a);
        if (selected) text(g, "AKTIV", x + w - 38, y + 11, TEXT, a);
        if (my >= clipY && my < clipY + clipH) buttons.add(new Btn(x, y, w, h, action));
    }

    // ------------------------------------------------------------------ sky page
    private void renderSky(GuiGraphics g, int x, int y, int w, int h, int mx, int my, float dt, float a) {
        Config cfg = Config.get();
        text(g, "Anime Sky", x, y, TEXT, a);
        text(g, "360 Grad Cubemap-Skys direkt in der Mod.", x, y + 12, MUTED, a);

        button(g, "skytoggle", x + w - 110, y, 110, 22, CARD, cfg.skyEnabled, mx, my, dt, a, () -> {
            cfg.skyEnabled = !cfg.skyEnabled;
            if (cfg.skyEnabled && Skybox.VANILLA.equals(cfg.sky)) cfg.sky = Skybox.ALL.get(0).id();
            cfg.save();
        }, () -> text(g, cfg.skyEnabled ? "Sky: AN" : "Sky: AUS", x + w - 80, y + 7, TEXT, a));

        int gy = y + 34, gh = h - 40, cols = 3, gap = 8;
        int cardW = (w - gap * (cols - 1)) / cols, cardH = 92;
        int count = Skybox.ALL.size() + 1;
        int rows = (count + cols - 1) / cols;
        int total = rows * (cardH + gap);
        scrollTarget = Math.max(0, Math.min(scrollTarget, Math.max(0, total - gh)));
        g.enableScissor(x, gy, x + w, gy + gh);
        for (int i = 0; i < count; i++) {
            int cx = x + (i % cols) * (cardW + gap);
            int cy = gy + (i / cols) * (cardH + gap) - (int) scroll;
            if (cy + cardH < gy || cy > gy + gh) continue;
            final Skybox sb = i == 0 ? null : Skybox.ALL.get(i - 1);
            String id = sb == null ? Skybox.VANILLA : sb.id();
            boolean selected = id.equals(cfg.sky);
            boolean over = mx >= cx && mx < cx + cardW && my >= cy && my < cy + cardH && my >= gy && my < gy + gh;
            float hv = anim("sky" + id, over || selected, dt);
            round(g, cx, cy, cardW, cardH, argb(a, lerpRgb(CARD, selected ? ACCENT : CARD_HOVER, selected ? .8f : hv)));
            int iw = cardW - 8, ih = (int) (iw * 9f / 16f);
            if (sb != null) {
                g.blit(RenderPipelines.GUI_TEXTURED, sb.preview(), cx + 4, cy + 4, 0f, 0f, iw, ih, 640, 360, 640, 360);
            } else {
                g.fillGradient(cx + 4, cy + 4, cx + 4 + iw, cy + 4 + ih, argb(a, 0x78A7FF), argb(a, 0xC8DCFF));
            }
            text(g, sb == null ? "Vanilla Sky" : sb.name(), cx + 6, cy + ih + 9, TEXT, a);
            if (my >= gy && my < gy + gh) {
                buttons.add(new Btn(cx, cy, cardW, cardH, () -> {
                    cfg.sky = id;
                    cfg.skyEnabled = sb != null;
                    cfg.save();
                }));
            }
        }
        g.disableScissor();
    }

    private static String trim(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 1) + "…"; }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (int i = buttons.size() - 1; i >= 0; i--) {
                Btn b = buttons.get(i);
                if (b.hit(event.x(), event.y())) { b.action().run(); return true; }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        scrollTarget -= (float) (sy * 28);
        if (scrollTarget < 0) scrollTarget = 0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        InputConstants.Key bound = KeyBindingHelper.getBoundKeyOf(NrcTweaks.OPEN_KEY);
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == bound.getValue()) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}

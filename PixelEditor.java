package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Pixel-Editor für eine einzelne Textur (Item, Block, End-Crystal ...). */
public class PixelEditor extends Screen {
    private static final int[] PAL = {
            0x000000, 0x2B2B2B, 0x555555, 0x808080, 0xAAAAAA, 0xD0D0D0, 0xFFFFFF, 0x5C3A21,
            0x8B5A2B, 0xC68E5B, 0xF5D0A9, 0x7F1D1D, 0xDC2626, 0xF97316, 0xFACC15, 0xFDE68A,
            0x14532D, 0x16A34A, 0x84CC16, 0x0E7490, 0x22D3EE, 0x2563EB, 0x1E3A8A, 0x7C3AED,
            0xA78BFA, 0xDB2777, 0xF472B6, 0x4C1D95, 0x064E3B, 0x92400E, 0xE879F9, 0x67E8F9};
    static final int BG = 0xF0101218, SIDE = 0xFF151721, CARD = 0xFF1D2030, CARD_H = 0xFF2B3050;
    static final int ACC = 0xFF8B5CF6, ACC_H = 0xFFA78BFA, TXT = 0xFFF1F3F9, DIM = 0xFF8A90A6, OK = 0xFF4ADE80;

    private final Screen parent;
    private final Identifier id;
    private final String label;
    private int w = 16, h = 16;
    private int[] px = new int[256];
    private final Deque<int[]> undo = new ArrayDeque<>();
    private int tool = 0; // 0 Stift, 1 Radierer, 2 Füllen, 3 Pipette
    private int color = abgr(0xDC2626);
    private boolean mirror = false, painting = false;
    private String status = "";
    private int cx, cy, cell, px0, py0, pw, ph;
    private final List<Runnable> actions = new ArrayList<>();
    private final List<int[]> hitRects = new ArrayList<>();

    public PixelEditor(Screen parent, Identifier id, String label) {
        super(Text.literal("Editor"));
        this.parent = parent;
        this.id = id;
        this.label = label;
        load();
    }

    private static int abgr(int rgb) {
        return 0xFF000000 | rgb;
    }

    private static int argb(int c) {
        return c;
    }

    private void load() {
        File ef = ItemCatalog.editFile(id);
        try {
            InputStream in = ef.exists() ? new FileInputStream(ef)
                    : MinecraftClient.getInstance().getResourceManager().getResource(id).get().getInputStream();
            try (in) {
                NativeImage img = NativeImage.read(in);
                w = img.getWidth();
                h = img.getHeight();
                px = new int[w * h];
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = img.getColorArgb(x, y);
                img.close();
            }
        } catch (Exception e) {
            status = "Textur konnte nicht geladen werden";
        }
    }

    private void pushUndo() {
        undo.push(px.clone());
        if (undo.size() > 40) undo.removeLast();
    }

    private void set(int x, int y, int col) {
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        px[y * w + x] = col;
    }

    private void paintAt(int x, int y) {
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        switch (tool) {
            case 0, 1 -> {
                int col = tool == 0 ? color : 0;
                set(x, y, col);
                if (mirror) set(w - 1 - x, y, col);
            }
            case 2 -> flood(x, y);
            case 3 -> {
                int p = px[y * w + x];
                if ((p >>> 24) != 0) color = p;
                tool = 0;
            }
        }
    }

    private void flood(int sx, int sy) {
        int target = px[sy * w + sx];
        if (target == color) return;
        Deque<int[]> st = new ArrayDeque<>();
        st.push(new int[]{sx, sy});
        while (!st.isEmpty()) {
            int[] p = st.pop();
            int x = p[0], y = p[1];
            if (x < 0 || y < 0 || x >= w || y >= h || px[y * w + x] != target) continue;
            px[y * w + x] = color;
            st.push(new int[]{x + 1, y}); st.push(new int[]{x - 1, y});
            st.push(new int[]{x, y + 1}); st.push(new int[]{x, y - 1});
        }
    }

    private void save() {
        try {
            NativeImage img = new NativeImage(w, h, true);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setColorArgb(x, y, px[y * w + x]);
            File f = ItemCatalog.editFile(id);
            Files.createDirectories(f.toPath().getParent());
            img.writeTo(f.toPath());
            img.close();
            status = "Gespeichert. Kommt beim Pack-Erstellen mit.";
        } catch (Exception e) {
            status = "Fehler beim Speichern";
        }
    }

    private void resetVanilla() {
        File f = ItemCatalog.editFile(id);
        if (f.exists()) f.delete();
        undo.clear();
        File gone = f;
        load();
        status = "Zurück auf Original";
    }

    private void rrect(DrawContext c, int x, int y, int ww, int hh, int col) {
        c.fill(x + 1, y, x + ww - 1, y + hh, col);
        c.fill(x, y + 1, x + ww, y + hh - 1, col);
    }

    private void btn(DrawContext c, int mx, int my, int x, int y, int ww, int hh, String l, boolean on, boolean primary, Runnable r) {
        boolean hv = mx >= x && mx < x + ww && my >= y && my < y + hh;
        int base = primary ? (hv ? ACC_H : ACC) : on ? ACC : (hv ? CARD_H : CARD);
        rrect(c, x, y, ww, hh, base);
        c.drawText(textRenderer, l, x + (ww - textRenderer.getWidth(l)) / 2, y + (hh - 8) / 2, TXT, false);
        hitRects.add(new int[]{x, y, ww, hh, actions.size()});
        actions.add(r);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        hitRects.clear();
        actions.clear();
        renderBackground(c, mx, my, delta);
        pw = Math.min(width - 16, 440);
        ph = Math.min(height - 16, 250);
        px0 = (width - pw) / 2;
        py0 = (height - ph) / 2;
        rrect(c, px0, py0, pw, ph, BG);
        c.drawText(textRenderer, "Editor: " + label, px0 + 10, py0 + 9, TXT, true);
        c.drawText(textRenderer, w + "x" + h + "  |  " + id.getPath(), px0 + 10, py0 + 20, DIM, false);

        cell = Math.max(2, Math.min(10, 170 / Math.max(w, h)));
        cx = px0 + 10;
        cy = py0 + 36;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int gx = cx + x * cell, gy = cy + y * cell;
                c.fill(gx, gy, gx + cell, gy + cell, ((x + y) & 1) == 0 ? 0xFF2A2E45 : 0xFF343955);
                int p = px[y * w + x];
                if ((p >>> 24) != 0) c.fill(gx, gy, gx + cell, gy + cell, argb(p));
            }
        }
        int hx = (mx - cx) / cell, hy = (my - cy) / cell;
        if (mx >= cx && my >= cy && hx < w && hy < h) {
            c.drawBorder(cx + hx * cell, cy + hy * cell, cell, cell, 0xFFFFFFFF);
        }

        int rx = Math.max(cx + 10 * 0 + 16 * 10 + 20, cx + w * cell + 14);
        rx = Math.min(rx, px0 + pw - 230);
        String[] tools = {"Stift", "Radierer", "Füllen", "Pipette"};
        for (int i = 0; i < 4; i++) {
            final int t = i;
            btn(c, mx, my, rx + i * 57, py0 + 36, 55, 16, tools[i], tool == i, false, () -> tool = t);
        }
        for (int i = 0; i < PAL.length; i++) {
            int gx = rx + (i % 8) * 16, gy = py0 + 58 + (i / 8) * 16;
            c.fill(gx, gy, gx + 14, gy + 14, argb(abgr(PAL[i])));
            if (color == abgr(PAL[i])) c.drawBorder(gx - 1, gy - 1, 16, 16, 0xFFFFFFFF);
            final int col = abgr(PAL[i]);
            hitRects.add(new int[]{gx, gy, 14, 14, actions.size()});
            actions.add(() -> { color = col; if (tool == 1 || tool == 3) tool = 0; });
        }
        // Vorschau
        int vx = rx + 134, vy = py0 + 58;
        rrect(c, vx, vy, 90, 64, CARD);
        c.drawText(textRenderer, "Vorschau", vx + 5, vy + 4, DIM, false);
        int sc = Math.max(1, Math.min(3, 48 / Math.max(w, h)));
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int p = px[y * w + x];
                if ((p >>> 24) != 0) c.fill(vx + 20 + x * sc, vy + 14 + y * sc, vx + 20 + (x + 1) * sc, vy + 14 + (y + 1) * sc, argb(p));
            }
        int ay = py0 + 126;
        btn(c, mx, my, rx, ay, 110, 16, mirror ? "Spiegeln: an" : "Spiegeln: aus", mirror, false, () -> mirror = !mirror);
        btn(c, mx, my, rx + 114, ay, 110, 16, "Rückgängig", false, false, this::undoLast);
        btn(c, mx, my, rx, ay + 20, 110, 16, "Alles löschen", false, false, () -> {
            pushUndo();
            java.util.Arrays.fill(px, 0);
        });
        btn(c, mx, my, rx + 114, ay + 20, 110, 16, "Original laden", false, false, this::resetVanilla);
        btn(c, mx, my, rx, ay + 44, 110, 18, "Speichern", false, true, this::save);
        btn(c, mx, my, rx + 114, ay + 44, 110, 18, "Zurück", false, false, this::close);
        if (!status.isEmpty()) c.drawText(textRenderer, textRenderer.trimToWidth(status, 224), rx, ay + 68, OK, false);
        c.drawText(textRenderer, "Strg+Z = rückgängig", rx, py0 + ph - 14, DIM, false);
    }

    private void undoLast() {
        if (!undo.isEmpty()) px = undo.pop();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x(), my = click.y();
        for (int i = hitRects.size() - 1; i >= 0; i--) {
            int[] r = hitRects.get(i);
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                actions.get(r[4]).run();
                return true;
            }
        }
        int x = (int) ((mx - cx) / cell), y = (int) ((my - cy) / cell);
        if (mx >= cx && my >= cy && x < w && y < h) {
            pushUndo();
            painting = true;
            paintAt(x, y);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (painting && (tool == 0 || tool == 1)) {
            paintAt((int) ((click.x() - cx) / cell), (int) ((click.y() - cy) / cell));
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        painting = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_Z && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            undoLast();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }
}

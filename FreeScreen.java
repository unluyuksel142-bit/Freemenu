package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

/** Das FreeMenu: eigenes Flat-Design mit Seitenleiste, Kartenraster und Vorschau. */
public class FreeScreen extends Screen {
    static final int BG = 0xF0101218, SIDE = 0xFF151721, CARD = 0xFF1D2030, CARD_H = 0xFF2B3050;
    static final int ACC = 0xFF8B5CF6, ACC_H = 0xFFA78BFA, ACC2 = 0xFF22D3EE;
    static final int TXT = 0xFFF1F3F9, DIM = 0xFF8A90A6, OK = 0xFF4ADE80, BAD = 0xFFF87171;

    enum Tab {
        SKINS("Skins"), CAPES("Capes"), ACCESSORIES("Accessoires"), EMOTES("Emotes"),
        MODS("Mods"), FRIENDS("Freunde"), CREATOR("Pack-Creator");
        final String label;
        Tab(String l) { label = l; }
    }

    record Hit(int x, int y, int w, int h, Runnable r) {}

    static class Drag {
        int x, w;
        float min, max;
        Consumer<Float> set;
        Runnable done;
    }

    private static Tab tab = Tab.SKINS;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();
    private final Map<Tab, Float> scroll = new EnumMap<>(Tab.class);
    private final Field friendField = new Field("", 16);
    private final Field skinField = new Field("", 24);
    private final Field itemSearch = new Field("", 20);
    private static boolean itemsMode = false;
    private static boolean mixMode = false;
    private static int mixCat = 0;
    private float mixListScroll = 0;
    private final Field mixSearch = new Field("", 20);
    private static int itemCat = 0;
    private Field focus;
    private Drag drag;
    private int lastMx;
    private String status = "";
    private long statusAt;
    private int px, py, pw, ph;
    private static final int SIDE_W = 96;

    public FreeScreen() {
        super(Text.literal("FreeMenu"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- Helfer ----------
    private static int mix(int a, int b, float t) {
        int r = 0;
        for (int s = 0; s <= 24; s += 8) {
            int ca = (a >> s) & 255, cb = (b >> s) & 255;
            r |= ((int) (ca + (cb - ca) * t) & 255) << s;
        }
        return r;
    }

    private float anim(String k, boolean on) {
        float v = anim.getOrDefault(k, 0f);
        v += ((on ? 1f : 0f) - v) * 0.3f;
        anim.put(k, v);
        return v;
    }

    private static boolean hov(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Zeichnet eine Textur (alte Parameter-Reihenfolge: x,y,Breite,Höhe,u,v,Region,Textur). */
    private void tex(DrawContext c, Identifier id, int x, int y, int dw, int dh, int u, int v, int rw, int rh, int tw, int th) {
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, dw, dh, rw, rh, tw, th);
    }

    private void rrect(DrawContext c, int x, int y, int w, int h, int col) {
        c.fill(x + 1, y, x + w - 1, y + h, col);
        c.fill(x, y + 1, x + w, y + h - 1, col);
    }

    private void text(DrawContext c, String s, int x, int y, int col) {
        c.drawText(textRenderer, s, x, y, col, false);
    }

    private void toast(String s) {
        status = s;
        statusAt = System.currentTimeMillis();
    }

    private void button(DrawContext c, int mx, int my, int x, int y, int w, int h, String label, boolean primary, Runnable r) {
        float a = anim(label + x + "," + y, hov(mx, my, x, y, w, h));
        rrect(c, x, y, w, h, primary ? mix(ACC, ACC_H, a) : mix(CARD, CARD_H, a));
        text(c, label, x + (w - textRenderer.getWidth(label)) / 2, y + (h - 8) / 2, TXT);
        hits.add(new Hit(x, y, w, h, r));
    }

    private void toggle(DrawContext c, int mx, int my, int x, int y, int w, String label, String sub, boolean on, Consumer<Boolean> set) {
        float a = anim("t" + label, hov(mx, my, x, y, w, 24));
        rrect(c, x, y, w, 24, mix(CARD, CARD_H, a));
        text(c, label, x + 8, y + 3, TXT);
        text(c, sub, x + 8, y + 13, DIM);
        float k = anim("k" + label, on);
        rrect(c, x + w - 30, y + 7, 22, 10, mix(0xFF3A3F58, ACC, k));
        c.fill(x + w - 28 + (int) (10 * k), y + 9, x + w - 28 + (int) (10 * k) + 8, y + 15, TXT);
        hits.add(new Hit(x, y, w, 24, () -> set.accept(!on)));
    }

    private void field(DrawContext c, int mx, int my, int x, int y, int w, Field f, String hint) {
        boolean fo = focus == f;
        rrect(c, x, y, w, 16, CARD);
        if (fo) c.drawBorder(x, y, w, 16, ACC);
        String shown = f.text.isEmpty() && !fo ? hint : f.text;
        int col = f.text.isEmpty() && !fo ? DIM : TXT;
        shown = textRenderer.trimToWidth(shown, w - 12);
        text(c, shown, x + 5, y + 4, col);
        if (fo && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cx = x + 5 + textRenderer.getWidth(shown);
            c.fill(cx, y + 3, cx + 1, y + 13, TXT);
        }
        hits.add(new Hit(x, y, w, 16, () -> focus = f));
    }

    private void slider(DrawContext c, int x, int y, int w, String label, float v, float min, float max,
                        String val, Consumer<Float> set, Runnable done) {
        rrect(c, x, y, w, 15, CARD);
        float t = (v - min) / (max - min);
        c.fill(x + 1, y + 1, x + 1 + (int) ((w - 2) * t), y + 14, 0xAA6D44D8);
        text(c, label, x + 5, y + 4, TXT);
        text(c, val, x + w - 5 - textRenderer.getWidth(val), y + 4, TXT);
        Drag d = new Drag();
        d.x = x; d.w = w; d.min = min; d.max = max; d.set = set; d.done = done;
        hits.add(new Hit(x, y, w, 15, () -> { drag = d; applyDrag(lastMx); }));
    }

    private void applyDrag(int mx) {
        if (drag == null) return;
        float t = Math.max(0f, Math.min(1f, (mx - drag.x) / (float) drag.w));
        drag.set.accept(drag.min + t * (drag.max - drag.min));
    }

    // ---------- Render ----------
    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        hits.clear();
        renderBackground(c, mx, my, delta);
        pw = Math.min(width - 16, 440);
        ph = Math.min(height - 16, 250);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rrect(c, px, py, pw, ph, BG);
        c.fill(px, py, px + SIDE_W, py + ph, SIDE);
        c.fill(px, py + 3, px + 2, py + 27, ACC);

        c.drawText(textRenderer, "FREEMENU", px + 10, py + 9, TXT, true);
        text(c, "BETA 0.2", px + 10, py + 19, ACC_H);

        int ty = py + 34;
        for (Tab t : Tab.values()) {
            boolean sel = t == tab;
            float a = anim("tab" + t, sel || hov(mx, my, px, ty, SIDE_W, 20));
            if (sel || a > 0.02f) c.fill(px + 4, ty, px + SIDE_W - 4, ty + 20, mix(SIDE, CARD_H, a));
            if (sel) c.fill(px + 4, ty + 3, px + 6, ty + 17, ACC2);
            text(c, t.label, px + 14, ty + 6, sel ? TXT : DIM);
            final Tab tt = t;
            hits.add(new Hit(px, ty, SIDE_W, 20, () -> { tab = tt; focus = null; }));
            ty += 22;
        }
        text(c, "Rechte Shift = zu", px + 8, py + ph - 14, DIM);

        int x = px + SIDE_W + 8, y = py + 8, w = pw - SIDE_W - 16;
        c.drawText(textRenderer, tab.label, x, y, TXT, true);
        c.fill(x, y + 12, x + w, y + 13, 0xFF2A2E45);
        if (tab == Tab.CREATOR) {
            button(c, mx, my, x + w - 140, y - 3, 44, 13, "Farben", !itemsMode && !mixMode, () -> { itemsMode = false; mixMode = false; scroll.put(Tab.CREATOR, 0f); });
            button(c, mx, my, x + w - 94, y - 3, 44, 13, "Items", itemsMode && !mixMode, () -> { itemsMode = true; mixMode = false; scroll.put(Tab.CREATOR, 0f); });
            button(c, mx, my, x + w - 48, y - 3, 48, 13, "Mixen", mixMode, () -> { mixMode = true; scroll.put(Tab.CREATOR, 0f); });
        }
        y += 18;
        int h = ph - 16 - 18;

        switch (tab) {
            case SKINS, CAPES, ACCESSORIES -> appearance(c, mx, my, x, y, w, h, tab);
            case EMOTES -> emotes(c, mx, my, x, y, w, h);
            case MODS -> mods(c, mx, my, x, y, w, h);
            case FRIENDS -> friends(c, mx, my, x, y, w, h);
            case CREATOR -> creator(c, mx, my, x, y, w, h);
        }

        long age = System.currentTimeMillis() - statusAt;
        if (age < 2500 && !status.isEmpty()) {
            int tw = textRenderer.getWidth(status) + 14;
            int tx = px + SIDE_W + (pw - SIDE_W - tw) / 2;
            rrect(c, tx, py + ph - 22, tw, 16, 0xFF0B0C11);
            c.drawBorder(tx, py + ph - 22, tw, 16, ACC);
            text(c, status, tx + 7, py + ph - 18, TXT);
        }
    }

    // ---------- Skins / Capes / Accessoires ----------
    private void appearance(DrawContext c, int mx, int my, int x, int y, int w, int h, Tab t) {
        int prevW = 104;
        int gw = w - prevW - 8;
        String cat = t == Tab.SKINS ? "skins" : t == Tab.CAPES ? "capes" : "accessories";
        Path folder = ContentManager.folder(cat);

        int bx = x;
        button(c, mx, my, bx, y, 56, 16, "Ordner", false, () -> Util.getOperatingSystem().open(folder.toFile().toURI()));
        bx += 60;
        if (t == Tab.SKINS) {
            button(c, mx, my, bx, y, 44, 16, ContentManager.slim ? "Slim" : "Wide", false,
                    () -> ContentManager.setSlim(!ContentManager.slim));
            bx += 48;
        }
        button(c, mx, my, bx, y, 52, 16, "Reset", false, () -> {
            if (t == Tab.SKINS) ContentManager.setSkin(null);
            else if (t == Tab.CAPES) ContentManager.setCape(null);
            else {
                ContentManager.accessories.clear();
                Settings.setList("acc", new ArrayList<>());
                ContentManager.rebuild();
            }
            toast("Zurückgesetzt");
        });

        int gy0 = 22;
        if (t == Tab.SKINS) {
            field(c, mx, my, x, y + 20, gw - 100, skinField, "Spielername ...");
            button(c, mx, my, x + gw - 96, y + 20, 52, 16, "Kopieren", true, this::copySkin);
            button(c, mx, my, x + gw - 40, y + 20, 40, 16, "Suche", false, this::searchSkins);
            gy0 = 42;
        }
        grid(c, mx, my, x, y + gy0, gw, h - gy0, t, ContentManager.list(folder, ".png"));

        int rx = x + gw + 8;
        rrect(c, rx, y, prevW, h, CARD);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            InventoryScreen.drawEntity(c, rx, y + 4, rx + prevW, y + h - 22, 46, 0.0625f, mx, my, mc.player);
        }
        String hint = t == Tab.SKINS ? "PNG 64x64 im Ordner"
                : t == Tab.CAPES ? "PNG 64x32 im Ordner" : "Overlay im Skin-Layout";
        text(c, hint, rx + (prevW - textRenderer.getWidth(hint)) / 2, y + h - 14, DIM);
    }

    private boolean isSelected(Tab t, File f) {
        return switch (t) {
            case SKINS -> ContentManager.skinFile != null && ContentManager.skinFile.getName().equals(f.getName());
            case CAPES -> ContentManager.capeFile != null && ContentManager.capeFile.getName().equals(f.getName());
            default -> ContentManager.accessories.contains(f.getName());
        };
    }

    private void clickItem(Tab t, File f) {
        switch (t) {
            case SKINS -> { ContentManager.setSkin(f); toast("Skin: " + f.getName()); }
            case CAPES -> { ContentManager.setCape(f); toast("Cape: " + f.getName()); }
            default -> {
                ContentManager.toggleAccessory(f);
                toast(ContentManager.accessories.contains(f.getName()) ? "An: " + f.getName() : "Aus: " + f.getName());
            }
        }
    }

    private void grid(DrawContext c, int mx, int my, int x, int y, int w, int h, Tab t, List<File> files) {
        if (files.isEmpty()) {
            text(c, "Noch leer. Klick auf \"Ordner\"", x, y + 4, DIM);
            text(c, "und lege PNG-Dateien hinein.", x, y + 16, DIM);
            return;
        }
        final int cw = 54, chh = 60, gap = 5;
        int cols = Math.max(1, (w + gap) / (cw + gap));
        int rows = (files.size() + cols - 1) / cols;
        float max = Math.max(0, rows * (chh + gap) - h);
        float sc = Math.min(max, Math.max(0, scroll.getOrDefault(t, 0f)));
        scroll.put(t, sc);
        c.enableScissor(x, y, x + w, y + h);
        for (int i = 0; i < files.size(); i++) {
            int gx = x + (i % cols) * (cw + gap);
            int gy = y + (i / cols) * (chh + gap) - (int) sc;
            if (gy + chh < y || gy > y + h) continue;
            final File f = files.get(i);
            boolean hv = hov(mx, my, gx, gy, cw, chh) && my >= y && my < y + h;
            float a = anim("g" + t + f.getName(), hv);
            rrect(c, gx, gy, cw, chh, mix(CARD, CARD_H, a));
            if (isSelected(t, f)) c.drawBorder(gx, gy, cw, chh, ACC);
            var tx = ContentManager.thumb(f);
            if (tx != null) {
                if (t == Tab.SKINS) {
                    tex(c, tx.id(), gx + 11, gy + 6, 32, 32, 8, 8, 8, 8, tx.w(), tx.h());
                    tex(c, tx.id(), gx + 9, gy + 4, 36, 36, 40, 8, 8, 8, tx.w(), tx.h());
                } else if (t == Tab.CAPES) {
                    tex(c, tx.id(), gx + 17, gy + 4, 20, 32, 1, 1, 10, 16, tx.w(), tx.h());
                } else {
                    c.fill(gx + 11, gy + 6, gx + 43, gy + 38, 0xFF3A3F58);
                    tex(c, tx.id(), gx + 11, gy + 6, 32, 32, 40, 8, 8, 8, tx.w(), tx.h());
                    tex(c, tx.id(), gx + 11, gy + 6, 32, 32, 40, 0, 8, 8, tx.w(), tx.h());
                }
            }
            String n = f.getName().replaceFirst("(?i)\\.png$", "");
            n = textRenderer.trimToWidth(n, cw - 6);
            text(c, n, gx + (cw - textRenderer.getWidth(n)) / 2, gy + chh - 14, TXT);
            if (isSelected(t, f)) text(c, "aktiv", gx + (cw - textRenderer.getWidth("aktiv")) / 2, gy + chh - 24, OK);
            int hy = Math.max(gy, y), hb = Math.min(gy + chh, y + h);
            hits.add(new Hit(gx, hy, cw, hb - hy, () -> clickItem(t, f)));
        }
        c.disableScissor();
    }

    private void copySkin() {
        String n = skinField.text.trim();
        if (!n.matches("[A-Za-z0-9_]{1,16}")) {
            toast("Ungültiger Name");
            return;
        }
        toast("Lade Skin von " + n + " ...");
        SkinFetcher.copy(n, this::toast);
    }

    private void searchSkins() {
        String q = skinField.text.trim();
        String url = "https://www.google.com/search?q=" + java.net.URLEncoder.encode("minecraft skin " + q + " download",
                java.nio.charset.StandardCharsets.UTF_8);
        Util.getOperatingSystem().open(URI.create(url));
    }

    // ---------- Emotes ----------
    private void emotes(DrawContext c, int mx, int my, int x, int y, int w, int h) {
        int cw = (w - 10) / 3, chh = 50, i = 0;
        for (Emotes.Emote e : Emotes.Emote.values()) {
            int gx = x + (i % 3) * (cw + 5), gy = y + (i / 3) * (chh + 5);
            float a = anim("e" + e, hov(mx, my, gx, gy, cw, chh));
            rrect(c, gx, gy, cw, chh, mix(CARD, CARD_H, a));
            rrect(c, gx + cw / 2 - 12, gy + 6, 24, 24, mix(0xFF3A3F58, ACC, a));
            String ch = e.label.substring(0, 1);
            c.drawText(textRenderer, ch, gx + cw / 2 - textRenderer.getWidth(ch) / 2, gy + 14, TXT, true);
            text(c, e.label, gx + (cw - textRenderer.getWidth(e.label)) / 2, gy + 35, TXT);
            hits.add(new Hit(gx, gy, cw, chh, () -> {
                Emotes.play(e);
                MinecraftClient.getInstance().setScreen(null);
            }));
            i++;
        }
        int by = y + 2 * (chh + 5) + 2;
        button(c, mx, my, x, by, 80, 16, "Emote stoppen", false, Emotes::stop);
        text(c, "Alle Emotes sind gratis. Mehr folgen.", x + 88, by + 4, DIM);
    }

    // ---------- Mods ----------
    private void mods(DrawContext c, int mx, int my, int x, int y, int w, int h) {
        int cw = (w - 5) / 2;
        String[][] m = {
                {"fps", "FPS-Anzeige", "FPS oben links"},
                {"coords", "Koordinaten", "XYZ-Anzeige"},
                {"ping", "Ping", "Latenz zum Server"},
                {"keys", "Tasten-Anzeige", "WASD unten links"},
                {"sprint", "Auto-Sprint", "Immer sprinten"},
                {"zoom", "Zoom", "Taste C halten"}};
        for (int i = 0; i < m.length; i++) {
            final String key = m[i][0];
            boolean def = key.equals("zoom");
            toggle(c, mx, my, x + (i % 2) * (cw + 5), y + (i / 2) * 27, cw, m[i][1], m[i][2], Settings.bool(key, def),
                    v -> Settings.set(key, String.valueOf(v)));
        }
        toggle(c, mx, my, x, y + 81, cw, "Max. Helligkeit", "Nacht & Höhlen hell", Modules.bright(), Modules::setBright);
        button(c, mx, my, x + cw + 5, y + 81, cw, 24, "FPS-Boost (Grafik-Preset)", true, () -> {
            Modules.applyFpsBoost();
            toast("FPS-Boost aktiv");
        });
        text(c, "Empfohlene Performance-Mods (Modrinth):", x, y + 114, DIM);
        String[][] mods = {{"Sodium", "sodium"}, {"Lithium", "lithium"}, {"FerriteCore", "ferrite-core"},
                {"Entity Culling", "entityculling"}, {"ImmediatelyFast", "immediatelyfast"}, {"Iris", "iris"}};
        int bw = (w - 10) / 3;
        for (int i = 0; i < mods.length; i++) {
            final String slug = mods[i][1];
            button(c, mx, my, x + (i % 3) * (bw + 5), y + 126 + (i / 3) * 20, bw, 16, mods[i][0], false,
                    () -> Util.getOperatingSystem().open(URI.create("https://modrinth.com/mod/" + slug)));
        }
    }

    // ---------- Freunde ----------
    private void friends(DrawContext c, int mx, int my, int x, int y, int w, int h) {
        field(c, mx, my, x, y, w - 66, friendField, "Spielername ...");
        button(c, mx, my, x + w - 62, y, 62, 16, "Hinzufügen", true, this::addFriend);
        List<String> list = Settings.list("friends");
        Set<String> online = new HashSet<>();
        var nh = MinecraftClient.getInstance().getNetworkHandler();
        if (nh != null) for (PlayerListEntry e : nh.getPlayerList()) online.add(e.getProfile().name().toLowerCase());
        if (list.isEmpty()) {
            text(c, "Noch keine Freunde. Namen oben eintragen.", x, y + 28, DIM);
            text(c, "Online-Status gilt für deinen aktuellen Server.", x, y + 40, DIM);
            return;
        }
        int ry = y + 22;
        for (String f : new ArrayList<>(list)) {
            if (ry + 20 > y + h) break;
            boolean on = online.contains(f.toLowerCase());
            rrect(c, x, ry, w, 20, CARD);
            c.fill(x + 6, ry + 7, x + 12, ry + 13, on ? OK : 0xFF4B5068);
            text(c, f, x + 18, ry + 6, TXT);
            text(c, on ? "online" : "offline", x + 18 + textRenderer.getWidth(f) + 8, ry + 6, on ? OK : DIM);
            button(c, mx, my, x + w - 100, ry + 2, 50, 16, "Nachricht", false, () ->
                    MinecraftClient.getInstance().setScreen(new ChatScreen("/msg " + f + " ", false)));
            button(c, mx, my, x + w - 46, ry + 2, 42, 16, "Weg", false, () -> {
                List<String> l = Settings.list("friends");
                l.remove(f);
                Settings.setList("friends", l);
            });
            ry += 23;
        }
    }

    private void addFriend() {
        String n = friendField.text.trim();
        if (n.isEmpty()) return;
        List<String> l = Settings.list("friends");
        if (l.stream().noneMatch(s -> s.equalsIgnoreCase(n))) {
            l.add(n);
            Settings.setList("friends", l);
            toast(n + " hinzugefügt");
        }
        friendField.text = "";
    }

    // ---------- Pack-Creator ----------
    private void creator(DrawContext c, int mx, int my, int x, int y, int w, int h) {
        if (mixMode) creatorMixer(c, mx, my, x, y, w, h);
        else if (itemsMode) creatorItems(c, mx, my, x, y, w, h);
        else creatorColors(c, mx, my, x, y, w, h);
    }

    private void creatorMixer(DrawContext c, int mx, int my, int x, int y, int w, int h) {
        PackMixer.ensureLoaded();
        List<PackMixer.Source> src = PackMixer.sources;
        int lw = 104;
        text(c, "Packs", x, y + 2, DIM);
        int ly = y + 14, listH = h - 14 - 40;
        float maxL = Math.max(0, src.size() * 17 - listH);
        mixListScroll = Math.min(maxL, Math.max(0, mixListScroll));
        c.enableScissor(x, ly, x + lw, ly + listH);
        for (int i = 0; i < src.size(); i++) {
            int ry = ly + i * 17 - (int) mixListScroll;
            if (ry + 16 < ly || ry > ly + listH) continue;
            final int idx = i;
            boolean sel = i == PackMixer.selected;
            boolean hv = hov(mx, my, x, ry, lw, 16) && my >= ly && my < ly + listH;
            float a = anim("mp" + i, hv);
            rrect(c, x, ry, lw, 16, sel ? ACC : mix(CARD, CARD_H, a));
            text(c, textRenderer.trimToWidth(src.get(i).name().replaceFirst("(?i)\\.zip$", ""), lw - 8), x + 4, ry + 4, TXT);
            int hy = Math.max(ry, ly), hb = Math.min(ry + 16, ly + listH);
            hits.add(new Hit(x, hy, lw, hb - hy, () -> { PackMixer.selected = idx; scroll.put(Tab.CREATOR, 0f); }));
        }
        c.disableScissor();
        button(c, mx, my, x, y + h - 36, lw, 16, "Pack hinzufügen", false, () ->
                Util.getOperatingSystem().open(ContentManager.resourcePacksFolder().toFile().toURI()));
        button(c, mx, my, x, y + h - 18, lw, 16, "Neu laden", false, PackMixer::rescan);

        int rx = x + lw + 8, rw = w - lw - 8;
        PackMixer.Source cur = src.isEmpty() ? null : src.get(Math.min(PackMixer.selected, src.size() - 1));
        field(c, mx, my, rx, y, rw - 4 * 34, mixSearch, "Suchen ...");
        String[] cats = {"Item", "Block", "Mobs", "GUI"};
        String[] pre = {"textures/item/", "textures/block/", "textures/entity/", "textures/gui/"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            button(c, mx, my, rx + rw - 4 * 34 + 2 + i * 34, y, 32, 16, cats[i], mixCat == i, () -> { mixCat = idx; scroll.put(Tab.CREATOR, 0f); });
        }
        List<String> paths = new ArrayList<>();
        if (cur != null) {
            String q = mixSearch.text.trim().toLowerCase().replace(' ', '_');
            for (String p : cur.paths()) if (p.startsWith(pre[mixCat]) && (q.isEmpty() || p.toLowerCase().contains(q))) paths.add(p);
        }
        int gy = y + 21, gh = h - 21 - 32;
        final int cell = 24, gap = 3;
        int cols = Math.max(1, (rw + gap) / (cell + gap));
        int rows = (paths.size() + cols - 1) / cols;
        float max = Math.max(0, rows * (cell + gap) - gh);
        float sc = Math.min(max, Math.max(0, scroll.getOrDefault(Tab.CREATOR, 0f)));
        scroll.put(Tab.CREATOR, sc);
        if (paths.isEmpty()) text(c, cur == null ? "Kein Pack gefunden." : "Keine Texturen hier.", rx, gy + 4, DIM);
        c.enableScissor(rx, gy, rx + rw, gy + gh);
        String hover = null;
        for (int i = 0; i < paths.size() && cur != null; i++) {
            int gx = rx + (i % cols) * (cell + gap);
            int cy2 = gy + (i / cols) * (cell + gap) - (int) sc;
            if (cy2 + cell < gy || cy2 > gy + gh) continue;
            final String path = paths.get(i);
            final PackMixer.Source csrc = cur;
            boolean hv = hov(mx, my, gx, cy2, cell, cell) && my >= gy && my < gy + gh;
            if (hv) hover = path.substring(path.lastIndexOf('/') + 1).replaceFirst("\\.png$", "");
            rrect(c, gx, cy2, cell, cell, mix(CARD, CARD_H, anim("mx" + i + path, hv)));
            var tx = PackMixer.thumb(cur, path);
            if (tx != null) {
                int dw = 20, dh = Math.max(4, 20 * tx.h() / tx.w());
                if (dh > 20) { dh = 20; dw = Math.max(4, 20 * tx.w() / tx.h()); }
                int rh = tx.h() > tx.w() ? tx.w() : tx.h();
                if (tx.h() > tx.w()) { dh = 20; dw = 20; }
                tex(c, tx.id(), gx + 2 + (20 - dw) / 2, cy2 + 2 + (20 - dh) / 2, dw, dh, 0, 0, tx.w(), rh, tx.w(), tx.h());
            }
            String picked = PackMixer.picks.get(path);
            if (cur.name().equals(picked)) {
                c.drawBorder(gx, cy2, cell, cell, ACC);
                c.fill(gx + cell - 5, cy2 + 1, gx + cell - 1, cy2 + 5, OK);
            } else if (picked != null) {
                c.fill(gx + cell - 5, cy2 + 1, gx + cell - 1, cy2 + 5, 0xFFFACC15);
            }
            int hy = Math.max(cy2, gy), hb = Math.min(cy2 + cell, gy + gh);
            hits.add(new Hit(gx, hy, cell, hb - hy, () -> PackMixer.toggle(csrc, path)));
        }
        c.disableScissor();
        String info = !PackMixer.message.isEmpty() ? PackMixer.message
                : hover != null ? hover : "Klick = Textur ins Mix legen";
        int infoCol = !PackMixer.message.isEmpty() ? OK : hover != null ? TXT : DIM;
        text(c, textRenderer.trimToWidth(info, rw - 70), rx, y + h - 28, infoCol);
        String cnt = "Im Mix: " + PackMixer.picks.size();
        text(c, cnt, rx + rw - textRenderer.getWidth(cnt), y + h - 28, ACC_H);
        field(c, mx, my, rx, y + h - 18, rw - 124, PackMixer.name, "Mix-Name");
        button(c, mx, my, rx + rw - 120, y + h - 18, 40, 16, "Leeren", false, () -> { PackMixer.clear(); PackMixer.message = ""; });
        button(c, mx, my, rx + rw - 76, y + h - 18, 76, 16, PackMixer.running ? "Erzeuge ..." : "Mix erstellen", true, PackMixer::generate);
    }

    private void creatorItems(DrawContext c, int mx, int my, int x, int y, int w, int h) {
        field(c, mx, my, x, y, w - 136, itemSearch, "Suchen: totem, sword, crystal ...");
        String[] cats = {"PvP", "Items", "Blöcke"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            button(c, mx, my, x + w - 132 + i * 45, y, 43, 16, cats[i], itemCat == i, () -> { itemCat = idx; scroll.put(Tab.CREATOR, 0f); });
        }
        List<ItemCatalog.Entry> list = ItemCatalog.list(itemCat, itemSearch.text);
        int gy = y + 21, gh = h - 21 - 22;
        final int cell = 24, gap = 3;
        int cols = Math.max(1, (w + gap) / (cell + gap));
        int rows = (list.size() + cols - 1) / cols;
        float max = Math.max(0, rows * (cell + gap) - gh);
        float sc = Math.min(max, Math.max(0, scroll.getOrDefault(Tab.CREATOR, 0f)));
        scroll.put(Tab.CREATOR, sc);
        if (list.isEmpty()) text(c, "Nichts gefunden.", x, gy + 4, DIM);
        c.enableScissor(x, gy, x + w, gy + gh);
        String hover = null;
        for (int i = 0; i < list.size(); i++) {
            int gx = x + (i % cols) * (cell + gap);
            int cy2 = gy + (i / cols) * (cell + gap) - (int) sc;
            if (cy2 + cell < gy || cy2 > gy + gh) continue;
            final ItemCatalog.Entry e = list.get(i);
            boolean hv = hov(mx, my, gx, cy2, cell, cell) && my >= gy && my < gy + gh;
            if (hv) hover = e.label();
            float a = anim("it" + e.id(), hv);
            rrect(c, gx, cy2, cell, cell, mix(CARD, CARD_H, a));
            File ef = ItemCatalog.editFile(e.id());
            boolean edited = ef.exists();
            var tx = edited ? ContentManager.thumb(ef) : null;
            if (tx != null) {
                int dw = 20, dh = Math.max(4, 20 * tx.h() / tx.w());
                if (dh > 20) { dh = 20; dw = Math.max(4, 20 * tx.w() / tx.h()); }
                tex(c, tx.id(), gx + 2 + (20 - dw) / 2, cy2 + 2 + (20 - dh) / 2, dw, dh, 0, 0, tx.w(), tx.h(), tx.w(), tx.h());
            } else {
                int[] d = ItemCatalog.dim(e.id());
                int dw = 20, dh = Math.max(4, 20 * d[1] / d[0]);
                if (dh > 20) { dh = 20; dw = Math.max(4, 20 * d[0] / d[1]); }
                tex(c, e.id(), gx + 2 + (20 - dw) / 2, cy2 + 2 + (20 - dh) / 2, dw, dh, 0, 0, d[0], d[0] == d[1] || d[1] < d[0] ? d[1] : d[0], d[0], d[1]);
            }
            if (edited) c.fill(gx + cell - 5, cy2 + 1, gx + cell - 1, cy2 + 5, OK);
            int hy = Math.max(cy2, gy), hb = Math.min(cy2 + cell, gy + gh);
            hits.add(new Hit(gx, hy, cell, hb - hy, () ->
                    MinecraftClient.getInstance().setScreen(new PixelEditor(this, e.id(), e.label()))));
        }
        c.disableScissor();
        int by = y + h - 18;
        button(c, mx, my, x, by, 86, 16, "Edits-Ordner", false, () -> {
            try { java.nio.file.Files.createDirectories(ItemCatalog.editsRoot()); } catch (Exception ignored) { }
            Util.getOperatingSystem().open(ItemCatalog.editsRoot().toFile().toURI());
        });
        text(c, hover != null ? hover : "Klick auf ein Item = Editor", x + 92, by + 4, hover != null ? TXT : DIM);
        String cnt = "Bearbeitet: " + ItemCatalog.editCount();
        text(c, cnt, x + w - textRenderer.getWidth(cnt), by + 4, OK);
    }

    private void creatorColors(DrawContext c, int mx, int my, int x, int y, int w, int h) {
        if (PackCreator.previews == null) PackCreator.refresh();
        int lw = Math.min(190, w - 144);
        field(c, mx, my, x, y, lw, PackCreator.name, "Pack-Name");
        field(c, mx, my, x, y + 19, lw, PackCreator.desc, "Beschreibung");
        Runnable done = PackCreator::refresh;
        slider(c, x, y + 41, lw, "Farbton", PackCreator.hue, -180, 180, Math.round(PackCreator.hue) + "°", v -> PackCreator.hue = v, done);
        slider(c, x, y + 58, lw, "Sättigung", PackCreator.sat, 0f, 2f, Math.round(PackCreator.sat * 100) + "%", v -> PackCreator.sat = v, done);
        slider(c, x, y + 75, lw, "Helligkeit", PackCreator.bri, 0.5f, 1.5f, Math.round(PackCreator.bri * 100) + "%", v -> PackCreator.bri = v, done);
        slider(c, x, y + 92, lw, "Kontrast", PackCreator.con, 0.5f, 1.5f, Math.round(PackCreator.con * 100) + "%", v -> PackCreator.con = v, done);

        int cw = (lw - 4 * 2) / 5;
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            int cx = x + i * (cw + 2);
            boolean on = PackCreator.cats[i];
            float a = anim("cat" + i, on);
            rrect(c, cx, y + 112, cw, 14, mix(CARD, ACC, a));
            String l = PackCreator.CAT_LABELS[i];
            text(c, l, cx + (cw - textRenderer.getWidth(l)) / 2, y + 115, TXT);
            hits.add(new Hit(cx, y + 112, cw, 14, () -> PackCreator.cats[idx] = !PackCreator.cats[idx]));
        }
        button(c, mx, my, x, y + 131, lw, 18, PackCreator.running ? "Erzeuge ..." : "Pack erstellen", true, PackCreator::generate);

        int total = PackCreator.total.get();
        if (PackCreator.running && total > 0) {
            rrect(c, x, y + 153, lw, 6, CARD);
            c.fill(x + 1, y + 154, x + 1 + (int) ((lw - 2) * (PackCreator.done.get() / (float) total)), y + 158, ACC2);
        }
        String msg = textRenderer.trimToWidth(PackCreator.message, lw);
        text(c, msg, x, y + 162, PackCreator.message.startsWith("Fehler") ? BAD : OK);
        if (PackCreator.message.startsWith("Fertig")) {
            button(c, mx, my, x, y + 175, lw / 2 - 2, 16, "Pack-Ordner", false,
                    () -> Util.getOperatingSystem().open(ContentManager.resourcePacksFolder().toFile().toURI()));
            button(c, mx, my, x + lw / 2 + 2, y + 175, lw / 2 - 2, 16, "Optionen", false,
                    () -> MinecraftClient.getInstance().setScreen(new OptionsScreen(this, MinecraftClient.getInstance().options)));
        }

        int rx = x + lw + 10;
        text(c, "Live-Vorschau", rx, y + 2, DIM);
        var pv = PackCreator.previews;
        if (pv != null) {
            for (int i = 0; i < pv.length; i++) {
                int tx = rx + (i % 4) * 34, ty = y + 14 + (i / 4) * 34;
                rrect(c, tx - 1, ty - 1, 34, 34, CARD);
                if (pv[i] != null) tex(c, pv[i].id(), tx, ty, 32, 32, 0, 0, pv[i].w(), pv[i].w(), pv[i].w(), pv[i].h());
            }
        }
        text(c, "Presets", rx, y + 88, DIM);
        String[] names = {"Neon", "Pastell", "Dunkel", "Retro", "Original"};
        float[][] vals = {{0, 1.8f, 1.1f, 1.2f}, {0, 0.6f, 1.25f, 0.8f}, {0, 0.9f, 0.6f, 1.2f}, {20, 0.7f, 0.95f, 1.1f}, {0, 1, 1, 1}};
        for (int i = 0; i < names.length; i++) {
            final float[] v = vals[i];
            button(c, mx, my, rx + (i % 2) * 68, y + 100 + (i / 2) * 20, 66, 16, names[i], false,
                    () -> PackCreator.preset(v[0], v[1], v[2], v[3]));
        }
        text(c, "Eigene Texturen: PNG in", rx, y + 164, DIM);
        text(c, "assets/minecraft/textures", rx, y + 175, DIM);
    }

    // ---------- Eingabe ----------
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x(), my = click.y();
        lastMx = (int) mx;
        focus = null;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
                h.r().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (drag != null) {
            applyDrag((int) click.x());
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (drag != null) {
            drag.done.run();
            drag = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmount, double vAmount) {
        if (tab == Tab.CREATOR && mixMode && mx < px + SIDE_W + 8 + 112) {
            mixListScroll -= (float) vAmount * 14f;
            return true;
        }
        scroll.put(tab, scroll.getOrDefault(tab, 0f) - (float) vAmount * 14f);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (focus != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !focus.text.isEmpty()) {
                focus.text = focus.text.substring(0, focus.text.length() - 1);
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (focus == friendField) addFriend();
                else if (focus == skinField) copySkin();
                focus = null;
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                focus = null;
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (focus != null) {
            int cp = input.codepoint();
            if (cp >= 32 && cp != 127 && focus.text.length() < focus.max) {
                focus.text += new String(Character.toChars(cp));
            }
            return true;
        }
        return super.charTyped(input);
    }
}

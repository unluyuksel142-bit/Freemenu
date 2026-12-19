package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/** Pack-Mixer: Texturen aus mehreren Packs auswählen und zu einem neuen Pack kombinieren. */
public class PackMixer {
    public interface Source {
        String name();
        boolean builtin();
        List<String> paths();
        byte[] read(String path) throws Exception;
        byte[] readMeta(String path) throws Exception;
    }

    // ---------- Quellen ----------
    static class ZipSource implements Source {
        final File file;
        final String name;
        final Map<String, String> entries = new TreeMap<>();
        private static final Pattern P = Pattern.compile("^(?:.*/)?assets/minecraft/(textures/.+\\.png)$");

        ZipSource(File f) {
            file = f;
            name = f.getName();
            try (ZipFile z = new ZipFile(f)) {
                var en = z.entries();
                while (en.hasMoreElements()) {
                    String n = en.nextElement().getName();
                    Matcher m = P.matcher(n);
                    if (m.matches()) entries.put(m.group(1), n);
                }
            } catch (Exception ignored) {
            }
        }

        public String name() { return name; }
        public boolean builtin() { return false; }
        public List<String> paths() { return new ArrayList<>(entries.keySet()); }

        public byte[] read(String path) throws Exception {
            try (ZipFile z = new ZipFile(file)) {
                try (InputStream in = z.getInputStream(z.getEntry(entries.get(path)))) {
                    return in.readAllBytes();
                }
            }
        }

        public byte[] readMeta(String path) throws Exception {
            try (ZipFile z = new ZipFile(file)) {
                var e = z.getEntry(entries.get(path) + ".mcmeta");
                if (e == null) return null;
                try (InputStream in = z.getInputStream(e)) {
                    return in.readAllBytes();
                }
            }
        }
    }

    static class DirSource implements Source {
        final String name;
        final Path base;
        final boolean builtin;
        final List<String> list = new ArrayList<>();

        DirSource(String name, Path base, boolean builtin) {
            this.name = name;
            this.base = base;
            this.builtin = builtin;
            Path tex = base.resolve("textures");
            try (var w = Files.walk(tex)) {
                w.filter(p -> p.toString().endsWith(".png")).forEach(p ->
                        list.add(base.relativize(p).toString().replace('\\', '/')));
            } catch (Exception ignored) {
            }
            Collections.sort(list);
        }

        public String name() { return name; }
        public boolean builtin() { return builtin; }
        public List<String> paths() { return list; }
        public byte[] read(String path) throws Exception { return Files.readAllBytes(base.resolve(path)); }

        public byte[] readMeta(String path) throws Exception {
            Path m = base.resolve(path + ".mcmeta");
            return Files.exists(m) ? Files.readAllBytes(m) : null;
        }
    }

    /** Eingebaut: Vanilla-End-Crystal in einer neuen Farbe. */
    static class TintSource implements Source {
        final String name;
        final float hue;
        static final String[] PATHS = {"textures/item/end_crystal.png", "textures/entity/end_crystal/end_crystal.png"};

        TintSource(String name, float hue) {
            this.name = name;
            this.hue = hue;
        }

        public String name() { return name; }
        public boolean builtin() { return true; }
        public List<String> paths() { return Arrays.asList(PATHS); }
        public byte[] readMeta(String path) { return null; }

        public byte[] read(String path) throws Exception {
            var res = MinecraftClient.getInstance().getResourceManager().getResource(Identifier.of("minecraft", path));
            try (InputStream in = res.get().getInputStream()) {
                NativeImage img = NativeImage.read(in);
                for (int y = 0; y < img.getHeight(); y++)
                    for (int x = 0; x < img.getWidth(); x++) img.setColorArgb(x, y, tint(img.getColorArgb(x, y)));
                byte[] out = img.getBytes();
                img.close();
                return out;
            }
        }

        int tint(int argb) {
            int a = argb >>> 24;
            if (a == 0) return argb;
            int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
            float[] hsb = Color.RGBtoHSB(r, g, b, null);
            if (hsb[1] > 0.06f) {
                hsb[0] = hue;
                hsb[1] = Math.min(1f, hsb[1] * 1.15f);
                hsb[2] = Math.min(1f, hsb[2] * 1.08f);
            }
            int rgb = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]);
            return (a << 24) | (rgb & 0xFFFFFF);
        }
    }

    // ---------- Zustand ----------
    public static final Field name = new Field("FreeMenu-Mix", 24);
    public static List<Source> sources = new ArrayList<>();
    public static int selected = 0;
    public static final Map<String, String> picks = new LinkedHashMap<>(); // Pfad -> Quellenname
    public static volatile String message = "";
    public static volatile boolean running = false;
    private static boolean loaded = false;
    private static final Map<String, ContentManager.Tex> thumbs = new HashMap<>();
    private static int counter = 0;

    public static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        rescan();
        String s = Settings.get("mix", "");
        for (String line : s.split("\n")) {
            String[] p = line.split("\t");
            if (p.length == 2) picks.put(p[1], p[0]);
        }
    }

    public static void rescan() {
        List<Source> l = new ArrayList<>();
        l.add(new TintSource("★ Pink Crystals", 0.915f));
        l.add(new TintSource("★ Cyan Crystals", 0.5f));
        l.add(new DirSource("★ Meine Edits", ItemCatalog.editsRoot(), true));
        File[] files = ContentManager.resourcePacksFolder().toFile().listFiles();
        if (files != null) {
            Arrays.sort(files, Comparator.comparing(File::getName));
            for (File f : files) {
                if (f.isFile() && f.getName().toLowerCase().endsWith(".zip")) {
                    ZipSource z = new ZipSource(f);
                    if (!z.entries.isEmpty()) l.add(z);
                } else if (f.isDirectory() && f.toPath().resolve("assets/minecraft/textures").toFile().exists()) {
                    DirSource d = new DirSource(f.getName(), f.toPath().resolve("assets/minecraft"), false);
                    if (!d.list.isEmpty()) l.add(d);
                }
            }
        }
        sources = l;
        if (selected >= sources.size()) selected = 0;
        thumbs.clear();
    }

    private static void save() {
        List<String> lines = new ArrayList<>();
        for (var e : picks.entrySet()) lines.add(e.getValue() + "\t" + e.getKey());
        Settings.set("mix", lines.isEmpty() ? null : String.join("\n", lines));
    }

    public static void toggle(Source s, String path) {
        if (s.name().equals(picks.get(path))) picks.remove(path); else picks.put(path, s.name());
        save();
    }

    public static void clear() {
        picks.clear();
        save();
    }

    public static ContentManager.Tex thumb(Source s, String path) {
        String key = s.name() + "|" + path;
        if (thumbs.containsKey(key)) return thumbs.get(key);
        ContentManager.Tex t = null;
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(s.read(path)));
            Identifier id = Identifier.of("freemenu", "mix/m" + (counter++));
            t = new ContentManager.Tex(id, img.getWidth(), img.getHeight());
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "freemenu", img));
        } catch (Exception ignored) {
        }
        thumbs.put(key, t);
        return t;
    }

    public static void generate() {
        if (running) return;
        if (picks.isEmpty()) {
            message = "Wähle erst Texturen aus";
            return;
        }
        Map<String, Source> byName = new HashMap<>();
        for (Source s : sources) byName.put(s.name(), s);
        Path dir = ContentManager.resourcePacksFolder().resolve(PackCreator.sanitize(name.text));
        Map<String, String> snapshot = new LinkedHashMap<>(picks);
        running = true;
        message = "Erzeuge Mix ...";
        Thread t = new Thread(() -> {
            int ok = 0, missing = 0;
            try {
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("pack.mcmeta"),
                        "{\"pack\":{\"min_format\":[75,0],\"max_format\":[75,0],\"description\":\"Mix aus mehreren Packs (FreeMenu)\"}}");
                for (var e : snapshot.entrySet()) {
                    Source s = byName.get(e.getValue());
                    if (s == null) { missing++; continue; }
                    try {
                        Path out = dir.resolve("assets/minecraft").resolve(e.getKey());
                        Files.createDirectories(out.getParent());
                        Files.write(out, s.read(e.getKey()));
                        byte[] meta = s.readMeta(e.getKey());
                        if (meta != null) Files.write(out.resolveSibling(out.getFileName() + ".mcmeta"), meta);
                        ok++;
                    } catch (Exception ex) {
                        missing++;
                    }
                }
                message = "Fertig! " + ok + " Texturen" + (missing > 0 ? " (" + missing + " fehlen)" : "")
                        + ". Aktiviere \"" + dir.getFileName() + "\" in den Optionen";
            } catch (Exception ex) {
                message = "Fehler: " + ex.getMessage();
            } finally {
                running = false;
            }
        }, "FreeMenu-PackMixer");
        t.setDaemon(true);
        t.start();
    }
}

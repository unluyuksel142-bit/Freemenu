package de.freemenu;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Verwaltet Skins, Capes und Accessoires (config/freemenu/...). */
public class ContentManager {
    public static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("freemenu");
    public record Tex(Identifier id, int w, int h) {}

    /** Von den Mixins verwendete, fertig zusammengesetzte Texturen. */
    public static Identifier skin;
    public static Identifier cape;
    public static boolean slim = false;

    public static File skinFile;
    public static File capeFile;
    public static final Set<String> accessories = new LinkedHashSet<>();

    private static final Map<String, Tex> thumbs = new HashMap<>();
    private static int counter = 0;

    public static void init() {
        try {
            for (String s : new String[]{"skins", "capes", "accessories"}) Files.createDirectories(ROOT.resolve(s));
        } catch (Exception e) {
            e.printStackTrace();
        }
        Settings.load();
        DefaultContent.generate();
    }

    public static Path folder(String category) {
        return ROOT.resolve(category);
    }

    public static Path resourcePacksFolder() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("resourcepacks");
    }

    public static List<File> list(Path dir, String... ext) {
        File[] files = dir.toFile().listFiles();
        List<File> out = new ArrayList<>();
        if (files == null) return out;
        for (File f : files) {
            String n = f.getName().toLowerCase();
            for (String e : ext) if (n.endsWith(e)) { out.add(f); break; }
        }
        out.sort(Comparator.comparing(File::getName));
        return out;
    }

    /** Gespeicherten Zustand nach dem Start wiederherstellen. */
    public static void restore() {
        String s = Settings.get("skin", null);
        if (s != null && folder("skins").resolve(s).toFile().exists()) skinFile = folder("skins").resolve(s).toFile();
        String c = Settings.get("cape", null);
        if (c != null && folder("capes").resolve(c).toFile().exists()) capeFile = folder("capes").resolve(c).toFile();
        slim = Settings.bool("slim", false);
        for (String a : Settings.list("acc")) if (folder("accessories").resolve(a).toFile().exists()) accessories.add(a);
        rebuild();
    }

    public static void setSkin(File f) {
        skinFile = f;
        Settings.set("skin", f == null ? null : f.getName());
        rebuild();
    }

    public static void setCape(File f) {
        capeFile = f;
        Settings.set("cape", f == null ? null : f.getName());
        rebuild();
    }

    public static void setSlim(boolean s) {
        slim = s;
        Settings.set("slim", String.valueOf(s));
        rebuild();
    }

    public static void toggleAccessory(File f) {
        if (!accessories.remove(f.getName())) accessories.add(f.getName());
        Settings.setList("acc", new ArrayList<>(accessories));
        rebuild();
    }

    /** Setzt Skin + Accessoires zusammen und lädt das Cape. */
    public static void rebuild() {
        MinecraftClient mc = MinecraftClient.getInstance();
        var tm = mc.getTextureManager();
        if (skin != null) { tm.destroyTexture(skin); skin = null; }
        if (cape != null) { tm.destroyTexture(cape); cape = null; }
        try {
            if (skinFile != null || !accessories.isEmpty()) {
                NativeImage base = skinFile != null ? readFile(skinFile) : readSteve(mc);
                NativeImage out = new NativeImage(64, 64, true);
                for (int y = 0; y < Math.min(64, base.getHeight()); y++)
                    for (int x = 0; x < Math.min(64, base.getWidth()); x++) out.setColorArgb(x, y, base.getColorArgb(x, y));
                base.close();
                for (String name : accessories) {
                    File f = folder("accessories").resolve(name).toFile();
                    if (!f.exists()) continue;
                    NativeImage ov = readFile(f);
                    for (int y = 0; y < Math.min(64, ov.getHeight()); y++)
                        for (int x = 0; x < Math.min(64, ov.getWidth()); x++)
                            out.setColorArgb(x, y, blend(out.getColorArgb(x, y), ov.getColorArgb(x, y)));
                    ov.close();
                }
                Identifier id = Identifier.of("freemenu", "skin/composed" + (counter++));
                tm.registerTexture(id, new NativeImageBackedTexture(() -> "freemenu", out));
                skin = id;
            }
            if (capeFile != null) {
                NativeImage img = readFile(capeFile);
                Identifier id = Identifier.of("freemenu", "cape/c" + (counter++));
                tm.registerTexture(id, new NativeImageBackedTexture(() -> "freemenu", img));
                cape = id;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static NativeImage readFile(File f) throws Exception {
        try (InputStream in = new FileInputStream(f)) {
            return NativeImage.read(in);
        }
    }

    private static NativeImage readSteve(MinecraftClient mc) throws Exception {
        var res = mc.getResourceManager().getResource(Identifier.of("minecraft", "textures/entity/player/wide/steve.png"));
        try (InputStream in = res.get().getInputStream()) {
            return NativeImage.read(in);
        }
    }

    /** Alpha-Blending, Farben im ARGB-Format. */
    static int blend(int dst, int src) {
        int sa = src >>> 24;
        if (sa == 0) return dst;
        if (sa == 255) return src;
        int da = dst >>> 24;
        float a = sa / 255f;
        int r = (int) (((src >> 16) & 255) * a + ((dst >> 16) & 255) * (1 - a));
        int g = (int) (((src >> 8) & 255) * a + ((dst >> 8) & 255) * (1 - a));
        int b = (int) ((src & 255) * a + (dst & 255) * (1 - a));
        return (Math.max(sa, da) << 24) | (r << 16) | (g << 8) | b;
    }

    /** Vorschau-Textur für Karten im Menü (gecacht). */
    public static Tex thumb(File f) {
        String key = f.getAbsolutePath() + f.lastModified();
        Tex t = thumbs.get(key);
        if (t != null) return t;
        try {
            NativeImage img = readFile(f);
            Identifier id = Identifier.of("freemenu", "thumb/t" + (counter++));
            Tex tex = new Tex(id, img.getWidth(), img.getHeight());
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "freemenu", img));
            thumbs.put(key, tex);
            return tex;
        } catch (Exception e) {
            thumbs.put(key, null);
            return null;
        }
    }
}

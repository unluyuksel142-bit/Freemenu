package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Eigener Texture-Pack-Creator: färbt Vanilla-Texturen um und schreibt ein fertiges Pack. */
public class PackCreator {
    public static final Field name = new Field("FreeMenu-Pack", 24);
    public static final Field desc = new Field("Erstellt mit FreeMenu", 40);
    public static float hue = 0, sat = 1, bri = 1, con = 1;
    public static final String[] CAT_LABELS = {"Block", "Item", "Mobs", "GUI", "Welt"};
    public static final boolean[] cats = {true, true, false, false, false};
    private static final String[][] CAT_PATHS = {
            {"textures/block"}, {"textures/item"}, {"textures/entity"}, {"textures/gui"},
            {"textures/environment", "textures/particle"}};
    private static final String[] SAMPLES = {
            "block/stone", "block/dirt", "block/oak_planks", "block/diamond_ore",
            "block/grass_block_side", "block/sand", "block/netherrack", "item/diamond_sword"};

    public static ContentManager.Tex[] previews;
    private static int ver = 0;

    public static volatile boolean running = false;
    public static final AtomicInteger done = new AtomicInteger();
    public static final AtomicInteger total = new AtomicInteger();
    public static volatile String message = "";

    public static void reset() {
        hue = 0; sat = 1; bri = 1; con = 1;
    }

    public static void preset(float h, float s, float b, float c) {
        hue = h; sat = s; bri = b; con = c;
        refresh();
    }

    static int xform(int argb) {
        int a = argb >>> 24;
        if (a == 0) return argb;
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        float[] hsb = Color.RGBtoHSB(r, g, b, null);
        hsb[0] = (hsb[0] + hue / 360f) % 1f;
        if (hsb[0] < 0) hsb[0] += 1f;
        hsb[1] = clamp(hsb[1] * sat);
        hsb[2] = clamp(hsb[2] * bri);
        int rgb = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]);
        float rr = clamp((((rgb >> 16) & 255) / 255f - 0.5f) * con + 0.5f);
        float gg = clamp((((rgb >> 8) & 255) / 255f - 0.5f) * con + 0.5f);
        float bb = clamp(((rgb & 255) / 255f - 0.5f) * con + 0.5f);
        return (a << 24) | ((int) (rr * 255) << 16) | ((int) (gg * 255) << 8) | (int) (bb * 255);
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : Math.min(v, 1);
    }

    private static void transform(NativeImage img) {
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) img.setColorArgb(x, y, xform(img.getColorArgb(x, y)));
    }

    /** Baut die kleinen Live-Vorschauen neu auf. */
    public static void refresh() {
        MinecraftClient mc = MinecraftClient.getInstance();
        var tm = mc.getTextureManager();
        ContentManager.Tex[] next = new ContentManager.Tex[SAMPLES.length];
        for (int i = 0; i < SAMPLES.length; i++) {
            try {
                var res = mc.getResourceManager().getResource(Identifier.of("minecraft", "textures/" + SAMPLES[i] + ".png"));
                if (res.isEmpty()) continue;
                try (InputStream in = res.get().getInputStream()) {
                    NativeImage img = NativeImage.read(in);
                    transform(img);
                    Identifier id = Identifier.of("freemenu", "pack/prev" + (ver++));
                    next[i] = new ContentManager.Tex(id, img.getWidth(), img.getHeight());
                    tm.registerTexture(id, new NativeImageBackedTexture(() -> "freemenu", img));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if (previews != null) for (var t : previews) if (t != null) tm.destroyTexture(t.id());
        previews = next;
    }

    static String sanitize(String s) {
        String r = s.replaceAll("[^A-Za-z0-9_\\- ]", "").trim();
        return r.isEmpty() ? "FreeMenu-Pack" : r;
    }

    /** Erzeugt das Pack in resourcepacks/<Name>/ (läuft im Hintergrund). */
    public static void generate() {
        if (running) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        ResourceManager rm = mc.getResourceManager();
        Path dir = ContentManager.resourcePacksFolder().resolve(sanitize(name.text));
        String description = desc.text;
        List<Map.Entry<Identifier, Resource>> jobs = new ArrayList<>();
        for (int i = 0; i < cats.length; i++) {
            if (!cats[i]) continue;
            for (String path : CAT_PATHS[i]) {
                Map<Identifier, List<Resource>> found = rm.findAllResources(path,
                        id -> id.getNamespace().equals("minecraft") && id.getPath().endsWith(".png")
                                && !id.getPath().contains("/player/"));
                for (var e : found.entrySet()) {
                    if (!e.getValue().isEmpty()) jobs.add(Map.entry(e.getKey(), e.getValue().get(0)));
                }
            }
        }
        final List<Path> editFiles = new ArrayList<>();
        final Path editsRoot = ItemCatalog.editsRoot();
        try (var walk = Files.walk(editsRoot)) {
            walk.filter(p -> p.toString().endsWith(".png")).forEach(editFiles::add);
        } catch (Exception ignored) {
        }
        if (jobs.isEmpty() && editFiles.isEmpty()) {
            message = "Wähle eine Kategorie oder bearbeite Items";
            return;
        }
        running = true;
        done.set(0);
        total.set(jobs.size() + editFiles.size());
        message = "Erzeuge Pack ...";
        final float h = hue, s = sat, b = bri, c = con;
        Thread t = new Thread(() -> {
            try {
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("pack.mcmeta"),
                        "{\"pack\":{\"min_format\":[75,0],\"max_format\":[75,0],\"description\":\"" + description.replace("\"", "'") + "\"}}");
                for (var job : jobs) {
                    Identifier id = job.getKey();
                    try (InputStream in = job.getValue().getInputStream()) {
                        NativeImage img = NativeImage.read(in);
                        transform(img);
                        Path out = dir.resolve("assets/minecraft/" + id.getPath());
                        Files.createDirectories(out.getParent());
                        img.writeTo(out);
                        img.close();
                    } catch (Exception ex) {
                        // einzelne Textur überspringen
                    }
                    rm.getResource(id.withPath(id.getPath() + ".mcmeta")).ifPresent(meta -> {
                        try (InputStream mi = meta.getInputStream()) {
                            Path mp = dir.resolve("assets/minecraft/" + id.getPath() + ".mcmeta");
                            Files.copy(mi, mp, StandardCopyOption.REPLACE_EXISTING);
                        } catch (Exception ignored) {
                        }
                    });
                    done.incrementAndGet();
                }
                for (Path ep : editFiles) {
                    Path rel = editsRoot.relativize(ep);
                    Path out = dir.resolve("assets/minecraft").resolve(rel.toString());
                    Files.createDirectories(out.getParent());
                    Files.copy(ep, out, StandardCopyOption.REPLACE_EXISTING);
                    done.incrementAndGet();
                }
                var icon = rm.getResource(Identifier.of("minecraft", "textures/block/diamond_ore.png"));
                if (icon.isPresent()) {
                    try (InputStream in = icon.get().getInputStream()) {
                        NativeImage img = NativeImage.read(in);
                        transform(img);
                        img.writeTo(dir.resolve("pack.png"));
                        img.close();
                    }
                }
                message = "Fertig! Aktiviere \"" + dir.getFileName() + "\" unter Optionen > Ressourcenpakete";
            } catch (Exception ex) {
                ex.printStackTrace();
                message = "Fehler: " + ex.getMessage();
            } finally {
                running = false;
            }
        }, "FreeMenu-PackCreator");
        t.setDaemon(true);
        t.start();
    }
}

package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Listet alle Vanilla-Item- und Block-Texturen, verwaltet eigene Bearbeitungen (config/freemenu/edits). */
public class ItemCatalog {
    public record Entry(Identifier id, String label) {}

    private static List<Entry> items, blocks, pvp;
    private static final Map<Identifier, int[]> dims = new HashMap<>();
    private static final String[] PVP = {"end_crystal", "totem_of_undying", "diamond_sword", "netherite_sword",
            "iron_sword", "golden_apple", "enchanted_golden_apple", "ender_pearl", "bow", "crossbow", "diamond_axe",
            "netherite_axe", "experience_bottle", "golden_carrot", "arrow", "fire_charge", "wind_charge", "mace",
            "diamond_pickaxe", "netherite_pickaxe", "cooked_beef"};
    private static int editCount = 0;
    private static long editCountAt = 0;

    public static void load() {
        if (items != null) return;
        ResourceManager rm = MinecraftClient.getInstance().getResourceManager();
        items = scan(rm, "textures/item");
        blocks = scan(rm, "textures/block");
        pvp = new ArrayList<>();
        Identifier crystal = Identifier.of("minecraft", "textures/entity/end_crystal/end_crystal.png");
        if (rm.getResource(crystal).isPresent()) pvp.add(new Entry(crystal, "end_crystal (Welt-Modell)"));
        for (String n : PVP) {
            for (Entry e : items) {
                if (e.label().equals(n)) { pvp.add(e); break; }
            }
        }
    }

    private static List<Entry> scan(ResourceManager rm, String prefix) {
        Map<Identifier, Resource> m = rm.findResources(prefix, id -> id.getNamespace().equals("minecraft")
                && id.getPath().endsWith(".png") && !id.getPath().matches(".*_\\d\\d\\.png"));
        List<Entry> out = new ArrayList<>();
        for (Identifier id : m.keySet()) {
            String p = id.getPath();
            out.add(new Entry(id, p.substring(p.lastIndexOf('/') + 1, p.length() - 4)));
        }
        out.sort(Comparator.comparing(Entry::label));
        return out;
    }

    /** cat: 0 = PvP, 1 = Items, 2 = Blöcke. */
    public static List<Entry> list(int cat, String search) {
        load();
        List<Entry> base = cat == 0 ? pvp : cat == 1 ? items : blocks;
        String s = search == null ? "" : search.trim().toLowerCase().replace(' ', '_');
        if (s.isEmpty()) return base;
        List<Entry> out = new ArrayList<>();
        for (Entry e : base) if (e.label().toLowerCase().contains(s)) out.add(e);
        return out;
    }

    public static int[] dim(Identifier id) {
        int[] d = dims.get(id);
        if (d != null) return d;
        d = new int[]{16, 16};
        try {
            var res = MinecraftClient.getInstance().getResourceManager().getResource(id);
            if (res.isPresent()) {
                try (InputStream in = res.get().getInputStream()) {
                    NativeImage img = NativeImage.read(in);
                    d = new int[]{img.getWidth(), img.getHeight()};
                    img.close();
                }
            }
        } catch (Exception ignored) {
        }
        dims.put(id, d);
        return d;
    }

    public static Path editsRoot() {
        return ContentManager.ROOT.resolve("edits");
    }

    public static File editFile(Identifier id) {
        return editsRoot().resolve(id.getPath()).toFile();
    }

    public static int editCount() {
        long now = System.currentTimeMillis();
        if (now - editCountAt > 1500) {
            editCountAt = now;
            try (var w = Files.walk(editsRoot())) {
                editCount = (int) w.filter(p -> p.toString().endsWith(".png")).count();
            } catch (Exception e) {
                editCount = 0;
            }
        }
        return editCount;
    }
}

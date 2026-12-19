package de.freemenu;

import net.minecraft.client.texture.NativeImage;

import java.nio.file.Files;
import java.nio.file.Path;

/** Erzeugt beim ersten Start ein paar kostenlose Capes und Accessoires. */
public class DefaultContent {
    static void fr(NativeImage img, int x, int y, int w, int h, int color) {
        for (int yy = y; yy < y + h; yy++)
            for (int xx = x; xx < x + w; xx++)
                if (xx >= 0 && yy >= 0 && xx < img.getWidth() && yy < img.getHeight()) img.setColorArgb(xx, yy, color);
    }

    static int c(int r, int g, int b) {
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static void generate() {
        generateV2();
        Path marker = ContentManager.ROOT.resolve(".defaults_v1");
        if (Files.exists(marker)) return;
        try {
            Path caps = ContentManager.folder("capes");
            Path acc = ContentManager.folder("accessories");
            cape(caps.resolve("cape_violett.png"), c(124, 58, 237), c(34, 211, 238));
            cape(caps.resolve("cape_feuer.png"), c(220, 38, 38), c(250, 204, 21));
            cape(caps.resolve("cape_ozean.png"), c(14, 116, 144), c(224, 242, 254));
            // Kappe: Oberseite + obere 2 Zeilen der Seiten (Hut-Layer des Kopfes)
            NativeImage hat = new NativeImage(64, 64, true);
            fr(hat, 40, 0, 8, 8, c(220, 38, 38));
            for (int x : new int[]{32, 40, 48, 56}) fr(hat, x, 8, 8, 2, c(220, 38, 38));
            fr(hat, 40, 10, 8, 1, c(127, 29, 29));
            hat.writeTo(acc.resolve("kappe_rot.png"));
            hat.close();
            // Sonnenbrille: Gesicht, Zeilen 3-4
            NativeImage glasses = new NativeImage(64, 64, true);
            fr(glasses, 40, 11, 8, 2, c(17, 24, 39));
            fr(glasses, 43, 11, 2, 1, c(55, 65, 81));
            fr(glasses, 32, 11, 8, 1, c(17, 24, 39));
            fr(glasses, 48, 11, 8, 1, c(17, 24, 39));
            glasses.writeTo(acc.resolve("sonnenbrille.png"));
            glasses.close();
            // Krone: Goldrand oben
            NativeImage crown = new NativeImage(64, 64, true);
            for (int x : new int[]{32, 40, 48, 56}) fr(crown, x, 8, 8, 1, c(250, 204, 21));
            fr(crown, 40, 0, 8, 8, c(250, 204, 21));
            fr(crown, 42, 2, 4, 4, c(124, 58, 237));
            crown.writeTo(acc.resolve("krone_gold.png"));
            crown.close();
            Files.writeString(marker, "ok");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    private static void generateV2() {
        Path marker = ContentManager.ROOT.resolve(".defaults_v2");
        if (Files.exists(marker)) return;
        try {
            Path acc = ContentManager.folder("accessories");
            int gray = c(120, 120, 140), pink = c(244, 114, 182), dark = c(24, 24, 36), red = c(220, 38, 38);
            NativeImage ears = new NativeImage(64, 64, true);
            fr(ears, 40, 0, 2, 2, gray); fr(ears, 46, 0, 2, 2, gray);
            fr(ears, 40, 8, 2, 1, gray); fr(ears, 46, 8, 2, 1, gray);
            fr(ears, 56, 8, 2, 1, gray); fr(ears, 62, 8, 2, 1, gray);
            fr(ears, 41, 1, 1, 1, pink); fr(ears, 46, 1, 1, 1, pink);
            save(ears, acc.resolve("katzenohren.png"));
            NativeImage band = new NativeImage(64, 64, true);
            for (int x : new int[]{32, 40, 48, 56}) { fr(band, x, 10, 8, 1, c(250, 250, 250)); fr(band, x, 11, 8, 1, red); }
            save(band, acc.resolve("stirnband.png"));
            NativeImage hp = new NativeImage(64, 64, true);
            fr(hp, 40, 3, 8, 2, dark);
            fr(hp, 34, 10, 4, 4, dark); fr(hp, 50, 10, 4, 4, dark);
            fr(hp, 35, 11, 2, 2, c(139, 92, 246)); fr(hp, 51, 11, 2, 2, c(139, 92, 246));
            save(hp, acc.resolve("kopfhoerer.png"));
            NativeImage scarf = new NativeImage(64, 64, true);
            for (int[] f : new int[][]{{20, 8}, {32, 8}, {16, 4}, {28, 4}}) {
                fr(scarf, f[0], 36, f[1], 1, red);
                fr(scarf, f[0], 37, f[1], 1, c(127, 29, 29));
            }
            save(scarf, acc.resolve("schal.png"));
            NativeImage bag = new NativeImage(64, 64, true);
            fr(bag, 33, 37, 6, 8, c(120, 72, 24)); fr(bag, 33, 37, 6, 1, c(80, 48, 16));
            fr(bag, 35, 40, 2, 2, c(250, 204, 21));
            fr(bag, 21, 36, 1, 6, c(120, 72, 24)); fr(bag, 26, 36, 1, 6, c(120, 72, 24));
            save(bag, acc.resolve("rucksack.png"));
            NativeImage gloves = new NativeImage(64, 64, true);
            for (int x : new int[]{40, 44, 48, 52}) fr(gloves, x, 45, 4, 3, c(245, 245, 245));
            for (int x : new int[]{48, 52, 56, 60}) fr(gloves, x, 61, 4, 3, c(245, 245, 245));
            save(gloves, acc.resolve("handschuhe.png"));
            NativeImage bandana = new NativeImage(64, 64, true);
            fr(bandana, 40, 13, 8, 3, c(30, 64, 175));
            for (int x : new int[]{32, 48, 56}) fr(bandana, x, 14, 8, 2, c(30, 64, 175));
            fr(bandana, 43, 14, 2, 1, c(250, 250, 250));
            save(bandana, acc.resolve("bandana.png"));
            Files.writeString(marker, "ok");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void save(NativeImage img, Path p) throws Exception {
        img.writeTo(p);
        img.close();
    }

    private static void cape(Path p, int main, int accent) throws Exception {
        NativeImage img = new NativeImage(64, 32, true);
        fr(img, 0, 0, 22, 17, main);
        fr(img, 1, 1, 10, 16, main);
        fr(img, 1, 1, 10, 1, accent);
        fr(img, 1, 16, 10, 1, accent);
        fr(img, 1, 1, 1, 16, accent);
        fr(img, 10, 1, 1, 16, accent);
        fr(img, 4, 6, 4, 4, accent);
        fr(img, 11, 1, 10, 16, main);
        fr(img, 0, 0, 22, 1, accent);
        img.writeTo(p);
        img.close();
    }
}

package de.freemenu;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/** Speichert alle Einstellungen in config/freemenu/settings.properties. */
public class Settings {
    private static final Properties P = new Properties();

    private static Path file() {
        return ContentManager.ROOT.resolve("settings.properties");
    }

    public static void load() {
        try (var in = Files.newInputStream(file())) {
            P.load(in);
        } catch (Exception ignored) {
        }
    }

    public static void save() {
        try (var out = Files.newOutputStream(file())) {
            P.store(out, "FreeMenu");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static String get(String k, String d) {
        return P.getProperty(k, d);
    }

    public static void set(String k, String v) {
        if (v == null) P.remove(k); else P.setProperty(k, v);
        save();
    }

    public static boolean bool(String k, boolean d) {
        return Boolean.parseBoolean(get(k, String.valueOf(d)));
    }

    public static List<String> list(String k) {
        String s = get(k, "");
        return s.isBlank() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split(",")));
    }

    public static void setList(String k, List<String> l) {
        set(k, l.isEmpty() ? null : String.join(",", l));
    }
}

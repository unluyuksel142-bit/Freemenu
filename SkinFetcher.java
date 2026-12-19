package de.freemenu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.function.Consumer;

/** Kopiert den Skin eines Spielers über die öffentliche Mojang-API. */
public class SkinFetcher {
    public static void copy(String name, Consumer<String> msg) {
        Thread t = new Thread(() -> {
            try {
                HttpClient c = HttpClient.newHttpClient();
                JsonObject o = JsonParser.parseString(getString(c, "https://api.mojang.com/users/profiles/minecraft/" + name)).getAsJsonObject();
                String id = o.get("id").getAsString();
                String real = o.get("name").getAsString();
                JsonObject prof = JsonParser.parseString(getString(c, "https://sessionserver.mojang.com/session/minecraft/profile/" + id)).getAsJsonObject();
                JsonArray props = prof.getAsJsonArray("properties");
                String url = null;
                boolean slim = false;
                for (JsonElement el : props) {
                    JsonObject p = el.getAsJsonObject();
                    if (!"textures".equals(p.get("name").getAsString())) continue;
                    String json = new String(Base64.getDecoder().decode(p.get("value").getAsString()), StandardCharsets.UTF_8);
                    JsonObject skin = JsonParser.parseString(json).getAsJsonObject()
                            .getAsJsonObject("textures").getAsJsonObject("SKIN");
                    url = skin.get("url").getAsString();
                    slim = skin.has("metadata") && skin.getAsJsonObject("metadata").has("model")
                            && "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
                }
                if (url == null) throw new RuntimeException("kein Skin");
                HttpResponse<byte[]> r = c.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofByteArray());
                if (r.statusCode() != 200) throw new RuntimeException("HTTP " + r.statusCode());
                Path file = ContentManager.folder("skins").resolve(real + ".png");
                Files.write(file, r.body());
                final boolean sl = slim;
                MinecraftClient.getInstance().execute(() -> {
                    ContentManager.setSlim(sl);
                    ContentManager.setSkin(file.toFile());
                    msg.accept("Skin von " + real + " kopiert");
                });
            } catch (Exception e) {
                MinecraftClient.getInstance().execute(() -> msg.accept("Spieler nicht gefunden / Fehler"));
            }
        }, "FreeMenu-SkinFetcher");
        t.setDaemon(true);
        t.start();
    }

    private static String getString(HttpClient c, String url) throws Exception {
        HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new RuntimeException("HTTP " + r.statusCode());
        return r.body();
    }
}

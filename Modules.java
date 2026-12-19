package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.ParticlesMode;

/** Mods/Module: FPS-Anzeige, Max-Helligkeit, Zoom, FPS-Boost. */
public class Modules {
    public static KeyBinding zoomKey;
    public static float zoomCurrent = 1f;
    public static final float ZOOM_FACTOR = 4f;

    public static boolean fpsHud() { return Settings.bool("fps", false); }
    public static boolean bright() { return Settings.bool("bright", false); }
    public static boolean zoomOn() { return Settings.bool("zoom", true); }

    public static void setBright(boolean on) {
        var opt = MinecraftClient.getInstance().options.getGamma();
        if (on) {
            Settings.set("gammaPrev", String.valueOf(opt.getValue()));
            opt.setValue(1.0);
        } else {
            try {
                opt.setValue(Double.parseDouble(Settings.get("gammaPrev", "0.5")));
            } catch (Exception e) {
                opt.setValue(0.5);
            }
        }
        Settings.set("bright", String.valueOf(on));
        MinecraftClient.getInstance().options.write();
    }

    public static void tick() {
        float target = (zoomOn() && zoomKey != null && zoomKey.isPressed()) ? ZOOM_FACTOR : 1f;
        zoomCurrent += (target - zoomCurrent) * 0.35f;
        if (Math.abs(target - zoomCurrent) < 0.01f) zoomCurrent = target;
    }

    /** Setzt sinnvolle Performance-Einstellungen. */
    public static void applyFpsBoost() {
        MinecraftClient mc = MinecraftClient.getInstance();
        var o = mc.options;
        o.getViewDistance().setValue(8);
        o.getSimulationDistance().setValue(6);
        o.getGraphicsMode().setValue(GraphicsMode.FAST);
        o.getParticles().setValue(ParticlesMode.MINIMAL);
        o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getEntityDistanceScaling().setValue(0.75);
        o.getBiomeBlendRadius().setValue(1);
        o.write();
    }
}

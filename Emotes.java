package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Hand;

/** Kostenlose Basis-Emotes (clientseitig, in der Beta nur für dich sichtbar). */
public class Emotes {
    public enum Emote {
        WAVE("Winken"), SPIN("Drehung"), DANCE("Tanzen"), HOP("Hüpfen"), NO("Kopfschütteln");
        public final String label;
        Emote(String l) { label = l; }
    }

    private static Emote active;
    private static int ticks;
    private static float startYaw;

    public static void play(Emote e) {
        active = e;
        ticks = 0;
        var p = MinecraftClient.getInstance().player;
        if (p != null) startYaw = p.getYaw();
    }

    public static void stop() {
        active = null;
        var p = MinecraftClient.getInstance().player;
        if (p != null) p.setSneaking(false);
    }

    public static void tick(MinecraftClient client) {
        var p = client.player;
        if (active == null || p == null) return;
        ticks++;
        switch (active) {
            case WAVE -> {
                if (ticks % 6 == 1) p.swingHand(Hand.MAIN_HAND);
                if (ticks > 60) stop();
            }
            case SPIN -> {
                p.setYaw(p.getYaw() + 18f);
                if (ticks > 20) stop();
            }
            case DANCE -> {
                p.setSneaking(ticks % 10 < 5);
                if (ticks % 8 == 1) p.swingHand(ticks % 16 < 8 ? Hand.MAIN_HAND : Hand.OFF_HAND);
                if (ticks > 100) stop();
            }
            case HOP -> {
                if (ticks % 12 == 1 && p.isOnGround()) {
                    var v = p.getVelocity();
                    p.setVelocity(v.x, 0.42, v.z);
                }
                if (ticks > 60) stop();
            }
            case NO -> {
                p.setYaw(startYaw + (float) Math.sin(ticks * 0.9) * 35f);
                if (ticks > 40) { p.setYaw(startYaw); stop(); }
            }
        }
    }
}

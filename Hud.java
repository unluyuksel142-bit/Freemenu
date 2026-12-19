package de.freemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

/** HUD-Module: FPS, Koordinaten, Ping, Tasten-Anzeige. */
public class Hud {
    private static void chip(DrawContext ctx, MinecraftClient mc, int x, int y, String s) {
        int w = mc.textRenderer.getWidth(s);
        ctx.fill(x, y, x + w + 8, y + 12, 0x90101218);
        ctx.fill(x, y, x + 2, y + 12, 0xFF8B5CF6);
        ctx.drawText(mc.textRenderer, s, x + 6, y + 2, 0xFFF1F3F9, false);
    }

    private static void key(DrawContext ctx, MinecraftClient mc, int x, int y, String label, boolean on) {
        ctx.fill(x, y, x + 16, y + 16, on ? 0xE08B5CF6 : 0x90101218);
        ctx.drawText(mc.textRenderer, label, x + 8 - mc.textRenderer.getWidth(label) / 2, y + 4, 0xFFF1F3F9, false);
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        int y = 4;
        if (Settings.bool("fps", false)) { chip(ctx, mc, 4, y, mc.getCurrentFps() + " FPS"); y += 15; }
        if (Settings.bool("ping", false) && mc.getNetworkHandler() != null) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (e != null) { chip(ctx, mc, 4, y, e.getLatency() + " ms"); y += 15; }
        }
        if (Settings.bool("coords", false)) {
            chip(ctx, mc, 4, y, "XYZ " + (int) Math.floor(mc.player.getX()) + " " + (int) Math.floor(mc.player.getY())
                    + " " + (int) Math.floor(mc.player.getZ()));
        }
        if (Settings.bool("keys", false)) {
            int bx = 8, by = ctx.getScaledWindowHeight() - 56;
            key(ctx, mc, bx + 18, by, "W", mc.options.forwardKey.isPressed());
            key(ctx, mc, bx, by + 18, "A", mc.options.leftKey.isPressed());
            key(ctx, mc, bx + 18, by + 18, "S", mc.options.backKey.isPressed());
            key(ctx, mc, bx + 36, by + 18, "D", mc.options.rightKey.isPressed());
        }
    }
}

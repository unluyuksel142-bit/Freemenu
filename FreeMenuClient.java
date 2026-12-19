package de.freemenu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class FreeMenuClient implements ClientModInitializer {
    private static KeyBinding openKey;
    private static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(Identifier.of("freemenu", "main"));

    @Override
    public void onInitializeClient() {
        ContentManager.init();
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.freemenu.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY));
        Modules.zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.freemenu.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY));

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> ContentManager.restore());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new FreeScreen());
            }
            Emotes.tick(client);
            Modules.tick();
            if (client.player != null && Settings.bool("sprint", false) && client.options.forwardKey.isPressed()) {
                client.options.sprintKey.setPressed(true);
            }
        });

        HudElementRegistry.addLast(Identifier.of("freemenu", "hud"), (ctx, tickCounter) -> Hud.render(ctx));
    }
}

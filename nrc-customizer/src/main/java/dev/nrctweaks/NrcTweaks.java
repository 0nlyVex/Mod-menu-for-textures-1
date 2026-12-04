package dev.nrctweaks;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NrcTweaks implements ClientModInitializer {
    public static final String MOD_ID = "nrctweaks";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static KeyMapping OPEN_KEY;

    @Override
    public void onInitializeClient() {
        // Appears in Options > Controls > Key Binds under "NRC Customizer"; default RIGHT SHIFT, freely rebindable.
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        OPEN_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nrctweaks.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (OPEN_KEY.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new CustomizerScreen());
            }
        });

        // Re-apply saved item choices once the game is up (restores the generated pack after a restart).
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            if (!Config.get().itemPacks.isEmpty()) PackApplier.apply();
        });
    }
}

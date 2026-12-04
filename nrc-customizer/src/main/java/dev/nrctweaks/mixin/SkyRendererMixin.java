package dev.nrctweaks.mixin;

import dev.nrctweaks.Skybox;
import dev.nrctweaks.SkyboxRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NOTE (unverified against the 1.21.11 sources, see README): replaces the vanilla sky disc with the cube sky
 * when an anime sky is enabled. If the signature of SkyRenderer#renderSkyDisc differs in 1.21.11, this mixin is
 * skipped (config is "required": false) and the game still starts - only the sky stays vanilla.
 */
@Mixin(SkyRenderer.class)
public class SkyRendererMixin {
    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true, require = 0)
    private void nrctweaks$skybox(float r, float g, float b, CallbackInfo ci) {
        Skybox sky = Skybox.active();
        if (sky != null && SkyboxRenderer.draw(sky)) ci.cancel();
    }
}

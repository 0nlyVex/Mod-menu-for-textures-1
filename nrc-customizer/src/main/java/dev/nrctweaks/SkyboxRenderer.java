package dev.nrctweaks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Matrix4f;

public final class SkyboxRenderer {
    private static final float D = 100f;
    private static final float[][] FACES = {
            {0, 0, -1, 1, 0, 0, 0, 1, 0},
            {0, 0, 1, -1, 0, 0, 0, 1, 0},
            {1, 0, 0, 0, 0, 1, 0, 1, 0},
            {-1, 0, 0, 0, 0, -1, 0, 1, 0},
            {0, 1, 0, 1, 0, 0, 0, 0, -1},
            {0, -1, 0, 1, 0, 0, 0, 0, 1},
    };

    public static boolean draw(Skybox sky) {
        try {
            Minecraft mc = Minecraft.getInstance();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            PoseStack stack = new PoseStack();
            Matrix4f m = stack.last().pose();
            for (int i = 0; i < 6; i++) {
                float[] f = FACES[i];
                VertexConsumer vc = buffers.getBuffer(RenderTypes.celestial(sky.face(Skybox.FACES[i])));
                corner(vc, m, f, -1, 1, 0, 0);
                corner(vc, m, f, 1, 1, 1, 0);
                corner(vc, m, f, 1, -1, 1, 1);
                corner(vc, m, f, -1, -1, 0, 1);
                buffers.endBatch();
            }
            return true;
        } catch (Throwable t) {
            NrcTweaks.LOGGER.error("Skybox rendering failed, falling back to vanilla sky", t);
            Config.get().skyEnabled = false;
            return false;
        }
    }

    private static void corner(VertexConsumer vc, Matrix4f m, float[] f, float a, float b, float u, float v) {
        float x = (f[0] + a * f[3] + b * f[6]) * D;
        float y = (f[1] + a * f[4] + b * f[7]) * D;
        float z = (f[2] + a * f[5] + b * f[8]) * D;
        vc.addVertex(m, x, y, z).setUv(u, v).setColor(1f, 1f, 1f, 1f);
    }
}

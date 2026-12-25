package za.co.neroland.neroevents.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.texture.OverlayTexture;

/** Textured quads for the block-entity renderers that draw their geometry by hand. */
public final class FxQuads {

    private FxQuads() {
    }

    /** One quad emitted both ways (visible from either side through any cull state). */
    public static void quad(VertexConsumer c, PoseStack.Pose pose, int light, int argb, float nx, float ny, float nz,
            float ax, float ay, float az, float au, float av, float bx, float by, float bz, float bu, float bv,
            float cx, float cy, float cz, float cu, float cv, float dx, float dy, float dz, float du, float dv) {
        vertex(c, pose, light, argb, ax, ay, az, au, av, nx, ny, nz);
        vertex(c, pose, light, argb, bx, by, bz, bu, bv, nx, ny, nz);
        vertex(c, pose, light, argb, cx, cy, cz, cu, cv, nx, ny, nz);
        vertex(c, pose, light, argb, dx, dy, dz, du, dv, nx, ny, nz);
        vertex(c, pose, light, argb, dx, dy, dz, du, dv, -nx, -ny, -nz);
        vertex(c, pose, light, argb, cx, cy, cz, cu, cv, -nx, -ny, -nz);
        vertex(c, pose, light, argb, bx, by, bz, bu, bv, -nx, -ny, -nz);
        vertex(c, pose, light, argb, ax, ay, az, au, av, -nx, -ny, -nz);
    }

    private static void vertex(VertexConsumer c, PoseStack.Pose pose, int light, int argb, float x, float y, float z,
            float u, float v, float nx, float ny, float nz) {
        //? if >=1.21 {
        c.addVertex(pose, x, y, z)
                .setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
        //?} else {
        /*c.vertex(pose.pose(), x, y, z)
                .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(pose, nx, ny, nz)
                .endVertex();
        *///?}
    }
}

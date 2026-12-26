package za.co.neroland.neroevents.holdout.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.client.fx.FxQuads;
import za.co.neroland.neroevents.client.fx.RenderBudget;
import za.co.neroland.neroevents.holdout.DistressBeaconBlock;
import za.co.neroland.neroevents.holdout.DistressBeaconBlockEntity;

/**
 * Draws the Distress Beacon's dish above its block model and, on an active one, the health ring that faces the
 * viewer (geometry per {@code tools/entity-geometry.md}, "distress_beacon BER"). The dish of an active beacon
 * turns, and it stutters once the beacon is badly damaged; a decoration's stands still. Drawn within 64 blocks.
 */
public class DistressBeaconRenderer
        implements BlockEntityRenderer<DistressBeaconBlockEntity, DistressBeaconRenderer.State> {

    private static final Identifier DISH = texture("distress_beacon_dish");
    private static final Identifier COLLAR = texture("distress_beacon_collar");
    private static final Identifier GAUGE = texture("distress_beacon_gauge");

    private static final int FULL_BRIGHT = 0x00F000F0;
    private static final double DISTANCE = 64.0D;
    private static final int WHITE = 0xFFFFFFFF;
    /** Segments of the health ring. */
    static final int SEGMENTS = 20;
    private static final float DISH_TILT = (float) Math.toRadians(35.0D);

    /** Everything read from the block entity and the clock; nothing is read at submit time. */
    public static class State extends BlockEntityRenderState {
        boolean visible;
        boolean active;
        int light = FULL_BRIGHT;
        float dishYaw;
        float gaugeYaw;
        int lit;
        int gaugeColour;
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, "textures/block/" + name + ".png");
    }

    /** Lit segments for this much health; one stays lit while any health is left. */
    static int litSegments(int percent) {
        return percent <= 0 ? 0 : Math.max(1, Math.min(SEGMENTS, Math.round(percent * SEGMENTS / 100.0F)));
    }

    /** Teal while healthy, amber from half, red from a quarter. */
    static int gaugeColour(int percent) {
        return percent > 50 ? 0xFF35E0D0 : percent > 25 ? 0xFFFFB347 : 0xFFFF5A3C;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public int getViewDistance() {
        return (int) DISTANCE;
    }

    /** NeoForge-only frustum hook (inert elsewhere): the dish and the ring above it. */
    public AABB getRenderBoundingBox(DistressBeaconBlockEntity beacon) {
        return new AABB(beacon.getBlockPos()).inflate(0.5D, 0.0D, 0.5D).expandTowards(0.0D, 2.0D, 0.0D);
    }

    @Override
    public boolean shouldRender(DistressBeaconBlockEntity beacon, Vec3 cameraPos) {
        boolean show = Vec3.atCenterOf(beacon.getBlockPos()).closerThan(cameraPos, DISTANCE);
        if (!show) {
            RenderBudget.culled();
        }
        return show;
    }

    @Override
    public void extractRenderState(DistressBeaconBlockEntity beacon, State state, float partialTick, Vec3 cameraPos,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(beacon, state, partialTick, cameraPos, breakProgress);
        Level level = beacon.getLevel();
        BlockPos pos = beacon.getBlockPos();
        state.visible = level != null && Vec3.atCenterOf(pos).closerThan(cameraPos, DISTANCE);
        if (level == null || !state.visible) {
            return;
        }
        RenderBudget.frame(level.getGameTime(), partialTick);
        RenderBudget.drawn(RenderBudget.Kind.WAR_BEACON);
        state.light = state.lightCoords == 0 ? FULL_BRIGHT : state.lightCoords;
        state.active = beacon.active();
        float time = (level.getGameTime() % 7200L) + partialTick;
        int damage = beacon.getBlockState().getValue(DistressBeaconBlock.DAMAGE);
        float stutter = damage == DistressBeaconBlock.MAX_DAMAGE ? 14.0F * (float) Math.sin(time * 0.9F) : 0.0F;
        state.dishYaw = state.active ? time * 3.0F + stutter : 45.0F;
        state.gaugeYaw = (float) Math.atan2(cameraPos.x - (pos.getX() + 0.5D), cameraPos.z - (pos.getZ() + 0.5D));
        state.lit = litSegments(beacon.healthPercent());
        state.gaugeColour = gaugeColour(beacon.healthPercent());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.visible) {
            return;
        }
        int light = state.light;
        float yaw = (float) Math.toRadians(state.dishYaw);
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(COLLAR),
                (pose, c) -> yoke(c, pose, light, yaw));
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutout(DISH),
                (pose, c) -> dish(c, pose, light, state.active ? FULL_BRIGHT : light, yaw));
        if (state.active) {
            int lit = state.lit;
            int colour = state.gaugeColour;
            float facing = state.gaugeYaw;
            collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(GAUGE),
                    (pose, c) -> gauge(c, pose, facing, lit, colour));
        }
    }

    /** The upright post that carries the dish: 3 x 6 x 3 texels, turning with it. */
    private static void yoke(VertexConsumer c, PoseStack.Pose pose, int light, float yaw) {
        float r = 1.5F / 16.0F;
        for (int side = 0; side < 4; side++) {
            float a = yaw + side * (float) (Math.PI / 2.0D);
            float nx = (float) Math.sin(a);
            float nz = (float) Math.cos(a);
            float cx = 0.5F + nx * r;
            float cz = 0.5F + nz * r;
            float tx = nz * r;
            float tz = -nx * r;
            FxQuads.quad(c, pose, light, WHITE, nx, 0, nz,
                    cx - tx, 1.0F, cz - tz, 13 / 16F, 1.0F,
                    cx + tx, 1.0F, cz + tz, 1.0F, 1.0F,
                    cx + tx, 1.375F, cz + tz, 1.0F, 10 / 16F,
                    cx - tx, 1.375F, cz - tz, 13 / 16F, 10 / 16F);
        }
    }

    /** A hollow eight-sided dish, tilted up, with its feed horn in front. */
    private static void dish(VertexConsumer c, PoseStack.Pose pose, int light, int hornLight, float yaw) {
        float radius = 6.5F / 16.0F;
        float depth = 2.0F / 16.0F;
        float[] a = new float[3];
        float[] b = new float[3];
        float[] mid = new float[3];
        point(mid, 0, 0, 0, yaw);
        for (int i = 0; i < 8; i++) {
            double t0 = Math.toRadians(i * 45.0D);
            double t1 = Math.toRadians((i + 1) * 45.0D);
            float x0 = (float) Math.cos(t0);
            float y0 = (float) Math.sin(t0);
            float x1 = (float) Math.cos(t1);
            float y1 = (float) Math.sin(t1);
            point(a, x0 * radius, y0 * radius, depth, yaw);
            point(b, x1 * radius, y1 * radius, depth, yaw);
            float u0 = 0.5F + x0 * 0.48F;
            float v0 = 0.5F - y0 * 0.48F;
            float u1 = 0.5F + x1 * 0.48F;
            float v1 = 0.5F - y1 * 0.48F;
            FxQuads.quad(c, pose, light, WHITE, (float) Math.sin(yaw), 0.5F, (float) Math.cos(yaw),
                    mid[0], mid[1], mid[2], 0.5F, 0.5F, a[0], a[1], a[2], u0, v0, b[0], b[1], b[2], u1, v1,
                    mid[0], mid[1], mid[2], 0.5F, 0.5F);
        }
        // The horn: two crossed strips that end in the lit tip, sampled from the dish's hub.
        float w = 0.75F / 16.0F;
        for (int k = 0; k < 2; k++) {
            float sx = k == 0 ? w : 0.0F;
            float sy = k == 0 ? 0.0F : w;
            float[] p = new float[3];
            float[] q = new float[3];
            point(a, -sx, -sy, 0, yaw);
            point(b, sx, sy, 0, yaw);
            point(p, sx, sy, 5.0F / 16.0F, yaw);
            point(q, -sx, -sy, 5.0F / 16.0F, yaw);
            FxQuads.quad(c, pose, hornLight, WHITE, 0, 1, 0, a[0], a[1], a[2], 7 / 16F, 8 / 16F, b[0], b[1], b[2],
                    9 / 16F, 8 / 16F, p[0], p[1], p[2], 9 / 16F, 7 / 16F, q[0], q[1], q[2], 7 / 16F, 7 / 16F);
        }
    }

    /** A point on the dish ({@code z} out of its face) in block space. */
    private static void point(float[] out, float x, float y, float z, float yaw) {
        float up = y * (float) Math.cos(DISH_TILT) + z * (float) Math.sin(DISH_TILT);
        float forward = z * (float) Math.cos(DISH_TILT) - y * (float) Math.sin(DISH_TILT);
        float sin = (float) Math.sin(yaw);
        float cos = (float) Math.cos(yaw);
        out[0] = 0.5F + x * cos + forward * sin;
        out[1] = 1.4375F + up;
        out[2] = 0.5F - x * sin + forward * cos;
    }

    /** The health ring around the dish, upright and turned to the viewer; it empties clockwise from the top. */
    private static void gauge(VertexConsumer c, PoseStack.Pose pose, float facing, int lit, int colour) {
        float inner = 11.0F / 16.0F;
        float outer = 12.75F / 16.0F;
        float cos = (float) Math.cos(facing);
        float sin = (float) Math.sin(facing);
        float gap = 2.0F;
        for (int i = 0; i < SEGMENTS; i++) {
            double t0 = Math.toRadians(i * 360.0D / SEGMENTS + gap);
            double t1 = Math.toRadians((i + 1) * 360.0D / SEGMENTS - gap);
            float x0 = (float) Math.sin(t0);
            float y0 = (float) Math.cos(t0);
            float x1 = (float) Math.sin(t1);
            float y1 = (float) Math.cos(t1);
            int argb = i < lit ? colour : 0x90202830;
            FxQuads.quad(c, pose, FULL_BRIGHT, argb, sin, 0, cos,
                    0.5F + x0 * inner * cos, 1.5F + y0 * inner, 0.5F - x0 * inner * sin, 0.0F, 1.0F,
                    0.5F + x1 * inner * cos, 1.5F + y1 * inner, 0.5F - x1 * inner * sin, 1.0F, 1.0F,
                    0.5F + x1 * outer * cos, 1.5F + y1 * outer, 0.5F - x1 * outer * sin, 1.0F, 0.0F,
                    0.5F + x0 * outer * cos, 1.5F + y0 * outer, 0.5F - x0 * outer * sin, 0.0F, 0.0F);
        }
    }
}

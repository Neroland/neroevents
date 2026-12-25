package za.co.neroland.neroevents.payload.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import za.co.neroland.neroevents.scavenger.ScavengerEntity;
import za.co.neroland.neroevents.scavenger.ScavengerRole;

/**
 * The scavenger: one hunched body in a sealed suit, and a set of gear per role that is shown or hidden (geometry in
 * {@code tools/entity-geometry.md}). A Scout wears a hood, an antenna and a hooked blade; a Cutter a welding mask,
 * two fuel tanks and a torch whose flame burns while it works; a Hauler hull plates, a crate on its back and a
 * maul. Visors and flames are a full-bright second pass.
 */
public class ScavengerRenderer extends EntityRenderer<ScavengerEntity, ScavengerRenderer.State> {

    private static final Identifier[] TEXTURES = textures("");
    private static final Identifier[] GLOWS = textures("_glow");
    /** Red wash while hurt or dying. */
    private static final int HURT_TINT = 0xFFFF8A80;

    private static Identifier[] textures(String suffix) {
        ScavengerRole[] roles = ScavengerRole.values();
        Identifier[] out = new Identifier[roles.length];
        for (ScavengerRole role : roles) {
            out[role.ordinal()] = PayloadRender.entityTexture("scavenger_" + role.key() + suffix);
        }
        return out;
    }

    /** What the scavenger needs per frame. */
    public static class State extends EntityRenderState {
        ScavengerRole role = ScavengerRole.SCOUT;
        float age;
        float bodyYaw;
        float headYaw;
        float headPitch;
        float walkPos;
        float walkSpeed;
        float swing;
        float death;
        boolean working;
        boolean hurt;
    }

    /** The body every role shares, and the three sets of gear. */
    static final class Model extends EntityModel<State> {
        private final ModelPart head;
        private final ModelPart body;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;
        private final ModelPart antenna;
        private final ModelPart flame;
        /** By role ordinal: the parts only that role wears. */
        private final ModelPart[][] gear;

        Model(ModelPart root) {
            super(root);
            this.head = root.getChild("head");
            this.body = root.getChild("body");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
            ModelPart torch = rightArm.getChild("torch");
            this.antenna = head.getChild("antenna");
            this.flame = torch.getChild("flame");
            this.gear = new ModelPart[][] {
                    {head.getChild("hood"), antenna, body.getChild("satchel"), rightArm.getChild("hook")},
                    {head.getChild("mask"), body.getChild("tank_right"), body.getChild("tank_left"), torch,
                            leftArm.getChild("pauldron")},
                    {head.getChild("brow"), body.getChild("chest_plate"), body.getChild("crate"),
                            rightArm.getChild("plate_right"), leftArm.getChild("plate_left"),
                            rightArm.getChild("maul")},
            };
        }

        private static CubeListBuilder box(int u, int v, float x, float y, float z, float w, float h, float d) {
            return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
        }

        static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition head = root.addOrReplaceChild("head",
                    box(0, 0, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.offset(0.0F, 0.5F, -1.5F));
            head.addOrReplaceChild("respirator", box(32, 0, -2.0F, -3.0F, -6.0F, 4.0F, 3.0F, 2.0F), PartPose.ZERO);
            PartDefinition body = root.addOrReplaceChild("body",
                    box(0, 16, -4.0F, -11.0F, -2.5F, 8.0F, 11.0F, 5.0F), PartPose.offset(0.0F, 11.0F, 1.0F));
            body.addOrReplaceChild("belt", box(32, 32, -5.0F, -2.0F, -3.0F, 10.0F, 3.0F, 6.0F), PartPose.ZERO);
            PartDefinition rightArm = root.addOrReplaceChild("right_arm",
                    box(26, 16, -3.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F), PartPose.offset(-4.0F, 2.0F, -0.5F));
            PartDefinition leftArm = root.addOrReplaceChild("left_arm",
                    box(40, 16, 0.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F), PartPose.offset(4.0F, 2.0F, -0.5F));
            root.addOrReplaceChild("right_leg", box(0, 32, -2.0F, 0.0F, -2.0F, 4.0F, 13.0F, 4.0F),
                    PartPose.offset(-2.0F, 11.0F, 1.0F));
            root.addOrReplaceChild("left_leg", box(16, 32, -2.0F, 0.0F, -2.0F, 4.0F, 13.0F, 4.0F),
                    PartPose.offset(2.0F, 11.0F, 1.0F));

            // Scout
            head.addOrReplaceChild("hood", box(64, 0, -4.5F, -8.6F, -3.0F, 9.0F, 3.0F, 9.0F),
                    PartPose.rotation(PayloadRender.rad(-8.0F), 0.0F, 0.0F));
            head.addOrReplaceChild("antenna", box(80, 24, -0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                    PartPose.offsetAndRotation(3.5F, -8.0F, 2.0F, PayloadRender.rad(-12.0F), 0.0F,
                            PayloadRender.rad(10.0F)));
            body.addOrReplaceChild("satchel", box(64, 12, -3.5F, -9.0F, 2.5F, 6.0F, 7.0F, 3.0F),
                    PartPose.rotation(0.0F, 0.0F, PayloadRender.rad(7.0F)));
            PartDefinition hook = rightArm.addOrReplaceChild("hook",
                    box(64, 24, -0.5F, -0.5F, -8.0F, 1.0F, 1.0F, 8.0F), PartPose.offset(-1.5F, 9.0F, -1.0F));
            hook.addOrReplaceChild("hook_blade", box(82, 12, -0.5F, 0.0F, -2.0F, 1.0F, 5.0F, 2.0F),
                    PartPose.offsetAndRotation(0.0F, 0.0F, -7.0F, PayloadRender.rad(-20.0F), 0.0F, 0.0F));

            // Cutter
            head.addOrReplaceChild("mask", box(100, 0, -4.5F, -7.0F, -5.2F, 9.0F, 5.0F, 1.0F), PartPose.ZERO);
            body.addOrReplaceChild("tank_right", box(64, 0, -3.6F, -10.0F, 2.5F, 3.0F, 9.0F, 3.0F), PartPose.ZERO);
            body.addOrReplaceChild("tank_left", box(76, 0, 0.6F, -10.0F, 2.5F, 3.0F, 9.0F, 3.0F), PartPose.ZERO);
            leftArm.addOrReplaceChild("pauldron", box(64, 28, -0.5F, -3.5F, -3.0F, 5.0F, 3.0F, 6.0F),
                    PartPose.rotation(0.0F, 0.0F, PayloadRender.rad(12.0F)));
            PartDefinition torch = rightArm.addOrReplaceChild("torch",
                    box(64, 14, -1.0F, -1.5F, -7.0F, 2.0F, 3.0F, 8.0F), PartPose.offset(-1.5F, 9.0F, 0.0F));
            torch.addOrReplaceChild("nozzle", box(88, 14, -0.5F, -0.5F, -10.0F, 1.0F, 1.0F, 3.0F), PartPose.ZERO);
            torch.addOrReplaceChild("flame", box(98, 14, -1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 4.0F),
                    PartPose.offset(0.0F, 0.0F, -10.0F));

            // Hauler
            head.addOrReplaceChild("brow", box(64, 48, -5.0F, -9.0F, -5.0F, 10.0F, 3.0F, 10.0F), PartPose.ZERO);
            body.addOrReplaceChild("chest_plate", box(64, 0, -5.0F, -11.5F, -4.0F, 10.0F, 9.0F, 2.0F), PartPose.ZERO);
            body.addOrReplaceChild("crate", box(64, 12, -5.0F, -13.0F, 2.5F, 10.0F, 11.0F, 6.0F),
                    PartPose.rotation(PayloadRender.rad(-6.0F), 0.0F, 0.0F));
            rightArm.addOrReplaceChild("plate_right", box(96, 0, -4.5F, -3.5F, -3.0F, 5.0F, 4.0F, 6.0F),
                    PartPose.rotation(0.0F, 0.0F, PayloadRender.rad(-10.0F)));
            leftArm.addOrReplaceChild("plate_left", box(96, 10, -0.5F, -3.5F, -3.0F, 5.0F, 4.0F, 6.0F),
                    PartPose.rotation(0.0F, 0.0F, PayloadRender.rad(10.0F)));
            PartDefinition maul = rightArm.addOrReplaceChild("maul",
                    box(64, 30, -1.0F, -1.0F, -12.0F, 2.0F, 2.0F, 14.0F), PartPose.offset(-1.5F, 9.0F, 0.0F));
            maul.addOrReplaceChild("maul_head", box(98, 30, -2.0F, -4.0F, -15.0F, 4.0F, 8.0F, 4.0F), PartPose.ZERO);
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            for (ScavengerRole role : ScavengerRole.values()) {
                for (ModelPart part : gear[role.ordinal()]) {
                    part.visible = role == state.role;
                }
            }
            boolean hauler = state.role == ScavengerRole.HAULER;
            float stride = Math.min(1.0F, state.walkSpeed);
            float step = Mth.cos(state.walkPos * (hauler ? 0.5F : 0.7F));
            float breath = Mth.sin(state.age * 0.09F);

            float hunch = PayloadRender.rad(state.role == ScavengerRole.SCOUT ? 14.0F + 10.0F * stride
                    : hauler ? 10.0F : 7.0F);
            body.xRot = hunch;
            body.zRot = step * 0.05F * stride;
            // The upper body leans over the hips, so the head and shoulders follow its top edge.
            float reach = Mth.sin(hunch) * 10.0F;
            float drop = (1.0F - Mth.cos(hunch)) * 10.0F;
            head.y = 0.5F + drop + breath * 0.15F;
            head.z = -0.5F - reach;
            head.yRot = PayloadRender.rad(state.headYaw);
            head.xRot = PayloadRender.rad(state.headPitch);
            float shoulderY = 2.0F + drop + breath * 0.1F;
            float shoulderZ = 0.5F - reach * 0.85F;
            rightArm.y = shoulderY;
            leftArm.y = shoulderY;
            rightArm.z = shoulderZ;
            leftArm.z = shoulderZ;

            rightLeg.xRot = step * 1.1F * stride;
            leftLeg.xRot = -step * 1.1F * stride;
            rightArm.xRot = -step * 0.6F * stride - 0.25F;
            leftArm.xRot = step * 0.9F * stride - 0.1F;
            rightArm.yRot = 0.0F;
            leftArm.yRot = 0.0F;
            rightArm.zRot = 0.06F + breath * 0.03F;
            leftArm.zRot = -0.06F - breath * 0.03F;
            if (hauler) {
                // The maul rests across the body in both hands.
                rightArm.xRot = -0.75F - step * 0.15F * stride;
                rightArm.yRot = -0.35F;
                leftArm.xRot = -0.95F - step * 0.15F * stride;
                leftArm.yRot = 0.55F;
            }
            if (state.working) {
                float shake = Mth.sin(state.age * 1.7F) * 0.05F;
                rightArm.xRot = -1.35F + shake;
                rightArm.yRot = -0.1F;
                if (state.role == ScavengerRole.CUTTER) {
                    leftArm.xRot = -1.2F + shake;
                    leftArm.yRot = 0.5F;
                }
            }
            if (state.swing > 0.0F && state.role != ScavengerRole.CUTTER) {
                float arc = Mth.sin(state.swing * Mth.PI);
                rightArm.xRot -= arc * (hauler ? 1.7F : 1.2F);
                body.yRot = arc * 0.25F;
                if (hauler) {
                    leftArm.xRot -= arc * 1.4F;
                }
            } else {
                body.yRot = 0.0F;
            }
            antenna.xRot = PayloadRender.rad(-12.0F) - 0.25F * stride + Mth.sin(state.age * 0.35F) * 0.06F;
            boolean burning = state.role == ScavengerRole.CUTTER && (state.working || state.swing > 0.0F);
            flame.visible = burning;
            float flicker = 0.8F + 0.35F * Mth.sin(state.age * 2.3F) * Mth.sin(state.age * 0.9F);
            flame.zScale = flicker * 1.4F;
        }
    }

    private final Model model;

    public ScavengerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(Model.createBodyLayer().bakeRoot());
        this.shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ScavengerEntity mob, State state, float partialTick) {
        super.extractRenderState(mob, state, partialTick);
        state.role = mob.role();
        state.age = mob.tickCount + partialTick;
        state.bodyYaw = Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot);
        state.headYaw = Math.clamp(Mth.wrapDegrees(Mth.rotLerp(partialTick, mob.yHeadRotO, mob.yHeadRot)
                - state.bodyYaw), -75.0F, 75.0F);
        state.headPitch = Mth.lerp(partialTick, mob.xRotO, mob.getXRot());
        state.walkPos = mob.walkAnimation.position(partialTick);
        state.walkSpeed = mob.walkAnimation.speed(partialTick);
        //? if >=26.3 {
        state.swing = mob.getSwingAnimation(partialTick);
        //?} else {
        /*state.swing = mob.getAttackAnim(partialTick);
        *///?}
        state.death = mob.deathTime > 0 ? Math.min(1.0F, (mob.deathTime + partialTick) / 14.0F) : 0.0F;
        state.working = mob.working();
        state.hurt = mob.hurtTime > 0 || mob.deathTime > 0;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        PayloadRender.rotateY(poseStack, 180.0F - state.bodyYaw);
        if (state.death > 0.0F) {
            // Falls on its face, not on its side.
            PayloadRender.rotateX(poseStack, -85.0F * state.death * state.death);
        }
        float scale = state.role.scale();
        poseStack.scale(-scale, -scale, scale);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        model.setupAnim(state);
        int role = state.role.ordinal();
        PayloadRender.submitModel(collector, model, state, poseStack, model.renderType(TEXTURES[role]),
                state.lightCoords, state.hurt ? HURT_TINT : -1);
        if (state.death < 0.5F) {
            PayloadRender.submitModel(collector, model, state, poseStack,
                    RenderTypes.entityTranslucentEmissive(GLOWS[role]), PayloadRender.FULL_BRIGHT, -1);
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}

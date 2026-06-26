package me.scarletleaf1000.deliverytube.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.scarletleaf1000.deliverytube.block.DeliveryTubeBlock;
import me.scarletleaf1000.deliverytube.blockentity.DeliveryTubeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders the animated item travelling through the Delivery Tube along the tube path.
 *
 * For horizontal facing: item rises up the vertical section (progress 0→0.55),
 * then turns and travels horizontally to the container (progress 0.55→1.0).
 * For UP facing: item travels straight up the full height.
 *
 * Block-space coordinates (0–1 = one block). The tube body occupies x/z 5–11 (centre = 0.5).
 * Vertical section: y 0.19 → 0.625 (base to corner). Horizontal arm: z/x 0.3125 → 0.0.
 */
public class DeliveryTubeBlockEntityRenderer implements BlockEntityRenderer<DeliveryTubeBlockEntity> {

    private final ItemRenderer itemRenderer;

    // Vertical rise: from y=3/16 to y=7/16 (center of the arm cross-section, y 4-10 mid = 7)
    private static final float Y_BASE   = 3f / 16f;
    private static final float Y_CORNER = 7f / 16f;
    // Horizontal arm: from z=5/16 (corner) to z=1/16 (near chest face)
    private static final float ARM_FAR  = 5f  / 16f;
    private static final float ARM_NEAR = 1f  / 16f;
    // For UP: from y=3/16 to y=15/16
    private static final float Y_TOP    = 15f / 16f;
    // Progress split point between vertical and horizontal phases
    private static final float SPLIT = 0.55f;

    public DeliveryTubeBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = Minecraft.getInstance().getItemRenderer();
    }

    @Override
    public void render(DeliveryTubeBlockEntity be, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {

        float progress = be.prevAnimationProgress + (be.animationProgress - be.prevAnimationProgress) * partialTick;
        if (progress < 0f) return;

        ItemStack stack = be.animatingItem;
        if (stack.isEmpty()) return;

        progress = Math.max(0f, Math.min(1f, progress));

        BlockState state = be.getBlockState();
        Direction facing = state.getValue(DeliveryTubeBlock.FACING);

        float x = 0.5f;
        float y;
        float z = 0.5f;

        if (facing == Direction.UP) {
            // Straight up the full tube
            y = Y_BASE + (Y_TOP - Y_BASE) * progress;
        } else {
            // Two-phase path: up then horizontal toward chest
            if (progress <= SPLIT) {
                // Phase 1: rise vertically, centred in tube
                float t = progress / SPLIT;
                y = Y_BASE + (Y_CORNER - Y_BASE) * t;
            } else {
                // Phase 2: travel horizontally along the arm
                float t = (progress - SPLIT) / (1f - SPLIT);
                y = Y_CORNER; // same height as top of vertical phase — no jump at transition
                float armOffset = ARM_FAR + (ARM_NEAR - ARM_FAR) * t; // ARM_FAR=5/16 → ARM_NEAR=1/16
                // Move from block centre (0.5) outward in the facing direction
                x = 0.5f + facing.getStepX() * (0.5f - armOffset);
                z = 0.5f + facing.getStepZ() * (0.5f - armOffset);
            }
        }

        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.scale(0.6f, 0.6f, 0.6f);
        poseStack.mulPose(Axis.YP.rotationDegrees(progress * 360f));

        itemRenderer.renderStatic(stack, ItemDisplayContext.GROUND, packedLight, packedOverlay,
                poseStack, bufferSource, be.getLevel(), 0);

        poseStack.popPose();
    }
}

package fr.bball;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;

public class BallonRenderer extends EntityRenderer<BallonEntity> {
    public BallonRenderer(EntityRendererProvider.Context c) { super(c); }

    @Override
    public void render(BallonEntity b, float yaw, float partial, PoseStack pose, MultiBufferSource buf, int light) {
        pose.pushPose();
        pose.translate(0, 0.25, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, b.yRotO, b.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-(b.tickCount + partial) * 30f));
        pose.scale(0.8f, 0.8f, 0.8f);
        net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(b.getItem(), ItemDisplayContext.NONE,
                light, OverlayTexture.NO_OVERLAY, pose, buf, b.level(), b.getId());
        pose.popPose();
        super.render(b, yaw, partial, pose, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BallonEntity b) { return InventoryMenu.BLOCK_ATLAS; }
}

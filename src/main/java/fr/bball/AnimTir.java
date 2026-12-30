package fr.bball;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public class AnimTir {
    private static float progres(LivingEntity e) { return Math.min(e.getTicksUsingItem() / 20f, 1f); }

    public static IClientItemExtensions creer() {
        return new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                                   float partial, float equip, float swing) {
                if (!player.isUsingItem() || player.getUseItem() != stack) return false;
                float p = progres(player);
                float s = arm == HumanoidArm.RIGHT ? 1f : -1f;
                pose.translate(s * (0.56f - 0.3f * p), -0.52f + 0.4f * p, -0.72f);
                return true;
            }
        };
    }
}

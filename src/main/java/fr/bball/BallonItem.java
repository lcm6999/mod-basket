package fr.bball;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public class BallonItem extends Item {
    public BallonItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override public int getUseDuration(ItemStack stack) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> c) {
        c.accept(AnimTir.creer());
    }

    private static float charge(int reste) { return Math.min((72000 - reste) / 20f, 1f); }

    @Override
    public void onUseTick(Level level, LivingEntity qui, ItemStack stack, int reste) {
        if (!level.isClientSide && qui instanceof Player player) {
            int n = (int) (charge(reste) * 20);
            player.displayClientMessage(Component.literal("Force : " + "|".repeat(n) + ".".repeat(20 - n)), true);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity qui, int reste) {
        if (!(qui instanceof Player player)) return;
        if (!level.isClientSide) {
            BallonEntity b = new BallonEntity(Basket.BALLON_LANCE.get(), player, level);
            b.shootFromRotation(player, player.getXRot() - 10f, player.getYRot(), 0f, 0.35f + 0.85f * charge(reste), 0.2f);
            b.setPos(b.getX(), b.getY() + 0.5, b.getZ());
            level.addFreshEntity(b);
            level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1f, 0.7f);
        }
        if (level.isClientSide && player.onGround()) { player.jumpFromGround(); player.setDeltaMovement(player.getDeltaMovement().x, 0.6, player.getDeltaMovement().z); }
        if (level.isClientSide && player.isShiftKeyDown()) {
            var recul = player.getLookAngle().multiply(-0.3, 0, -0.3);
            player.setDeltaMovement(player.getDeltaMovement().add(recul));
        }
        stack.shrink(1);
    }
}

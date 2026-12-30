package fr.bball;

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

    /** Précision : ramène la direction du tir vers le panier visé (6 % par niveau). */
    private static void viser(BallonEntity b, net.minecraft.server.level.ServerPlayer p) {
        int niveau = Stats.lire(p, Stats.PRECISION);
        if (niveau == 0) return;
        var v = b.getDeltaMovement();
        double tir = Math.atan2(v.z, v.x), ecart = 0, mieux = Math.toRadians(20);
        var ici = p.blockPosition();
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(ici.offset(-30, -2, -30), ici.offset(30, 8, 30))) {
            if (!(p.level().getBlockState(pos).getBlock() instanceof PanierBlock)) continue;
            var c = Dunk.cercle(p.level(), pos);
            double d = Math.atan2(c.z - b.getZ(), c.x - b.getX()) - tir;
            d = Math.atan2(Math.sin(d), Math.cos(d));
            if (Math.abs(d) < mieux) { mieux = Math.abs(d); ecart = d; }
        }
        double angle = tir + ecart * 0.06 * niveau, force = Math.hypot(v.x, v.z);
        b.setDeltaMovement(Math.cos(angle) * force, v.y, Math.sin(angle) * force);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity qui, int reste) {
        if (!(qui instanceof Player player)) return;
        if (!level.isClientSide) {
            BallonEntity b = new BallonEntity(Basket.BALLON_LANCE.get(), player, level);
            b.shootFromRotation(player, player.getXRot() - 10f, player.getYRot(), 0f, 0.35f + 0.85f * charge(reste), 0.2f);
            b.setPos(b.getX(), b.getY() + 0.5, b.getZ());
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                viser(b, sp);
                if (Match.enJeu(sp)) Stats.ajouter(sp, Stats.TIRS, 1);
            }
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

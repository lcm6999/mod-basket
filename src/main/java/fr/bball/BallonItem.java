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

    /** Aide à la visée : rapproche le tir de la trajectoire qui rentre (10 % par niveau). */
    private static void viser(BallonEntity b, net.minecraft.server.level.ServerPlayer p) {
        double aide = Stats.lire(p, Stats.PRECISION) / (double) Stats.MAX;
        if (aide == 0) return;
        var v = b.getDeltaMovement();
        double tir = Math.atan2(v.z, v.x), mieux = Math.toRadians(30);
        net.minecraft.world.phys.Vec3 but = null;
        var ici = p.blockPosition();
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(ici.offset(-30, -2, -30), ici.offset(30, 8, 30))) {
            if (!(p.level().getBlockState(pos).getBlock() instanceof PanierBlock)) continue;
            var c = Dunk.cercle(p.level(), pos);
            double e = Math.atan2(c.z - b.getZ(), c.x - b.getX()) - tir;
            e = Math.abs(Math.atan2(Math.sin(e), Math.cos(e)));
            if (e < mieux) { mieux = e; but = c; }
        }
        if (but == null) return;  // aucun panier devant le tireur

        // hauteur de départ : assez pour passer au-dessus du cercle
        double hauteur = but.y - b.getY();
        double vy = Math.max(v.y, 0.3);
        while (vy < 1.5 && sommet(vy) < hauteur + 0.8) vy += 0.02;
        // on suit la trajectoire (gravité 0,05 et frottement 1 %) jusqu'à la descente sur le cercle
        double y = 0, montee = vy, portee = 0, frein = 1;
        for (int t = 0; t < 100 && (montee > 0 || y > hauteur); t++) {
            double pas = montee < 0 && y + montee < hauteur ? (y - hauteur) / -montee : 1;  // dernier pas partiel
            y += montee;
            portee += frein * pas;
            montee = montee * 0.99 - 0.05;
            frein *= 0.99;
        }
        double dx = but.x - b.getX(), dz = but.z - b.getZ();
        var ideal = new net.minecraft.world.phys.Vec3(dx / portee, vy, dz / portee);
        b.setDeltaMovement(v.add(ideal.subtract(v).scale(aide)));
    }

    /** Hauteur maximale atteinte avec cette vitesse verticale. */
    private static double sommet(double vy) {
        double y = 0;
        while (vy > 0) { y += vy; vy = vy * 0.99 - 0.05; }
        return y;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity qui, int reste) {
        if (!(qui instanceof Player player)) return;
        if (!level.isClientSide) {
            BallonEntity b = new BallonEntity(Basket.BALLON_LANCE.get(), player, level);
            b.shootFromRotation(player, player.getXRot() - 10f, player.getYRot(), 0f, (0.35f + 0.85f * charge(reste)) * (1f + 0.06f * (level.isClientSide ? 0 : Stats.lire(player, Stats.POWER))), 0.2f);
            b.setPos(b.getX(), b.getY() + 0.5, b.getZ());
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) viser(b, sp);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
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

package fr.bball;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Passe (touche G) au coéquipier que le joueur regarde le plus. */
public class Passe {
    static void faire(ServerPlayer p) {
        ItemStack ballon = new ItemStack(Basket.BALLON.get());
        if (!p.getInventory().contains(ballon) || Dunk.SAUTS.containsKey(p.getUUID())) return;
        ServerPlayer cible = null;
        double mieux = -2;
        for (ServerPlayer q : p.serverLevel().players()) {
            if (q == p || q.isSpectator() || !q.isAlive() || q.distanceTo(p) > 30) continue;
            if (p.getTeam() != null && q.getTeam() != p.getTeam()) continue;
            double face = q.position().subtract(p.position()).normalize().dot(p.getLookAngle());
            if (face > mieux) { mieux = face; cible = q; }
        }
        if (cible == null) {
            p.displayClientMessage(Component.literal("Personne à qui passer"), true);
            return;
        }
        p.stopUsingItem();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(Basket.BALLON.get())) inv.setItem(i, ItemStack.EMPTY);
        BallonEntity b = new BallonEntity(Basket.BALLON_LANCE.get(), p, p.level());
        b.setPos(p.getX(), p.getY() + 1.1, p.getZ());
        Vec3 but = cible.position().add(0, 0.9, 0).subtract(b.position());
        double vitesse = 0.7 + 0.09 * Stats.lire(p, Stats.PASSE);
        b.setNoGravity(true);
        b.setDeltaMovement(but.normalize().scale(vitesse));
        b.cible = cible.getUUID();
        p.level().addFreshEntity(b);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1f, 1.2f);
        if (Match.enJeu(p)) Stats.ajouter(p, Stats.PASSES, 1);
    }
}

package fr.bball;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Dunk : le serveur vérifie la distance, puis marque quand le joueur arrive au cercle. */
@Mod.EventBusSubscriber(modid = "bball")
public class Dunk {
    static final int DUREE = 12;
    private record Saut(BlockPos panier, int reste) {}
    static final Map<UUID, Saut> SAUTS = new HashMap<>();

    private static Runnable remise;
    private static int delai;

    static void apres(Runnable action) { remise = action; delai = 18; }

    @SubscribeEvent
    public static void attente(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || remise == null || --delai > 0) return;
        Runnable r = remise;
        remise = null;
        r.run();
    }

    static Vec3 cercle(Level level, BlockPos pos) {
        Direction face = level.getBlockState(pos).getValue(PanierBlock.FACING);
        return new Vec3(pos.getX() + 0.5 + face.getStepX() * 0.344, pos.getY() + 0.52,
                pos.getZ() + 0.5 + face.getStepZ() * 0.344);
    }

    /** Le panier devant le joueur, à 5 blocs maximum, ou null. */
    static BlockPos panierProche(Player j) {
        if (!j.getInventory().contains(new ItemStack(Basket.BALLON.get()))) return null;
        Level level = j.level();
        BlockPos ici = j.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(ici.offset(-6, 1, -6), ici.offset(6, 4, 6))) {
            var etat = level.getBlockState(pos);
            if (!(etat.getBlock() instanceof PanierBlock)) continue;
            Vec3 c = cercle(level, pos);
            Direction face = etat.getValue(PanierBlock.FACING);
            double devant = (j.getX() - c.x) * face.getStepX() + (j.getZ() - c.z) * face.getStepZ();
            if (devant > -0.3 && Math.hypot(j.getX() - c.x, j.getZ() - c.z) <= 5) return pos.immutable();
        }
        return null;
    }

    static void demander(ServerPlayer p) {
        if (SAUTS.containsKey(p.getUUID()) || !p.onGround()) return;
        BlockPos pos = panierProche(p);
        if (pos == null) return;
        SAUTS.put(p.getUUID(), new Saut(pos, DUREE));
        annoncer(p.getUUID(), true);
    }

    private static void annoncer(UUID id, boolean actif) {
        Reseau.CANAL.send(PacketDistributor.ALL.noArg(), new Reseau.Saut(id, actif));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Saut s = SAUTS.get(p.getUUID());
        if (s == null) return;
        p.fallDistance = 0;
        if (s.reste() > 0) {
            SAUTS.put(p.getUUID(), new Saut(s.panier(), s.reste() - 1));
            return;
        }
        SAUTS.remove(p.getUUID());
        annoncer(p.getUUID(), false);
        var bloc = p.level().getBlockState(s.panier()).getBlock();
        if (!(bloc instanceof PanierBlock) || !p.getInventory().contains(new ItemStack(Basket.BALLON.get()))) return;
        Vec3 c = cercle(p.level(), s.panier());
        if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) > 2.5 || p.getY() < c.y - 3) return;  // dunk raté
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(Basket.BALLON.get())) inv.setItem(i, ItemStack.EMPTY);
        BallonEntity.dunk(p, s.panier(), c, bloc == Basket.PANIER_ROUGE.get() ? "bleu" : "rouge");
    }
}

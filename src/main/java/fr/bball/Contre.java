package fr.bball;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

/** Contre : la touche A lève les bras ; en sautant devant le tireur, on bloque le ballon. */
public class Contre {
    static final int DUREE = 14, ATTENTE = 24;
    /** Côté serveur : moment où chaque joueur a levé les bras. */
    private static final Map<UUID, Long> LEVES = new HashMap<>();

    static void lever(ServerPlayer p) {
        if (p.isSpectator() || p.getInventory().contains(new ItemStack(Basket.BALLON.get()))) return;
        long maintenant = p.level().getGameTime();
        Long avant = LEVES.get(p.getUUID());
        if (avant != null && maintenant >= avant && maintenant - avant < ATTENTE) return;
        LEVES.put(p.getUUID(), maintenant);
        Reseau.CANAL.send(PacketDistributor.ALL.noArg(), new Reseau.Bras(p.getUUID()));
    }

    static boolean brasLeves(Player p) {
        Long debut = LEVES.get(p.getUUID());
        if (debut == null) return false;
        long t = p.level().getGameTime() - debut;
        return t >= 0 && t < DUREE;
    }
}

package fr.bball;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Grow Up : +5,5 % de taille par niveau pendant le jeu. */
@Mod.EventBusSubscriber(modid = "bball")
public class Taille {
    /** Niveau actif de chaque joueur, côté serveur et côté client. */
    static final Map<UUID, Integer> SERVEUR = new HashMap<>(), CLIENT = new HashMap<>();

    static float facteur(Player p) {
        Map<UUID, Integer> m = p.level().isClientSide ? CLIENT : SERVEUR;
        return 1f + 0.055f * m.getOrDefault(p.getUUID(), 0);
    }

    /** Agrandit la hitbox et la hauteur des yeux. */
    @SubscribeEvent
    public static void dimensions(EntityEvent.Size e) {
        if (!(e.getEntity() instanceof Player p) || p.level() == null || p.getUUID() == null) return;
        float f = facteur(p);
        if (f == 1f) return;
        e.setNewSize(e.getNewSize().scale(f));
        e.setNewEyeHeight(e.getNewEyeHeight() * f);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        int niveau = Match.enJeu(p) ? Stats.lire(p, Stats.GRAND) : 0;
        if (niveau == SERVEUR.getOrDefault(p.getUUID(), 0)) return;
        SERVEUR.put(p.getUUID(), niveau);
        p.refreshDimensions();
        Reseau.CANAL.send(PacketDistributor.ALL.noArg(), new Reseau.Grand(p.getUUID(), niveau));
    }

    @SubscribeEvent
    public static void connexion(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            SERVEUR.forEach((id, n) -> Reseau.envoyer(p, new Reseau.Grand(id, n)));
    }

    @SubscribeEvent
    public static void depart(PlayerEvent.PlayerLoggedOutEvent e) {
        SERVEUR.remove(e.getEntity().getUUID());
    }
}

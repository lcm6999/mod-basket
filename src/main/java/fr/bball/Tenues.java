package fr.bball;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Boutique : skins de joueur et de ballon, achetés avec les jetons. Le numéro 0 est l'original. */
@Mod.EventBusSubscriber(modid = "bball")
public class Tenues {
    static final String[] SKINS = {"Mon skin", "Flamme", "Océan", "Nuit", "Champion"};
    static final int[] PRIX_SKINS = {0, 20, 30, 50, 80};
    static final String[] BALLES = {"Classique", "Tricolore", "Glace", "Galaxie", "Ballon d'or"};
    static final int[] PRIX_BALLES = {0, 15, 25, 40, 60};
    static final int PAR_MATCH = 10, BONUS_VICTOIRE = 5;

    /** Côté client : {skin, ballon} de chaque joueur, et dernier ballon vu en main. */
    static final Map<UUID, int[]> CLIENT = new HashMap<>();
    static int dernierBallon = 0;

    static boolean porteUnSkin(net.minecraft.world.entity.player.Player j) {
        int[] t = CLIENT.get(j.getUUID());
        return t != null && t[0] != 0;
    }

    /** type 0 = joueur, 1 = ballon. Achète si besoin, puis équipe. */
    static void choisir(ServerPlayer p, int type, int n) {
        int[] prix = type == 0 ? PRIX_SKINS : PRIX_BALLES;
        if (n < 0 || n >= prix.length) return;
        int achats = type == 0 ? Stats.SKINS : Stats.BALLONS;
        if (n != 0 && (Stats.lire(p, achats) & 1 << n) == 0) {
            if (Stats.lire(p, Stats.JETONS) < prix[n]) {
                p.displayClientMessage(Component.literal("Pas assez de jetons"), false);
                return;
            }
            Stats.ecrire(p, Stats.JETONS, Stats.lire(p, Stats.JETONS) - prix[n]);
            Stats.ecrire(p, achats, Stats.lire(p, achats) | 1 << n);
        }
        Stats.ecrire(p, type == 0 ? Stats.TENUE : Stats.BALLE, n);
        annoncer(p);
    }

    private static Reseau.Tenue message(ServerPlayer p) {
        return new Reseau.Tenue(p.getUUID(), Stats.lire(p, Stats.TENUE), Stats.lire(p, Stats.BALLE));
    }

    private static void annoncer(ServerPlayer p) {
        Reseau.CANAL.send(PacketDistributor.ALL.noArg(), message(p));
    }

    @SubscribeEvent
    public static void connexion(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        annoncer(p);
        for (ServerPlayer autre : p.server.getPlayerList().getPlayers()) Reseau.envoyer(p, message(autre));
    }
}

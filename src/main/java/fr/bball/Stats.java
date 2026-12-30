package fr.bball;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Stats de match et points à répartir, gardés avec le joueur. */
@Mod.EventBusSubscriber(modid = "bball")
public class Stats {
    static final int LIBRES = 0, PRECISION = 1, VITESSE = 2, STAMINA = 3, PASSE = 4,
            MATCHS = 5, VICTOIRES = 6, POINTS = 7, PANIERS = 8, TIRS = 9, DUNKS = 10, PASSES = 11,
            JETONS = 12, SKINS = 13, BALLONS = 14, TENUE = 15, BALLE = 16, POWER = 17, GRAND = 18;
    /** Les stats sur lesquelles on répartit les 20 points. */
    static final int[] REPARTIES = {PRECISION, VITESSE, STAMINA, PASSE, POWER, GRAND};
    private static final String[] CLES = {"libres", "precision", "vitesse", "stamina", "passe",
            "matchs", "victoires", "points", "paniers", "tirs", "dunks", "passes",
            "jetons", "skins", "ballons", "tenue", "balle", "power", "grand"};
    static final int MAX = 10, TOTAL = 20;  // 20 points à répartir, pour tout le monde
    /** Côté client : dernières valeurs reçues du serveur. */
    static int[] client = new int[CLES.length];
    private static final UUID BONUS_VITESSE = UUID.fromString("6f1b7c2a-3d4e-4a5b-9c8d-1e2f3a4b5c6d");

    private static CompoundTag tag(Player p) {
        CompoundTag garde = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag t = garde.getCompound("bballStats");
        garde.put("bballStats", t);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, garde);
        return t;
    }

    static int lire(Player p, int i) {
        if (i != LIBRES) return tag(p).getInt(CLES[i]);
        int depenses = 0;
        for (int s : REPARTIES) depenses += tag(p).getInt(CLES[s]);
        return Math.max(0, TOTAL - depenses);
    }

    /** Remet les 4 stats à zéro : les 20 points redeviennent libres. */
    static void reinitialiser(ServerPlayer p) {
        for (int s : REPARTIES) tag(p).putInt(CLES[s], 0);
        envoyer(p);
    }

    static void ajouter(ServerPlayer p, int i, int n) {
        tag(p).putInt(CLES[i], lire(p, i) + n);
        envoyer(p);
    }

    static void ecrire(ServerPlayer p, int i, int n) {
        tag(p).putInt(CLES[i], n);
        envoyer(p);
    }

    static void ameliorer(ServerPlayer p, int i) {
        if (java.util.Arrays.stream(REPARTIES).noneMatch(s -> s == i) || lire(p, LIBRES) <= 0 || lire(p, i) >= MAX) return;
        ajouter(p, i, 1);
    }

    static void envoyer(ServerPlayer p) {
        int[] v = new int[CLES.length];
        for (int i = 0; i < v.length; i++) v[i] = lire(p, i);
        Reseau.envoyer(p, new Reseau.Fiche(v));
    }

    @SubscribeEvent
    public static void connexion(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) envoyer(p);
    }

    /** Bonus de vitesse, seulement pendant le match. */
    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        var a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a == null) return;
        double bonus = Match.enJeu(p) ? 0.05 * lire(p, VITESSE) + 0.02 * lire(p, GRAND) : 0;
        var actuel = a.getModifier(BONUS_VITESSE);
        if (actuel != null && actuel.getAmount() == bonus) return;
        a.removeModifier(BONUS_VITESSE);
        if (bonus > 0) a.addTransientModifier(new AttributeModifier(BONUS_VITESSE, "bball_vitesse", bonus,
                AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
}

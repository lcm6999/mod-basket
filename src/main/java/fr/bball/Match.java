package fr.bball;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Déroulement d'un match : construction, téléportation, compte à rebours, jeu, retour. */
@Mod.EventBusSubscriber(modid = "bball")
public class Match {
    private enum Etat { LIBRE, CONSTRUCTION, COMPTE, JEU, FIN }
    private static final String RETOUR = "bballRetour";
    private static final int BLOCS_PAR_TICK = 1500;

    private static Etat etat = Etat.LIBRE;
    private static Stade stade;
    private static int mode, points, temps, sansBallon, paniers;
    private static List<Stade.Pose> aPoser;
    private static int index;
    /** joueur -> équipe ("bb_rouge", "bb_bleu" ou "" à l'entraînement) */
    private static final Map<UUID, String> joueurs = new LinkedHashMap<>();

    static void demarrer(ServerPlayer demandeur, int taille, int max) {
        if (etat != Etat.LIBRE) {
            demandeur.sendSystemMessage(Component.literal("Un match est déjà en cours : menu (B) puis QUITTER LE MATCH."));
            return;
        }
        MinecraftServer s = demandeur.server;
        mode = taille;
        points = max;
        joueurs.clear();
        if (mode == 0) joueurs.put(demandeur.getUUID(), "");
        else choisirEquipes(s, demandeur);

        stade = new Stade(mode);
        ServerLevel monde = s.overworld();
        forcer(monde, true);
        aPoser = new ArrayList<>();
        if (monde.getBlockState(stade.temoin()).isAir()) {
            aPoser = stade.blocs();
            dire(s, "Construction du stade...");
        } else {
            stade.paniers(aPoser);
        }
        index = 0;
        etat = Etat.CONSTRUCTION;
    }

    private static void choisirEquipes(MinecraftServer s, ServerPlayer demandeur) {
        List<ServerPlayer> liste = new ArrayList<>(s.getPlayerList().getPlayers());
        liste.remove(demandeur);
        liste.add(0, demandeur);
        liste.removeIf(ServerPlayer::isSpectator);
        if (!liste.contains(demandeur)) liste.add(0, demandeur);
        int rouges = 0, bleus = 0;
        // d'abord ceux qui ont choisi une équipe
        for (ServerPlayer p : liste) {
            String e = p.getTeam() == null ? "" : p.getTeam().getName();
            if (e.equals("bb_rouge") && rouges < mode) { joueurs.put(p.getUUID(), e); rouges++; }
            else if (e.equals("bb_bleu") && bleus < mode) { joueurs.put(p.getUUID(), e); bleus++; }
        }
        // puis les autres, dans l'équipe la moins remplie
        for (ServerPlayer p : liste) {
            if (joueurs.containsKey(p.getUUID())) continue;
            if (rouges <= bleus && rouges < mode) { joueurs.put(p.getUUID(), "bb_rouge"); rouges++; }
            else if (bleus < mode) { joueurs.put(p.getUUID(), "bb_bleu"); bleus++; }
        }
        Scoreboard sc = s.getScoreboard();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            String e = joueurs.get(p.getUUID());
            if (e != null && sc.getPlayerTeam(e) != null) sc.addPlayerToTeam(p.getScoreboardName(), sc.getPlayerTeam(e));
            else if (e == null && p.getTeam() != null && p.getTeam().getName().startsWith("bb_"))
                sc.removePlayerFromTeam(p.getScoreboardName());
        }
        int manque = 2 * mode - joueurs.size();
        if (manque > 0) dire(s, "Il manque " + manque + " joueur(s) pour un " + mode + "v" + mode + " : le match démarre quand même.");
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || etat == Etat.LIBRE) return;
        MinecraftServer s = e.getServer();
        ServerLevel monde = s.overworld();
        switch (etat) {
            case CONSTRUCTION -> {
                for (int n = 0; n < BLOCS_PAR_TICK && index < aPoser.size(); n++, index++)
                    monde.setBlock(aPoser.get(index).pos(), aPoser.get(index).etat(), 18);
                if (index >= aPoser.size()) entrer(s);
            }
            case COMPTE -> {
                temps--;
                if (temps > 0 && temps % 20 == 0) commande(s, "title @a title \"" + temps / 20 + "\"");
                if (temps <= 0) lancer(s);
            }
            case JEU -> {
                if (s.getTickCount() % 20 == 0) garderDansLeStade(s);
                if (mode == 0) entrainement(s);
                else if (jeu(s) == 0) { etat = Etat.FIN; temps = 100; }
            }
            case FIN -> { if (--temps <= 0) terminer(s); }
            default -> {}
        }
    }

    private static void entrer(MinecraftServer s) {
        BlockPos c = stade.centre;
        commande(s, "kill @e[type=marker,tag=bb_centre]");
        int r = 0, b = 0;
        for (Map.Entry<UUID, String> j : joueurs.entrySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(j.getKey());
            if (p == null) continue;
            memoriser(p);
            p.setGameMode(GameType.ADVENTURE);
            placer(s, p, j.getValue(), j.getValue().equals("bb_bleu") ? b++ : r++);
        }
        commande(s, "summon marker " + (c.getX() + 0.5) + " " + c.getY() + " " + (c.getZ() + 0.5)
                + " {Tags:[\"bb\",\"bb_centre\"]}");
        temps = 80;
        etat = Etat.COMPTE;
    }

    private static void placer(MinecraftServer s, ServerPlayer p, String equipe, int rang) {
        boolean bleu = equipe.equals("bb_bleu");
        BlockPos c = stade.centre;
        double z = c.getZ() + 0.5 + (rang == 0 ? 0 : rang == 1 ? 3 : -3);
        p.teleportTo(s.overworld(), c.getX() + 0.5 + (bleu ? 5 : -5), c.getY(), z, bleu ? 90f : -90f, 0f);
        p.fallDistance = 0;
    }

    private static void lancer(MinecraftServer s) {
        etat = Etat.JEU;
        sansBallon = 0;
        paniers = 0;
        if (mode == 0) {
            dire(s, "Entraînement : tire autant que tu veux. Menu (B) pour quitter.");
        } else {
            commande(s, "scoreboard players set Rouge bb_score 0");
            commande(s, "scoreboard players set Bleu bb_score 0");
            commande(s, "scoreboard players set #max bb " + points);
            commande(s, "scoreboard objectives modify bb_score displayname \"BASKET " + mode + "v" + mode + " (" + points + " pts)\"");
            commande(s, "scoreboard objectives setdisplay sidebar bb_score");
            commande(s, "scoreboard players set #jeu bb 1");
            commande(s, "function bball:engagement");
            commande(s, "function bball:balle");
        }
        commande(s, "title @a title \"C'est parti !\"");
    }

    private static void entrainement(MinecraftServer s) {
        if (joueurs.isEmpty()) return;
        ServerPlayer p = s.getPlayerList().getPlayer(joueurs.keySet().iterator().next());
        if (p == null) return;
        p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 0, false, false));
        ItemStack ballon = new ItemStack(Basket.BALLON.get());
        BlockPos c = stade.centre;
        AABB zone = new AABB(c.getX() - stade.murX(), c.getY() - 2, c.getZ() - stade.murZ(),
                c.getX() + stade.murX() + 1, c.getY() + 20, c.getZ() + stade.murZ() + 1);
        ServerLevel monde = s.overworld();
        List<ItemEntity> auSol = monde.getEntitiesOfClass(ItemEntity.class, zone, i -> i.getItem().is(Basket.BALLON.get()));
        boolean enVol = !monde.getEntitiesOfClass(BallonEntity.class, zone).isEmpty();
        if (p.getInventory().contains(ballon) || enVol) { sansBallon = 0; return; }
        // ballon perdu (ou resté 8 s par terre) : on le redonne
        if (++sansBallon >= (auSol.isEmpty() ? 20 : 160)) {
            auSol.forEach(ItemEntity::discard);
            p.getInventory().add(ballon);
            sansBallon = 0;
        }
    }

    static void panierEntrainement(int pts) {
        if (etat != Etat.JEU || mode != 0) return;
        paniers++;
        for (UUID id : joueurs.keySet()) {
            MinecraftServer s = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p != null) p.displayClientMessage(Component.literal("Panier à " + pts + " points ! Total réussis : " + paniers), true);
        }
    }

    private static void garderDansLeStade(MinecraftServer s) {
        for (Map.Entry<UUID, String> j : joueurs.entrySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(j.getKey());
            if (p == null || !p.isAlive()) continue;
            BlockPos c = stade.centre;
            boolean dedans = p.level() == s.overworld()
                    && Math.abs(p.getX() - c.getX()) <= stade.murX() + 1 && Math.abs(p.getZ() - c.getZ()) <= stade.murZ() + 1
                    && p.getY() >= c.getY() - 2 && p.getY() <= c.getY() + 20;
            if (!dedans) {
                p.setGameMode(GameType.ADVENTURE);
                placer(s, p, j.getValue(), 0);
            }
        }
    }

    /** Arrête le match tout de suite et ramène les joueurs. */
    static void quitter(ServerPlayer p) {
        if (etat == Etat.LIBRE) {
            if (!ramener(p)) p.sendSystemMessage(Component.literal("Aucun match en cours."));
            return;
        }
        if (!joueurs.containsKey(p.getUUID()) && !p.hasPermissions(2)) {
            p.sendSystemMessage(Component.literal("Seul un joueur du match peut l'arrêter."));
            return;
        }
        terminer(p.server);
    }

    private static void terminer(MinecraftServer s) {
        commande(s, "function bball:stop");
        commande(s, "kill @e[type=marker,tag=bb_centre]");
        for (UUID id : joueurs.keySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null) continue;
            commande(s, "clear " + p.getScoreboardName() + " bball:ballon");
            ramener(p);
        }
        forcer(s.overworld(), false);
        joueurs.clear();
        etat = Etat.LIBRE;
    }

    private static void memoriser(ServerPlayer p) {
        CompoundTag garde = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!garde.contains(RETOUR)) {
            CompoundTag t = new CompoundTag();
            t.putString("monde", p.level().dimension().location().toString());
            t.putDouble("x", p.getX());
            t.putDouble("y", p.getY());
            t.putDouble("z", p.getZ());
            t.putFloat("yaw", p.getYRot());
            t.putFloat("pitch", p.getXRot());
            t.putString("jeu", p.gameMode.getGameModeForPlayer().getName());
            garde.put(RETOUR, t);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, garde);
        }
    }

    private static boolean ramener(ServerPlayer p) {
        CompoundTag garde = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!garde.contains(RETOUR)) return false;
        CompoundTag t = garde.getCompound(RETOUR);
        ServerLevel monde = p.server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(t.getString("monde"))));
        if (monde == null) monde = p.server.overworld();
        p.teleportTo(monde, t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yaw"), t.getFloat("pitch"));
        p.setGameMode(GameType.byName(t.getString("jeu"), GameType.SURVIVAL));
        p.fallDistance = 0;
        garde.remove(RETOUR);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, garde);
        return true;
    }

    /** Un joueur qui revient après une coupure est renvoyé d'où il venait. */
    @SubscribeEvent
    public static void connexion(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !joueurs.containsKey(p.getUUID())) ramener(p);
    }

    @SubscribeEvent
    public static void demarrage(ServerStartedEvent e) {
        commande(e.getServer(), "scoreboard players set #jeu bb 0");
        for (int m = 0; m <= 3; m++) {
            stade = new Stade(m);
            forcer(e.getServer().overworld(), false);
        }
    }

    @SubscribeEvent
    public static void arret(ServerStoppedEvent e) {
        etat = Etat.LIBRE;
        joueurs.clear();
    }

    private static void forcer(ServerLevel monde, boolean oui) {
        BlockPos c = stade.centre;
        for (int x = (c.getX() - stade.murX()) >> 4; x <= (c.getX() + stade.murX()) >> 4; x++)
            for (int z = (c.getZ() - stade.murZ()) >> 4; z <= (c.getZ() + stade.murZ()) >> 4; z++)
                monde.setChunkForced(x, z, oui);
    }

    private static int jeu(MinecraftServer s) {
        Objective o = s.getScoreboard().getObjective("bb");
        return o == null ? 0 : s.getScoreboard().getOrCreatePlayerScore("#jeu", o).getScore();
    }

    private static void dire(MinecraftServer s, String texte) {
        s.getPlayerList().broadcastSystemMessage(Component.literal(texte), false);
    }

    private static void commande(MinecraftServer s, String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c);
    }
}

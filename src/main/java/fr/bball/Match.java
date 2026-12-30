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
    private enum Etat { LIBRE, VOTE, CONSTRUCTION, COMPTE, JEU, FIN }
    private static final String RETOUR = "bballRetour";
    private static final int BLOCS_PAR_TICK = 1500;

    private static Etat etat = Etat.LIBRE;
    private static Stade stade;
    private static int mode, points, temps, sansBallon, paniers;
    private static List<Stade.Pose> aPoser;
    private static int index;
    /** joueur -> équipe ("bb_rouge", "bb_bleu" ou "" à l'entraînement) */
    private static final Map<UUID, String> joueurs = new LinkedHashMap<>();

    static boolean enJeu(ServerPlayer p) { return etat == Etat.JEU && joueurs.containsKey(p.getUUID()); }

    private static void recompenser(MinecraftServer s) {
        Objective o = s.getScoreboard().getObjective("bb_score");
        if (o == null) return;
        int r = s.getScoreboard().getOrCreatePlayerScore("Rouge", o).getScore();
        int b = s.getScoreboard().getOrCreatePlayerScore("Bleu", o).getScore();
        for (Map.Entry<UUID, String> j : joueurs.entrySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(j.getKey());
            if (p == null) continue;
            boolean gagne = j.getValue().equals("bb_rouge") ? r > b : b > r;
            int gain = Tenues.PAR_MATCH + (gagne ? Tenues.BONUS_VICTOIRE : 0);
            Stats.ajouter(p, Stats.MATCHS, 1);
            if (gagne) Stats.ajouter(p, Stats.VICTOIRES, 1);
            Stats.ajouter(p, Stats.JETONS, gain);
            p.sendSystemMessage(Component.literal("+" + gain + " jetons pour la boutique !"));
        }
    }

    static void demarrer(ServerPlayer demandeur, int taille, int max) {
        if (etat != Etat.LIBRE) {
            demandeur.sendSystemMessage(Component.literal("Un match est déjà en cours : appuie sur Échap puis Quitter."));
            return;
        }
        MinecraftServer s = demandeur.server;
        mode = taille;
        points = max;
        joueurs.clear();
        if (mode == 0) joueurs.put(demandeur.getUUID(), "");
        else choisirEquipes(s, demandeur);

        java.util.List<Integer> toutes = new ArrayList<>(List.of(0, 1, 2, 3, 4));
        java.util.Collections.shuffle(toutes);
        choix = new int[] {toutes.get(0), toutes.get(1), toutes.get(2)};
        votes.clear();
        temps = 300;
        etat = Etat.VOTE;
        for (UUID id : joueurs.keySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null) continue;
            Reseau.envoyer(p, new Reseau.Vote(choix[0], choix[1], choix[2]));
            p.sendSystemMessage(Component.literal("Vote pour la map (15 s) :"));
            for (int c : choix)
                p.sendSystemMessage(Component.literal("  [" + Stade.MAPS[c] + "]").withStyle(st -> st.withClickEvent(
                        new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,
                                "/basket vote " + c))));
        }
    }

    private static int[] choix = new int[3];
    private static final Map<UUID, Integer> votes = new LinkedHashMap<>();
    private static int scoreRouge, scoreBleu, totalEntrainement;

    static void voter(ServerPlayer p, int map) {
        if (etat != Etat.VOTE || !joueurs.containsKey(p.getUUID())) return;
        for (int c : choix)
            if (c == map) {
                votes.put(p.getUUID(), map);
                p.displayClientMessage(Component.literal("Ton vote : " + Stade.MAPS[map]), true);
            }
    }

    /** La map la plus votée gagne ; égalité (ou aucun vote) : tirage au sort. */
    private static void depouiller(MinecraftServer s) {
        List<Integer> premiers = new ArrayList<>();
        long max = -1;
        for (int c : choix) {
            long n = votes.values().stream().filter(v -> v == c).count();
            if (n > max) { max = n; premiers.clear(); }
            if (n == max) premiers.add(c);
        }
        int map = premiers.get(new java.util.Random().nextInt(premiers.size()));
        dire(s, "Map choisie : " + Stade.MAPS[map]);
        stade = new Stade(mode, map);
        ServerLevel monde = s.overworld();
        forcer(monde, true);
        aPoser = new ArrayList<>();
        if (monde.getBlockState(stade.temoin()).isAir()) {
            aPoser = stade.blocs();
            dire(s, "Construction du stade...");
        } else {
            stade.paniers(aPoser);
            stade.ecran(aPoser, 0, 0);
        }
        scoreRouge = scoreBleu = totalEntrainement = 0;
        index = 0;
        etat = Etat.CONSTRUCTION;
    }

    /** Envoie le score en haut de l'écran et met à jour les écrans du stade. */
    private static void afficher(MinecraftServer s) {
        int r = totalEntrainement, b = 0;
        if (mode != 0) {
            Objective o = s.getScoreboard().getObjective("bb_score");
            if (o == null) return;
            r = s.getScoreboard().getOrCreatePlayerScore("Rouge", o).getScore();
            b = s.getScoreboard().getOrCreatePlayerScore("Bleu", o).getScore();
        }
        if (r != scoreRouge || b != scoreBleu) {
            scoreRouge = r;
            scoreBleu = b;
            List<Stade.Pose> l = new ArrayList<>();
            stade.ecran(l, r, b);
            for (Stade.Pose pose : l) s.overworld().setBlock(pose.pos(), pose.etat(), 18);
        }
        for (UUID id : joueurs.keySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p != null) Reseau.envoyer(p, new Reseau.Score(r, b, mode));
        }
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
        if ((etat == Etat.JEU || etat == Etat.FIN) && s.getTickCount() % 10 == 0) afficher(s);
        switch (etat) {
            case VOTE -> {
                long presents = joueurs.keySet().stream().filter(id -> s.getPlayerList().getPlayer(id) != null).count();
                if (--temps <= 0 || votes.size() >= presents) depouiller(s);
            }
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
                sorties(s);
                regles(s);
                if (mode == 0) entrainement(s);
                else if (jeu(s) == 0) { recompenser(s); etat = Etat.FIN; temps = 100; }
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
        dernier = null;
        oublier();
        if (mode == 0) {
            dire(s, "Entraînement : tire autant que tu veux. Échap pour quitter.");
        } else {
            commande(s, "scoreboard players set Rouge bb_score 0");
            commande(s, "scoreboard players set Bleu bb_score 0");
            commande(s, "scoreboard players set #max bb " + points);
            commande(s, "scoreboard objectives modify bb_score displayname \"BASKET " + mode + "v" + mode + " (" + points + " pts)\"");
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

    /** Dernier joueur à avoir tenu le ballon. */
    private static UUID dernier;

    private static boolean dehors(double x, double z) {
        BlockPos c = stade.centre;
        return Math.abs(x - c.getX() - 0.5) > stade.demiLong + 0.5 || Math.abs(z - c.getZ() - 0.5) > stade.demiLarg + 0.5;
    }

    /** Sortie : un porteur hors des lignes, ou le ballon qui touche le sol ou les gradins dehors. */
    private static void sorties(MinecraftServer s) {
        ItemStack ballon = new ItemStack(Basket.BALLON.get());
        for (UUID id : joueurs.keySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null || !p.getInventory().contains(ballon)) continue;
            dernier = id;
            if (p.onGround() && dehors(p.getX(), p.getZ())) touche(s, p.getX(), p.getZ(), "SORTIE !");
            return;
        }
        BlockPos c = stade.centre;
        AABB zone = new AABB(c.getX() - stade.murX(), c.getY() - 2, c.getZ() - stade.murZ(),
                c.getX() + stade.murX() + 1, c.getY() + 20, c.getZ() + stade.murZ() + 1);
        for (net.minecraft.world.entity.Entity b : s.overworld().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, zone,
                e -> e instanceof BallonEntity || e instanceof ItemEntity i && i.getItem().is(Basket.BALLON.get()))) {
            if ((b.onGround() || b.getY() < c.getY() + 0.8) && dehors(b.getX(), b.getZ())) {
                touche(s, b.getX(), b.getZ(), "SORTIE !");
                return;
            }
        }
    }

    /** Le ballon va à l'adversaire le plus proche, replacé juste à l'intérieur de la ligne. */
    private static void touche(MinecraftServer s, double x, double z, String annonce) {
        BlockPos c = stade.centre;
        double cx = c.getX() + 0.5, cz = c.getZ() + 0.5;
        double tx = Math.max(cx - stade.demiLong + 1, Math.min(cx + stade.demiLong - 1, x));
        double tz = Math.max(cz - stade.demiLarg + 1, Math.min(cz + stade.demiLarg - 1, z));
        String fautive = dernier == null ? null : joueurs.get(dernier);
        ServerPlayer choisi = null;
        double mieux = Double.MAX_VALUE;
        for (Map.Entry<UUID, String> j : joueurs.entrySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(j.getKey());
            if (p == null || !p.isAlive() || (mode != 0 && j.getValue().equals(fautive))) continue;
            double d = p.distanceToSqr(tx, c.getY(), tz);
            if (d < mieux) { mieux = d; choisi = p; }
        }
        // personne en face : le joueur disponible reprend le ballon
        if (choisi == null && dernier != null) choisi = s.getPlayerList().getPlayer(dernier);
        if (choisi == null) return;
        commande(s, "clear @a bball:ballon");
        commande(s, "kill @e[type=item,nbt={Item:{id:\"bball:ballon\"}}]");
        commande(s, "kill @e[type=bball:ballon_lance]");
        choisi.teleportTo(s.overworld(), tx, c.getY(), tz, choisi.getYRot(), choisi.getXRot());
        choisi.getInventory().setItem(0, new ItemStack(Basket.BALLON.get()));
        dernier = choisi.getUUID();
        commande(s, "title @a actionbar \"" + annonce + "\"");
        oublier();
        commande(s, "execute at @a run playsound minecraft:block.note_block.bit master @p ~ ~ ~ 1 2");
    }

    /** Règles : reprise de dribble, marcher, 24 secondes. Relâcher R = arrêter le dribble. */
    private static UUID porteur;
    private static boolean aDribble, arrete;
    private static int dribbleTicks, chrono = 480;
    private static double px, pz, pas;
    private static String possession;

    private static void oublier() {
        porteur = null;
        possession = null;
        chrono = 480;
    }

    /** Panier ou cercle touché : les 24 secondes repartent. */
    static void chronoAZero() { chrono = 480; }

    private static void regles(MinecraftServer s) {
        ItemStack ballon = new ItemStack(Basket.BALLON.get());
        ServerPlayer p = null;
        for (UUID id : joueurs.keySet()) {
            ServerPlayer q = s.getPlayerList().getPlayer(id);
            if (q != null && q.getInventory().contains(ballon)) p = q;
        }
        if (p == null) porteur = null;
        if (possession == null && p == null) return;  // personne n'a encore le ballon

        if (p != null) {
            String equipe = joueurs.get(p.getUUID());
            if (!equipe.equals(possession)) { possession = equipe; chrono = 480; }
        }
        if (--chrono <= 0) {
            BlockPos c = stade.centre;
            touche(s, p == null ? c.getX() : p.getX(), p == null ? c.getZ() + stade.demiLarg : p.getZ(), "24 SECONDES !");
            return;
        }
        if (chrono % 20 == 0) commande(s, "title @a actionbar \"Chrono : " + chrono / 20 + " s\"");
        if (p == null) return;
        if (Dunk.SAUTS.containsKey(p.getUUID())) return;

        if (!p.getUUID().equals(porteur)) {  // nouveau porteur
            porteur = p.getUUID();
            aDribble = arrete = false;
            dribbleTicks = 0;
            pas = 0;
            px = p.getX();
            pz = p.getZ();
        }
        boolean tenu = !Reseau.SERVEUR.contains(p.getUUID()) || p.isUsingItem();
        if (tenu) {
            if (aDribble && !arrete) {
                arrete = true;
                p.displayClientMessage(Component.literal("Dribble arrêté : tire sans redribbler"), true);
            }
            pas += Math.hypot(p.getX() - px, p.getZ() - pz);
            if (pas > 3.5) { touche(s, p.getX(), p.getZ(), "MARCHER !"); return; }
        } else {
            if (arrete) { touche(s, p.getX(), p.getZ(), "REPRISE DE DRIBBLE !"); return; }
            if (++dribbleTicks > 10) aDribble = true;
            pas = 0;
        }
        px = p.getX();
        pz = p.getZ();
    }

    /** Fautes : frapper un adversaire sans ballon, ou un tireur. Frapper le porteur reste une interception. */
    @SubscribeEvent
    public static void faute(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (etat != Etat.JEU || mode == 0 || !(e.getEntity() instanceof ServerPlayer victime)
                || !(e.getSource().getEntity() instanceof ServerPlayer fautif)) return;
        String a = joueurs.get(fautif.getUUID()), b = joueurs.get(victime.getUUID());
        if (a == null || b == null || a.equals(b)) return;
        boolean porte = victime.getInventory().contains(new ItemStack(Basket.BALLON.get()));
        if (porte && !victime.isUsingItem()) return;
        e.setCanceled(true);
        MinecraftServer s = victime.server;
        commande(s, "clear @a bball:ballon");
        commande(s, "kill @e[type=item,nbt={Item:{id:\"bball:ballon\"}}]");
        commande(s, "kill @e[type=bball:ballon_lance]");
        victime.stopUsingItem();
        victime.getInventory().setItem(0, new ItemStack(Basket.BALLON.get()));
        dernier = victime.getUUID();
        oublier();
        commande(s, "title @a actionbar \"FAUTE ! Ballon à l'adversaire\"");
        commande(s, "execute at @a run playsound minecraft:block.note_block.bit master @p ~ ~ ~ 1 2");
    }

    static void panierEntrainement(int pts) {
        if (etat != Etat.JEU || mode != 0) return;
        paniers++;
        totalEntrainement += pts;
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
        for (UUID id : joueurs.keySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p != null) Reseau.envoyer(p, new Reseau.Score(0, 0, -1));
        }
        if (etat == Etat.VOTE) {
            joueurs.clear();
            etat = Etat.LIBRE;
            return;
        }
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
            t.put("inv", p.getInventory().save(new net.minecraft.nbt.ListTag()));
            p.getInventory().clearContent();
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
        if (t.contains("inv")) {
            p.getInventory().clearContent();
            p.getInventory().load(t.getList("inv", 10));
        }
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
            for (int map = 0; map < Stade.MAPS.length; map++) {
                stade = new Stade(m, map);
                forcer(e.getServer().overworld(), false);
            }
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

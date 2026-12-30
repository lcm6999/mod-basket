package fr.bball;

import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class AnimCorps {
    // temps, bras droit, coude, bras gauche, coude, jambe, genou, inclinaison, ecart du bras droit (degres)
    private static final float[][][] CHARGE = {
        {{0,-30,-60,-30,-50,0,0,0,0},{8,-55,-115,-55,-100,-35,70,0,0},{12,-100,-95,-90,-80,-20,40,0,0},{20,-105,-95,-92,-80,-20,40,0,0}},
        {{0,-30,-60,-30,-50,0,0,0,0},{9,-50,-110,-50,-95,-50,100,0,0},{20,-115,-110,-105,-90,-40,80,8,0}},
        {{0,-30,-60,-30,-50,0,0,0,0},{9,-20,-40,-60,-90,-30,60,0,35},{20,-15,-20,-70,-90,-30,60,0,60}}};
    private static final float[][][] LACHER = {
        {{0,-105,-95,-92,-80,-20,40,0,0},{3,-160,0,-120,-50,0,0,0,0},{10,-150,0,-70,-40,-10,20,0,0},{16,-145,0,-20,0,-25,50,0,0}},
        {{0,-115,-110,-105,-90,-40,80,8,0},{4,-165,-5,-130,-60,-35,25,22,0},{10,-160,0,-110,-50,-50,70,25,0},{18,-20,0,-10,0,-10,20,0,0}},
        {{0,-15,-20,-70,-90,-30,60,0,60},{4,0,0,-70,-85,-5,10,0,165},{10,0,-20,-60,-80,0,0,0,190},{18,-10,0,-10,0,-10,20,0,0}}};

    // dunk : mêmes colonnes, puis rotation et écart du bras gauche, jambe gauche, genou gauche
    private static final float[][] DUNK = {
        {0,-20,-40,-20,-40,-35,70,10,20,0,0,-35,70},     // appel
        {3,-90,-60,-60,-40,-70,100,0,10,-20,10,10,25},   // genou monté
        {7,-205,-70,-75,-30,-55,90,-10,15,-45,15,15,50}, // ballon armé derrière la tête
        {10,-185,-10,-60,-20,-40,70,4,5,-45,35,-10,40},
        {12,-105,-5,-35,-20,-20,40,22,0,-20,40,-20,50},  // smash
        {14,-165,0,-20,-10,-10,25,6,0,-10,20,0,35},      // accroché au cercle
        {17,-165,0,-20,-10,15,30,-6,0,-10,20,10,40},
        {20,-40,-20,-35,-30,-45,85,14,0,0,15,-35,75},    // réception
        {25,-10,-10,-10,-10,-5,10,0,0,0,0,-5,10}};
    private static final Map<UUID, Integer> DUNK_DEBUT = new HashMap<>();
    private static final Map<UUID, float[]> SPRINT = new HashMap<>();  // {avant, maintenant}

    private static class Etat { int style; int debut; boolean charge = true; }
    private static final Map<UUID, Etat> ETATS = new HashMap<>();
    private static boolean pousse = false, penche = false;

    private static final Map<UUID, Integer> BRAS = new HashMap<>();
    // bras tendus au-dessus de la tête (mêmes colonnes que le dunk)
    private static final float[] MUR = {0, -175, 0, -175, 0, -10, 25, 0, 8, 0, 8, -10, 25};

    static void grandir(UUID id, int niveau) {
        Taille.CLIENT.put(id, niveau);
        var monde = Minecraft.getInstance().level;
        var j = monde == null ? null : monde.getPlayerByUUID(id);
        if (j != null) j.refreshDimensions();
    }

    private static boolean agrandi = false;

    static void leverBras(UUID id) {
        var monde = Minecraft.getInstance().level;
        var j = monde == null ? null : monde.getPlayerByUUID(id);
        if (j != null) BRAS.put(id, j.tickCount);
    }

    static boolean tientBallon(Player j, InteractionHand main) {
        return j.getItemInHand(main).getItem() == Basket.BALLON.get();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var monde = Minecraft.getInstance().level;
        if (e.phase != TickEvent.Phase.END || monde == null) return;
        for (AbstractClientPlayer j : monde.players()) {
            suivreMain(j);
            UUID id = j.getUUID();
            Integer saut = DUNK_DEBUT.get(id);
            if (saut != null && (j.tickCount < saut || !Reseau.DUNKS.contains(id) && j.tickCount - saut > DUNK[DUNK.length - 1][0]))
                DUNK_DEBUT.remove(id);
            if (Reseau.DUNKS.contains(id)) DUNK_DEBUT.putIfAbsent(id, j.tickCount);
            float[] v = SPRINT.computeIfAbsent(id, k -> new float[2]);
            v[0] = v[1];  // passage progressif entre marche et sprint
            v[1] += ((court(j) && j.isSprinting() ? 1f : 0f) - v[1]) * 0.25f;
            if (CHANGE.containsKey(j.getUUID()) ? j.tickCount - CHANGE.get(j.getUUID()) == DUREE_CHANGE / 2
                    : dribble(j) && j.tickCount % 10 == 5)
                monde.playLocalSound(j.getX(), j.getY(), j.getZ(), net.minecraft.sounds.SoundEvents.SLIME_BLOCK_HIT,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 0.7f, false);
            boolean charge = j.isUsingItem() && j.getUseItem().getItem() == Basket.BALLON.get();
            Etat s = ETATS.get(j.getUUID());
            if (charge && (s == null || !s.charge)) {
                s = new Etat();
                s.style = j.getUsedItemHand() == InteractionHand.OFF_HAND ? 2 : j.isShiftKeyDown() ? 1 : 0;
                s.debut = j.tickCount;
                ETATS.put(j.getUUID(), s);
            } else if (!charge && s != null) {
                if (s.charge) {
                    s.charge = false;
                    s.debut = j.tickCount;
                } else {
                    float[][] k = LACHER[s.style];
                    if (j.tickCount - s.debut > k[k.length - 1][0]) ETATS.remove(j.getUUID());
                }
            }
        }
    }

    /** Degrés vers l'avant pendant la course. */
    static float inclinaison(float force, float sprint) { return 4 * force + 32 * sprint; }

    static boolean court(Player j) {
        return !Reseau.DUNKS.contains(j.getUUID()) && !ETATS.containsKey(j.getUUID()) && j.onGround() && !j.isPassenger() && !j.isCrouching()
                && !j.isSwimming() && j.walkAnimation.speed() > 0.15f;
    }

    private static final int DUREE_CHANGE = 8;
    private static final Map<UUID, Boolean> COTE = new HashMap<>();
    private static final Map<UUID, Integer> CHANGE = new HashMap<>();

    /** Avancement du passage d'une main à l'autre (0 à 1), ou -1 s'il n'y en a pas. */
    static float change(Player j, float partial) {
        Integer debut = CHANGE.get(j.getUUID());
        return debut == null ? -1f : Math.max(0f, Math.min(1f, (j.tickCount + partial - debut) / DUREE_CHANGE));
    }

    private static void suivreMain(AbstractClientPlayer j) {
        UUID id = j.getUUID();
        Integer debut = CHANGE.get(id);
        if (debut != null && (j.tickCount - debut >= DUREE_CHANGE || j.tickCount < debut)) CHANGE.remove(id);
        if (!tientBallon(j, InteractionHand.MAIN_HAND) && !tientBallon(j, InteractionHand.OFF_HAND)) {
            COTE.remove(id);
            CHANGE.remove(id);
            return;
        }
        boolean droite = dribbleADroite(j);
        Boolean avant = COTE.put(id, droite);
        if (avant != null && avant != droite) CHANGE.put(id, j.tickCount);
    }

    /** Le joueur dribble quand il tient le ballon au sol sans être en train de tirer. */
    static boolean dribble(Player j) {
        return !Reseau.DUNKS.contains(j.getUUID()) && !ETATS.containsKey(j.getUUID()) && j.onGround() && !j.isPassenger()
                && (Reseau.CLIENT.contains(j.getUUID()) || CHANGE.containsKey(j.getUUID()))
                && (tientBallon(j, InteractionHand.MAIN_HAND) || tientBallon(j, InteractionHand.OFF_HAND));
    }

    static boolean dribbleADroite(Player j) {
        return tientBallon(j, InteractionHand.MAIN_HAND) == (j.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
    }

    /** 1 = ballon dans la main, 0 = ballon au sol. Un rebond toutes les 10 ticks. */
    static float hauteurDribble(Player j, float partial) {
        return (float) Math.abs(Math.cos((j.tickCount + partial) * Math.PI / 10));
    }

    /** Pose actuelle du joueur, ou null s'il ne tire pas. */
    static float[] pose(Player j, float partial) {
        Integer saut = DUNK_DEBUT.get(j.getUUID());
        if (saut != null) return courbe(DUNK, Math.max(0, j.tickCount + partial - saut));
        if (Reseau.DUNKS.contains(j.getUUID())) return courbe(DUNK, 0);
        Integer bras = BRAS.get(j.getUUID());
        if (bras != null && j.tickCount >= bras && j.tickCount - bras < Contre.DUREE) return MUR;
        Etat s = ETATS.get(j.getUUID());
        if (s == null) return null;
        return courbe((s.charge ? CHARGE : LACHER)[s.style], Math.max(0, j.tickCount + partial - s.debut));
    }

    /** Courbe lisse (spline) entre les poses clés : la première colonne est le temps. */
    private static float[] courbe(float[][] k, float t) {
        int n = k[0].length;
        for (int i = 1; i < k.length; i++) {
            if (t > k[i][0]) continue;
            float duree = k[i][0] - k[i - 1][0], u = (t - k[i - 1][0]) / duree, u2 = u * u, u3 = u2 * u;
            float[] r = new float[n];
            for (int c = 1; c < n; c++)
                r[c] = (2 * u3 - 3 * u2 + 1) * k[i - 1][c] + (u3 - 2 * u2 + u) * duree * pente(k, i - 1, c)
                        + (-2 * u3 + 3 * u2) * k[i][c] + (u3 - u2) * duree * pente(k, i, c);
            return r;
        }
        return k[k.length - 1];
    }

    private static float pente(float[][] k, int i, int c) {
        if (i == 0 || i == k.length - 1) return 0;
        return (k[i + 1][c] - k[i - 1][c]) / (k[i + 1][0] - k[i - 1][0]);
    }

    /** 0 = marche, 1 = plein sprint. */
    static float sprint(Player j, float partial) {
        float[] v = SPRINT.get(j.getUUID());
        return v == null ? 0f : Mth.lerp(partial, v[0], v[1]);
    }

    private static void cacher(PlayerModel<?> m, boolean cache) {
        m.rightArm.skipDraw = cache; m.leftArm.skipDraw = cache;
        m.rightLeg.skipDraw = cache; m.leftLeg.skipDraw = cache;
        m.rightSleeve.skipDraw = cache; m.leftSleeve.skipDraw = cache;
        m.rightPants.skipDraw = cache; m.leftPants.skipDraw = cache;
    }

    private static void tete(PlayerModel<?> m, boolean cache) {
        m.head.skipDraw = cache; m.hat.skipDraw = cache;
        m.body.skipDraw = cache; m.jacket.skipDraw = cache;
    }

    private static void cacherBras(PlayerModel<?> m, boolean droite, boolean cache) {
        (droite ? m.rightArm : m.leftArm).skipDraw = cache;
        (droite ? m.rightSleeve : m.leftSleeve).skipDraw = cache;
    }

    @SubscribeEvent
    public static void avant(RenderPlayerEvent.Pre e) {
        Player j = e.getEntity();
        float taille = Taille.facteur(j);
        agrandi = taille > 1f;
        if (agrandi) {
            e.getPoseStack().pushPose();
            e.getPoseStack().scale(taille, taille, taille);
        }
        if (Tenues.porteUnSkin(j)) {  // le skin d'origine est caché : CoucheMembres dessine le skin acheté
            var m = e.getRenderer().getModel();
            cacher(m, true);
            tete(m, true);
        }
        float[] p = pose(j, e.getPartialTick());
        pousse = p != null;
        if (!pousse) {
            if (court(j)) {
                cacher(e.getRenderer().getModel(), true);
                // le buste penche en avant au sprint et le corps rebondit à chaque foulée
                float s2 = sprint(j, e.getPartialTick());
                float force = Math.min(1f, j.walkAnimation.speed(e.getPartialTick()));
                float phase = j.walkAnimation.position(e.getPartialTick()) * 0.6662f;
                penche = true;
                var ps = e.getPoseStack();
                ps.pushPose();
                float yaw = Mth.rotLerp(e.getPartialTick(), j.yBodyRotO, j.yBodyRot);
                ps.translate(0, 0.75 + Math.abs(Math.sin(phase)) * (0.03 + 0.07 * s2) * force, 0);
                ps.mulPose(Axis.YP.rotationDegrees(-yaw));
                ps.mulPose(Axis.XP.rotationDegrees(inclinaison(force, s2)));
                ps.mulPose(Axis.YP.rotationDegrees(yaw));
                ps.translate(0, -0.75, 0);
            } else if (dribble(j)) cacherBras(e.getRenderer().getModel(), dribbleADroite(j), true);
            return;
        }
        cacher(e.getRenderer().getModel(), true);
        var ps = e.getPoseStack();
        ps.pushPose();
        // le corps descend quand les genoux plient, pour garder les pieds au sol
        double a = Math.toRadians(p[5]), b = Math.toRadians(p[5] + p[6]);
        if (p.length == 9 || j.onGround()) ps.translate(0, -(12 - 6 * Math.cos(a) - 6 * Math.cos(b)) / 16.0 * 0.94, 0);
        float yaw = Mth.rotLerp(e.getPartialTick(), j.yBodyRotO, j.yBodyRot);
        ps.translate(0, 0.75, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.mulPose(Axis.XP.rotationDegrees(-p[7]));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.translate(0, -0.75, 0);
    }

    @SubscribeEvent
    public static void apres(RenderPlayerEvent.Post e) {
        var m = e.getRenderer().getModel();
        cacher(m, false);
        tete(m, false);
        if (penche) {
            penche = false;
            e.getPoseStack().popPose();
        }
        if (pousse) {
            pousse = false;
            e.getPoseStack().popPose();
        }
        if (agrandi) {
            agrandi = false;
            e.getPoseStack().popPose();
        }
    }
}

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

    private static class Etat { int style; int debut; boolean charge = true; }
    private static final Map<UUID, Etat> ETATS = new HashMap<>();
    private static boolean pousse = false, penche = false;

    static boolean tientBallon(Player j, InteractionHand main) {
        return j.getItemInHand(main).getItem() == Basket.BALLON.get();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var monde = Minecraft.getInstance().level;
        if (e.phase != TickEvent.Phase.END || monde == null) return;
        for (AbstractClientPlayer j : monde.players()) {
            suivreMain(j);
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
        if (Reseau.DUNKS.contains(j.getUUID())) return new float[] {0, -170, -10, -160, -20, -30, 80, 8, 0};
        Etat s = ETATS.get(j.getUUID());
        if (s == null) return null;
        float[][] k = (s.charge ? CHARGE : LACHER)[s.style];
        float t = Math.max(0, j.tickCount + partial - s.debut);
        for (int i = 1; i < k.length; i++) {
            if (t <= k[i][0]) {
                float u = (t - k[i - 1][0]) / (k[i][0] - k[i - 1][0]);
                u = u * u * (3 - 2 * u);
                float[] r = new float[9];
                for (int n = 0; n < 9; n++) r[n] = Mth.lerp(u, k[i - 1][n], k[i][n]);
                return r;
            }
        }
        return k[k.length - 1];
    }

    private static void cacher(PlayerModel<?> m, boolean cache) {
        m.rightArm.skipDraw = cache; m.leftArm.skipDraw = cache;
        m.rightLeg.skipDraw = cache; m.leftLeg.skipDraw = cache;
        m.rightSleeve.skipDraw = cache; m.leftSleeve.skipDraw = cache;
        m.rightPants.skipDraw = cache; m.leftPants.skipDraw = cache;
    }

    private static void cacherBras(PlayerModel<?> m, boolean droite, boolean cache) {
        (droite ? m.rightArm : m.leftArm).skipDraw = cache;
        (droite ? m.rightSleeve : m.leftSleeve).skipDraw = cache;
    }

    @SubscribeEvent
    public static void avant(RenderPlayerEvent.Pre e) {
        Player j = e.getEntity();
        float[] p = pose(j, e.getPartialTick());
        pousse = p != null;
        if (!pousse) {
            if (court(j)) {
                cacher(e.getRenderer().getModel(), true);
                if (j.isSprinting()) {  // le buste penche en avant pendant le sprint
                    penche = true;
                    var ps = e.getPoseStack();
                    ps.pushPose();
                    float yaw = Mth.rotLerp(e.getPartialTick(), j.yBodyRotO, j.yBodyRot);
                    ps.translate(0, 0.75, 0);
                    ps.mulPose(Axis.YP.rotationDegrees(-yaw));
                    ps.mulPose(Axis.XP.rotationDegrees(-12));
                    ps.mulPose(Axis.YP.rotationDegrees(yaw));
                    ps.translate(0, -0.75, 0);
                }
            } else if (dribble(j)) cacherBras(e.getRenderer().getModel(), dribbleADroite(j), true);
            return;
        }
        cacher(e.getRenderer().getModel(), true);
        var ps = e.getPoseStack();
        ps.pushPose();
        // le corps descend quand les genoux plient, pour garder les pieds au sol
        double a = Math.toRadians(p[5]), b = Math.toRadians(p[5] + p[6]);
        ps.translate(0, -(12 - 6 * Math.cos(a) - 6 * Math.cos(b)) / 16.0 * 0.94, 0);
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
        if (penche) {
            penche = false;
            e.getPoseStack().popPose();
        }
        if (!pousse) return;
        pousse = false;
        e.getPoseStack().popPose();
    }
}

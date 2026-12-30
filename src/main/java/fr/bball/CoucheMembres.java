package fr.bball;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Redessine les bras et les jambes en deux morceaux, avec le skin du joueur. */
public class CoucheMembres extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final ModelPart brasD, brasG, mancheD, mancheG, jambeD, jambeG, pantD, pantG;

    public CoucheMembres(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean fin) {
        super(parent);
        int w = fin ? 3 : 4;
        float py = fin ? 2.5f : 2f;
        brasD = bras(40, 16, fin ? -2 : -3, w, -5, py, 0f);
        brasG = bras(32, 48, -1, w, 5, py, 0f);
        mancheD = bras(40, 32, fin ? -2 : -3, w, -5, py, 0.25f);
        mancheG = bras(48, 48, -1, w, 5, py, 0.25f);
        jambeD = jambe(0, 16, -1.9f, 0f);
        jambeG = jambe(16, 48, 1.9f, 0f);
        pantD = jambe(0, 32, -1.9f, 0.25f);
        pantG = jambe(0, 48, 1.9f, 0.25f);
    }

    private static ModelPart bras(int u, int v, float x, int w, float px, float py, float gonfle) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition haut = mesh.getRoot().addOrReplaceChild("haut", CubeListBuilder.create().texOffs(u, v)
                .addBox(x, -2, -2, w, 6, 4, new CubeDeformation(gonfle)), PartPose.offset(px, py, 0));
        haut.addOrReplaceChild("bas", CubeListBuilder.create().texOffs(u, v + 6)
                .addBox(-w / 2f, 0, -2, w, 6, 4, new CubeDeformation(gonfle)), PartPose.offset(x + w / 2f, 4, 0));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("haut");
    }

    private static ModelPart jambe(int u, int v, float px, float gonfle) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition haut = mesh.getRoot().addOrReplaceChild("haut", CubeListBuilder.create().texOffs(u, v)
                .addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(gonfle)), PartPose.offset(px, 12, 0));
        haut.addOrReplaceChild("bas", CubeListBuilder.create().texOffs(u, v + 6)
                .addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(gonfle)), PartPose.offset(0, 6, 0));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("haut");
    }

    private static void plier(ModelPart m, float haut, float bas, float tourne, float ecart) {
        float r = (float) Math.PI / 180f;
        m.xRot = haut * r;
        m.yRot = tourne * r;
        m.zRot = ecart * r;
        m.getChild("bas").xRot = bas * r;
    }

    private void courir(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer j, float partial) {
        float phase = j.walkAnimation.position(partial) * 0.6662f;
        float force = Math.min(1f, j.walkAnimation.speed(partial));
        int o = LivingEntityRenderer.getOverlayCoords(j, 0f);
        boolean dribble = AnimCorps.dribble(j);
        float s = AnimCorps.sprint(j, partial);
        for (boolean droite : new boolean[] {true, false}) {
            float a = droite ? phase : phase + (float) Math.PI;
            // la cuisse balance, le genou plie quand la jambe revient vers l'avant
            // au sprint : foulée plus grande, talon qui remonte vers les fesses
            float cuisse = Mth.lerp(s, (float) Math.cos(a) * 42, (float) Math.cos(a) * 58 - 8) * force
                    - AnimCorps.inclinaison(force, s);  // les jambes restent sous le corps
            // au sprint : genou qui monte haut devant et talon qui remonte sous les fesses
            float leve = Math.max(0, (float) Math.sin(a));
            float retour = Math.max(0, (float) Math.sin(a + 0.6f));
            float genou = Mth.lerp(s, 10 + leve * leve * 30 + leve * 40, 20 + retour * 105) * force;
            membre(ps, buf, light, o, j, droite ? jambeD : jambeG, droite ? pantD : pantG,
                    droite ? PlayerModelPart.RIGHT_PANTS_LEG : PlayerModelPart.LEFT_PANTS_LEG, cuisse, genou, 0);
            boolean ballon = AnimCorps.tientBallon(j, InteractionHand.MAIN_HAND) || AnimCorps.tientBallon(j, InteractionHand.OFF_HAND);
            boolean porteur = ballon && AnimCorps.dribbleADroite(j) == droite;
            if (porteur && dribble) continue;  // ce bras-là est dessiné par le dribble
            // les bras vont à l'opposé des jambes, coudes pliés
            float epaule = porteur ? -35 - 10 * s : Mth.lerp(s, (float) -Math.cos(a) * 38, (float) -Math.cos(a) * 68 + 8) * force
                    - 0.6f * AnimCorps.inclinaison(force, s);
            float coude = porteur ? -60 : Mth.lerp(s, -15 - 30 * force, -95 - 20 * (float) Math.cos(a));
            float ecart = (droite ? 1 : -1) * (3 + 5 * s);
            ModelPart bras = droite ? brasD : brasG;
            membre(ps, buf, light, o, j, bras, droite ? mancheD : mancheG,
                    droite ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE, epaule, coude, ecart);
            if (porteur) {
                ps.pushPose();
                bras.translateAndRotate(ps);
                bras.getChild("bas").translateAndRotate(ps);
                ps.translate(0, 8 / 16f, -2 / 16f);
                ps.scale(0.7f, 0.7f, 0.7f);
                Minecraft.getInstance().getItemRenderer().renderStatic(j, new ItemStack(Basket.BALLON.get()),
                        ItemDisplayContext.NONE, false, ps, buf, j.level(), light, OverlayTexture.NO_OVERLAY, j.getId());
                ps.popPose();
            }
        }
        if (dribble) dribbler(ps, buf, light, j, partial);
    }

    private static void membre(PoseStack ps, MultiBufferSource buf, int light, int o, AbstractClientPlayer j,
                               ModelPart peau, ModelPart habit, PlayerModelPart partie, float haut, float bas, float ecart) {
        plier(peau, haut, bas, 0, ecart);
        plier(habit, haut, bas, 0, ecart);
        // demandé à chaque membre : dessiner le ballon entre-temps ferme le tampon précédent
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(peau(j)));
        peau.render(ps, vc, light, o);
        if (j.isModelPartShown(partie)) habit.render(ps, vc, light, o);
    }

    private void dribbler(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer j, float partial) {
        boolean droite = AnimCorps.dribbleADroite(j);
        float h = AnimCorps.hauteurDribble(j, partial);
        float u = AnimCorps.change(j, partial);
        float x = droite ? -7 : 7;
        if (u >= 0) {  // le ballon part de l'autre main, rebondit au milieu et remonte
            h = Math.abs((float) Math.cos(Math.PI * u));
            x = -x + 2 * x * u;
        }
        ModelPart bras = droite ? brasD : brasG;
        ModelPart manche = droite ? mancheD : mancheG;
        plier(bras, -20 - 25 * h, -25 - 30 * h, 0, 0);
        plier(manche, -20 - 25 * h, -25 - 30 * h, 0, 0);
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(peau(j)));
        int o = LivingEntityRenderer.getOverlayCoords(j, 0f);
        bras.render(ps, vc, light, o);
        if (j.isModelPartShown(droite ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE))
            manche.render(ps, vc, light, o);
        ps.pushPose();
        // repère du modèle : y vers le bas, les pieds sont à y = 1.5
        ps.translate(x / 16f, 1.3f - 0.5f * h, -8 / 16f);
        ps.scale(0.7f, 0.7f, 0.7f);
        Minecraft.getInstance().getItemRenderer().renderStatic(j, new ItemStack(Basket.BALLON.get()), ItemDisplayContext.NONE, false, ps,
                buf, j.level(), light, OverlayTexture.NO_OVERLAY, j.getId());
        ps.popPose();
    }

    /** Skin acheté : redessine les parties normales du joueur avec la texture choisie. */
    private void corps(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer j, float partial) {
        var m = getParentModel();
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(peau(j)));
        int o = LivingEntityRenderer.getOverlayCoords(j, 0f);
        java.util.List<ModelPart> parties = new java.util.ArrayList<>(java.util.List.of(m.head, m.body));
        if (AnimCorps.pose(j, partial) == null && !AnimCorps.court(j)) {
            parties.add(m.rightLeg);
            parties.add(m.leftLeg);
            boolean dribble = AnimCorps.dribble(j), droite = dribble && AnimCorps.dribbleADroite(j);
            if (!dribble || !droite) parties.add(m.rightArm);
            if (!dribble || droite) parties.add(m.leftArm);
        }
        for (ModelPart partie : parties) {
            boolean cache = partie.skipDraw;
            partie.skipDraw = false;
            partie.render(ps, vc, light, o);
            partie.skipDraw = cache;
        }
    }

    private static net.minecraft.resources.ResourceLocation peau(AbstractClientPlayer j) {
        int[] t = Tenues.CLIENT.get(j.getUUID());
        return t == null || t[0] == 0 ? j.getSkinTextureLocation()
                : new net.minecraft.resources.ResourceLocation("bball", "textures/skins/" + t[0] + ".png");
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer j, float a, float b,
                       float partial, float age, float tete, float pitch) {
        if (j.isInvisible()) return;
        if (Tenues.porteUnSkin(j)) corps(ps, buf, light, j, partial);
        float[] p = AnimCorps.pose(j, partial);
        if (p != null) {
            // le dunk a des colonnes en plus pour le bras et la jambe gauches
            boolean dunk = p.length > 9;
            float tourne = dunk ? p[9] : 35, ecart = dunk ? -p[10] : 0;
            float jg = dunk ? p[11] : p[5], gg = dunk ? p[12] : p[6];
            plier(brasD, p[1], p[2], 0, p[8]);
            plier(brasG, p[3], p[4], tourne, ecart);
            plier(jambeD, p[5], p[6], 0, 0);
            plier(jambeG, jg, gg, 0, 0);
            plier(mancheD, p[1], p[2], 0, p[8]);
            plier(mancheG, p[3], p[4], tourne, ecart);
            plier(pantD, p[5], p[6], 0, 0);
            plier(pantG, jg, gg, 0, 0);
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(peau(j)));
            int o = LivingEntityRenderer.getOverlayCoords(j, 0f);
            for (ModelPart m : new ModelPart[] {brasD, brasG, jambeD, jambeG}) m.render(ps, vc, light, o);
            if (j.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE)) mancheD.render(ps, vc, light, o);
            if (j.isModelPartShown(PlayerModelPart.LEFT_SLEEVE)) mancheG.render(ps, vc, light, o);
            if (j.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG)) pantD.render(ps, vc, light, o);
            if (j.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG)) pantG.render(ps, vc, light, o);
        }
        if (p == null && AnimCorps.court(j)) {
            courir(ps, buf, light, j, partial);
            return;
        }
        if (p == null && AnimCorps.dribble(j)) {
            dribbler(ps, buf, light, j, partial);
            return;
        }
        for (InteractionHand main : InteractionHand.values()) {
            if (!AnimCorps.tientBallon(j, main)) continue;
            boolean droite = (main == InteractionHand.MAIN_HAND) == (j.getMainArm() == HumanoidArm.RIGHT);
            ps.pushPose();
            if (p != null) {
                ModelPart m = droite ? brasD : brasG;
                m.translateAndRotate(ps);
                m.getChild("bas").translateAndRotate(ps);
                ps.translate(0, 8 / 16f, -2 / 16f);
            } else {
                (droite ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(ps);
                ps.translate((droite ? -1 : 1) / 16f, 11 / 16f, -3 / 16f);
            }
            ps.scale(0.7f, 0.7f, 0.7f);
            Minecraft.getInstance().getItemRenderer().renderStatic(j, new ItemStack(Basket.BALLON.get()), ItemDisplayContext.NONE, false, ps,
                    buf, j.level(), light, OverlayTexture.NO_OVERLAY, j.getId());
            ps.popPose();
        }
    }
}

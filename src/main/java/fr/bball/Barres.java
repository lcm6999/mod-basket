package fr.bball;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Barre de force (à gauche), barre de sprint (à droite) et sprint deux fois plus rapide. */
@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class Barres {
    private static final UUID BONUS = UUID.fromString("7c1f0c52-9a0e-4f0b-9a3b-2d5e6b1a4c11");
    private static final int MAX = 120;  // 6 secondes de sprint
    private static int energie = MAX;
    private static boolean epuise = false;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        var j = mc.player;
        if (e.phase != TickEvent.Phase.END || j == null || mc.isPaused()) return;
        var vitesse = j.getAttribute(Attributes.MOVEMENT_SPEED);
        if (vitesse == null) return;
        boolean stade = UneCase.dansStade(j);
        boolean sprint = stade && j.isSprinting() && !epuise;
        if (sprint) {
            if (--energie <= 0) epuise = true;
        } else if (energie < MAX) energie++;
        if (energie >= MAX / 4) epuise = false;
        if (stade && epuise) j.setSprinting(false);
        // +100 % par-dessus le sprint normal
        if (sprint && vitesse.getModifier(BONUS) == null)
            vitesse.addTransientModifier(new AttributeModifier(BONUS, "sprint basket", 1.0,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        else if (!sprint && vitesse.getModifier(BONUS) != null) vitesse.removeModifier(BONUS);
    }

    @SubscribeEvent
    public static void dessiner(RenderGuiOverlayEvent.Post e) {
        var j = Minecraft.getInstance().player;
        if (j == null || e.getOverlay() != VanillaGuiOverlay.CROSSHAIR.type()) return;
        var g = e.getGuiGraphics();
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        var score = Reseau.score;
        if (score.mode() >= 0) {  // le score en haut de l'écran
            var police = Minecraft.getInstance().font;
            g.fill(cx - 80, 4, cx + 80, 22, 0xD0101018);
            if (score.mode() == 0)
                g.drawCenteredString(police, "ENTRAÎNEMENT : " + score.rouge() + " pts", cx, 9, 0xFFFFFFFF);
            else {
                g.drawCenteredString(police, "ROUGE  " + score.rouge(), cx - 40, 9, 0xFFFF5050);
                g.drawCenteredString(police, "-", cx, 9, 0xFFFFFFFF);
                g.drawCenteredString(police, score.bleu() + "  BLEU", cx + 40, 9, 0xFF5090FF);
            }
        }
        if (j.isUsingItem() && j.getUseItem().getItem() == Basket.BALLON.get())
            barre(g, cx - 60, cy, Math.min(j.getTicksUsingItem() / 20f, 1f), 0xFFFF8C1A);
        if (UneCase.dansStade(j))
            barre(g, cx + 52, cy, energie / (float) MAX, epuise ? 0xFFD03030 : 0xFF30C8FF);
    }

    private static void barre(GuiGraphics g, int x, int cy, float plein, int couleur) {
        g.fill(x, cy - 10, x + 8, cy + 60, 0xC0000000);
        int h = Math.round(68 * plein);
        g.fill(x + 1, cy + 59 - h, x + 7, cy + 59, couleur);
    }
}

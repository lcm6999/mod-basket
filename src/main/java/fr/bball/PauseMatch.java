package fr.bball;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** La fenêtre d'Échap pendant un match : reprendre ou quitter. */
public class PauseMatch extends Screen {
    PauseMatch() { super(Component.literal("Match en pause")); }

    @Override
    protected void init() {
        int x = width / 2 - 75, y = height / 2 - 22;
        addRenderableWidget(Button.builder(Component.literal("Reprendre"), b -> onClose())
                .bounds(x, y, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Quitter"), b -> confirmer())
                .bounds(x, y + 26, 150, 20).build());
    }

    private void confirmer() {
        minecraft.setScreen(new ConfirmScreen(oui -> {
            if (!oui) { minecraft.setScreen(this); return; }
            minecraft.setScreen(null);
            if (minecraft.player != null) minecraft.player.connection.sendCommand("basket quitter");
            MenuEvents.ouvrirBientot();  // retour au menu avec JOUER
        }, Component.literal("Êtes-vous sûr de vouloir quitter ?"), Component.literal("Le match sera terminé."),
                Component.literal("Oui, quitter"), Component.literal("Non")));
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 45, 0xFFFFFF);
        super.render(g, sx, sy, partial);
    }

    @Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
    public static class Ouverture {
        @SubscribeEvent
        public static void echap(ScreenEvent.Opening e) {
            var j = Minecraft.getInstance().player;
            if (j != null && UneCase.dansStade(j) && e.getNewScreen() instanceof PauseScreen)
                e.setNewScreen(new PauseMatch());
        }
    }
}

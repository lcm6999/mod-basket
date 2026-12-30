package fr.bball;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Vote pour l'une des trois maps tirées au sort. */
public class VoteEcran extends Screen {
    private final int[] choix;
    private final long fin = System.currentTimeMillis() + 15000;

    private VoteEcran(int[] choix) {
        super(Component.literal("Vote pour la map"));
        this.choix = choix;
    }

    static void ouvrir(Reseau.Vote v) {
        Minecraft.getInstance().setScreen(new VoteEcran(new int[] {v.a(), v.b(), v.c()}));
    }

    @Override
    protected void init() {
        for (int i = 0; i < 3; i++) {
            int map = choix[i];
            addRenderableWidget(Button.builder(Component.literal(Stade.MAPS[map]), b -> {
                minecraft.player.connection.sendCommand("basket vote " + map);
                onClose();
            }).bounds(width / 2 - 110, height / 2 - 36 + i * 28, 220, 22).build());
        }
    }

    @Override
    public void tick() {
        if (System.currentTimeMillis() > fin) onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        long reste = Math.max(0, (fin - System.currentTimeMillis()) / 1000);
        g.drawCenteredString(font, "Vote pour la map (" + reste + " s)", width / 2, height / 2 - 60, 0xFFFFC21E);
        super.render(g, mx, my, partial);
    }

    @Override public boolean isPauseScreen() { return false; }
}

package fr.bball;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Dans un stade : E, molette et touches 2 à 9 bloqués, barre d'une seule case. */
@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class UneCaseClient {
    private static boolean actif() {
        var j = Minecraft.getInstance().player;
        return j != null && UneCase.dansStade(j);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START || !actif()) return;
        var o = Minecraft.getInstance().options;
        while (o.keyInventory.consumeClick()) {}
        for (int i = 1; i < 9; i++) while (o.keyHotbarSlots[i].consumeClick()) {}
        Minecraft.getInstance().player.getInventory().selected = 0;
    }

    @SubscribeEvent
    public static void ecran(ScreenEvent.Opening e) {
        if (actif() && e.getNewScreen() instanceof InventoryScreen) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void molette(InputEvent.MouseScrollingEvent e) {
        if (actif() && Minecraft.getInstance().screen == null) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void barre(RenderGuiOverlayEvent.Pre e) {
        if (!actif() || e.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        e.setCanceled(true);
        var mc = Minecraft.getInstance();
        var g = e.getGuiGraphics();
        int x = g.guiWidth() / 2 - 11, y = g.guiHeight() - 23;
        caseHud(g, x, y, mc.player.getInventory().getItem(0));
        caseHud(g, x - 28, y, mc.player.getOffhandItem());
        if (UneCase.ballonAGauche(mc.player)) {
            g.fill(x + 2, y + 2, x + 20, y + 20, 0xC0000000);
            g.drawCenteredString(mc.font, "X", x + 11, y + 7, 0xFFFF4040);
        }
    }

    private static void caseHud(net.minecraft.client.gui.GuiGraphics g, int x, int y, net.minecraft.world.item.ItemStack objet) {
        g.fill(x, y, x + 22, y + 22, 0xFFFFFFFF);
        g.fill(x + 2, y + 2, x + 20, y + 20, 0xFF202020);
        g.renderItem(objet, x + 3, y + 3);
    }
}

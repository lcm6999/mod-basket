package fr.bball;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Vue à la 3e personne obligatoire, avec un viseur pour tirer. */
@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class Vue {
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (Reglages.vue3e && mc.player != null && mc.options.getCameraType() == CameraType.FIRST_PERSON)
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    @SubscribeEvent
    public static void viseur(RenderGuiOverlayEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!Reglages.viseur || e.getOverlay() != VanillaGuiOverlay.CROSSHAIR.type() || mc.player == null
                || mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) return;
        var g = e.getGuiGraphics();
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        g.fill(x - 5, y, x + 6, y + 1, 0xFFFFFFFF);
        g.fill(x, y - 5, x + 1, y + 6, 0xFFFFFFFF);
    }
}

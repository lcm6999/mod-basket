package fr.bball;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** La touche V lance le saut vers le cercle. */
@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class DunkClient {
    private static Vec3 depart, arrivee;
    private static int temps;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        var j = mc.player;
        if (e.phase != TickEvent.Phase.START || j == null || mc.isPaused()) return;
        boolean appui = MenuEvents.DUNK.consumeClick();
        if (depart == null) {
            if (!appui || mc.screen != null || !j.onGround()) return;
            var pos = Dunk.panierProche(j);
            if (pos == null) return;
            Vec3 c = Dunk.cercle(j.level(), pos);
            Vec3 recul = new Vec3(j.getX() - c.x, 0, j.getZ() - c.z).normalize().scale(0.75);
            depart = j.position();
            arrivee = new Vec3(c.x + recul.x, c.y - 1.75, c.z + recul.z);
            temps = 0;
            Reseau.CANAL.sendToServer(new Reseau.Saut(j.getUUID(), true));
        }
        temps++;
        if (temps > Dunk.DUREE + 4) { depart = null; return; }
        if (temps > Dunk.DUREE) {  // petit temps accroché au cercle
            j.setDeltaMovement(Vec3.ZERO);
            return;
        }
        double u = temps / (double) Dunk.DUREE;
        Vec3 but = new Vec3(depart.x + (arrivee.x - depart.x) * u,
                depart.y + (arrivee.y - depart.y) * Math.sin(u * Math.PI / 2) + 0.45 * Math.sin(u * Math.PI),
                depart.z + (arrivee.z - depart.z) * u);
        j.setDeltaMovement(but.subtract(j.position()));
    }
}

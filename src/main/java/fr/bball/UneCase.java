package fr.bball;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Une seule case dans les stades ; ballon à gauche = main droite inutilisable. */
@Mod.EventBusSubscriber(modid = "bball")
public class UneCase {
    static boolean dansStade(Player j) {
        return !j.isCreative() && !j.isSpectator() && j.getY() >= 195 && j.getY() <= 225
                && j.getX() >= 19950 && j.getX() <= 20650 && j.getZ() >= 30950 && j.getZ() <= 31850;
    }

    static boolean ballonAGauche(Player j) { return j.getOffhandItem().is(Basket.BALLON.get()); }

    private static void bloquer(net.minecraftforge.event.entity.player.PlayerInteractEvent e) {
        if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && ballonAGauche(e.getEntity()) && e.isCancelable())
            e.setCanceled(true);
    }

    @SubscribeEvent
    public static void objet(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem e) { bloquer(e); }
    @SubscribeEvent
    public static void bloc(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) { bloquer(e); }
    @SubscribeEvent
    public static void entite(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) { bloquer(e); }
    @SubscribeEvent
    public static void casser(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) {
        if (ballonAGauche(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.level().isClientSide) return;
        if (dansStade(e.player)) e.player.getInventory().selected = 0;
    }
}

package fr.bball;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Clic gauche sur le porteur : on lui prend le ballon. */
@Mod.EventBusSubscriber(modid = "bball")
public class Vol {
    /** Le joueur qui vient de se faire prendre le ballon attend 2 secondes avant de le reprendre. */
    private static final Map<UUID, Integer> ATTENTE = new HashMap<>();

    @SubscribeEvent
    public static void prendre(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer voleur) || !(e.getTarget() instanceof ServerPlayer porteur)) return;
        ItemStack ballon = new ItemStack(Basket.BALLON.get());
        // un tireur ou un dunkeur ne se fait pas voler (frapper un tireur reste une faute)
        if (!porteur.getInventory().contains(ballon) || porteur.isUsingItem()
                || Dunk.SAUTS.containsKey(porteur.getUUID())) return;
        if (voleur.getTeam() != null && voleur.getTeam() == porteur.getTeam()) return;
        e.setCanceled(true);
        int maintenant = voleur.server.getTickCount();
        Integer fin = ATTENTE.get(voleur.getUUID());
        if (fin != null && maintenant < fin && fin - maintenant <= 40) return;
        if (voleur.getInventory().contains(ballon) || !voleur.getInventory().getItem(0).isEmpty()) return;
        var inv = porteur.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(Basket.BALLON.get())) inv.setItem(i, ItemStack.EMPTY);
        voleur.getInventory().setItem(0, ballon);
        voleur.getInventory().selected = 0;
        ATTENTE.put(porteur.getUUID(), maintenant + 40);
        voleur.displayClientMessage(Component.literal("Ballon volé !"), true);
        voleur.level().playSound(null, voleur.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1f, 0.8f);
    }
}

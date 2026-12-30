package fr.bball;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class AnimCorps {
    private static final ResourceLocation COUCHE = new ResourceLocation("bball", "corps");
    private static final java.util.Map<UUID, String> EN_CHARGE = new java.util.HashMap<>();

    static void enregistrer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(COUCHE, 42, joueur -> new ModifierLayer<IAnimation>());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var monde = Minecraft.getInstance().level;
        if (e.phase != TickEvent.Phase.END || monde == null) return;
        for (AbstractClientPlayer j : monde.players()) {
            boolean charge = j.isUsingItem() && j.getUseItem().getItem() == Basket.BALLON.get();
            if (charge && !EN_CHARGE.containsKey(j.getUUID())) {
                String style = j.getUsedItemHand() == net.minecraft.world.InteractionHand.OFF_HAND ? "kareem"
                        : j.isShiftKeyDown() ? "jordan" : "curry";
                EN_CHARGE.put(j.getUUID(), style);
                jouer(j, "charge_" + style);
            } else if (!charge && EN_CHARGE.containsKey(j.getUUID())) {
                jouer(j, "lacher_" + EN_CHARGE.remove(j.getUUID()));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void jouer(AbstractClientPlayer j, String nom) {
        var couche = (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(j).get(COUCHE);
        var anim = PlayerAnimationRegistry.getAnimation(new ResourceLocation("bball", nom));
        if (couche != null && anim != null) couche.setAnimation(new KeyframeAnimationPlayer(anim));
    }
}

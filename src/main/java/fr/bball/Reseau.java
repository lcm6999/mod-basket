package fr.bball;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Dit au serveur, puis aux autres joueurs, qui appuie sur la touche dribble. */
@Mod.EventBusSubscriber(modid = "bball")
public class Reseau {
    record Dribble(UUID joueur, boolean actif) {}

    static final Set<UUID> SERVEUR = new HashSet<>();
    static final Set<UUID> CLIENT = new HashSet<>();
    static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("bball", "reseau"), () -> "1", "1"::equals, "1"::equals);

    static void enregistrer() {
        CANAL.registerMessage(0, Dribble.class,
                (m, buf) -> { buf.writeUUID(m.joueur()); buf.writeBoolean(m.actif()); },
                buf -> new Dribble(buf.readUUID(), buf.readBoolean()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> {
                        if (c.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
                            ServerPlayer p = c.getSender();
                            if (p == null) return;
                            if (m.actif()) SERVEUR.add(p.getUUID()); else SERVEUR.remove(p.getUUID());
                            CANAL.send(PacketDistributor.ALL.noArg(), new Dribble(p.getUUID(), m.actif()));
                        } else {
                            if (m.actif()) CLIENT.add(m.joueur()); else CLIENT.remove(m.joueur());
                        }
                    });
                    c.setPacketHandled(true);
                });
    }

    @SubscribeEvent
    public static void depart(PlayerEvent.PlayerLoggedOutEvent e) {
        SERVEUR.remove(e.getEntity().getUUID());
        CANAL.send(PacketDistributor.ALL.noArg(), new Dribble(e.getEntity().getUUID(), false));
    }
}

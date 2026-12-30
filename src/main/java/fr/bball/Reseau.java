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
    record Saut(UUID joueur, boolean actif) {}
    static final Set<UUID> DUNKS = new HashSet<>();  // côté client, pour l'animation

    static final Set<UUID> SERVEUR = new HashSet<>();
    static final Set<UUID> CLIENT = new HashSet<>();
    static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("bball", "reseau"), () -> "1", "1"::equals, "1"::equals);

    record Fiche(int[] valeurs) {}
    record Passer() {}
    record Grand(UUID joueur, int niveau) {}
    record Tenue(UUID joueur, int skin, int balle) {}
    record Lever() {}
    record Bras(UUID joueur) {}
    record Vote(int a, int b, int c) {}
    record Score(int rouge, int bleu, int mode) {}
    /** Côté client : dernier score reçu (mode -1 = pas de match). */
    static Score score = new Score(0, 0, -1);

    static void envoyer(ServerPlayer p, Object message) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> p), message);
    }

    static void enregistrer() {
        CANAL.registerMessage(4, Fiche.class,
                (m, buf) -> buf.writeVarIntArray(m.valeurs()),
                buf -> new Fiche(buf.readVarIntArray()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> Stats.client = m.valeurs());
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(5, Passer.class,
                (m, buf) -> {},
                buf -> new Passer(),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> { if (c.getSender() != null) Passe.faire(c.getSender()); });
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(6, Lever.class,
                (m, buf) -> {},
                buf -> new Lever(),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> { if (c.getSender() != null) Contre.lever(c.getSender()); });
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(7, Bras.class,
                (m, buf) -> buf.writeUUID(m.joueur()),
                buf -> new Bras(buf.readUUID()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                            net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> AnimCorps.leverBras(m.joueur())));
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(8, Tenue.class,
                (m, buf) -> { buf.writeUUID(m.joueur()); buf.writeInt(m.skin()); buf.writeInt(m.balle()); },
                buf -> new Tenue(buf.readUUID(), buf.readInt(), buf.readInt()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                            net.minecraftforge.api.distmarker.Dist.CLIENT,
                            () -> () -> Tenues.CLIENT.put(m.joueur(), new int[] {m.skin(), m.balle()})));
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(9, Grand.class,
                (m, buf) -> { buf.writeUUID(m.joueur()); buf.writeInt(m.niveau()); },
                buf -> new Grand(buf.readUUID(), buf.readInt()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                            net.minecraftforge.api.distmarker.Dist.CLIENT,
                            () -> () -> AnimCorps.grandir(m.joueur(), m.niveau())));
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(2, Vote.class,
                (m, buf) -> { buf.writeInt(m.a()); buf.writeInt(m.b()); buf.writeInt(m.c()); },
                buf -> new Vote(buf.readInt(), buf.readInt(), buf.readInt()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                            net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> VoteEcran.ouvrir(m)));
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(3, Score.class,
                (m, buf) -> { buf.writeInt(m.rouge()); buf.writeInt(m.bleu()); buf.writeInt(m.mode()); },
                buf -> new Score(buf.readInt(), buf.readInt(), buf.readInt()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> {
                        boolean fini = score.mode() >= 0 && m.mode() < 0;
                        score = m;
                        if (fini) net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                                net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> MenuEvents.ouvrirBientot());
                    });
                    c.setPacketHandled(true);
                });
        CANAL.registerMessage(1, Saut.class,
                (m, buf) -> { buf.writeUUID(m.joueur()); buf.writeBoolean(m.actif()); },
                buf -> new Saut(buf.readUUID(), buf.readBoolean()),
                (m, ctx) -> {
                    var c = ctx.get();
                    c.enqueueWork(() -> {
                        if (c.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
                            if (c.getSender() != null) Dunk.demander(c.getSender());
                        } else if (m.actif()) DUNKS.add(m.joueur());
                        else DUNKS.remove(m.joueur());
                    });
                    c.setPacketHandled(true);
                });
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

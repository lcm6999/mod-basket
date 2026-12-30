package fr.bball;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /basket : utilisé par les boutons du menu. */
@Mod.EventBusSubscriber(modid = "bball")
public class Commandes {
    @SubscribeEvent
    public static void enregistrer(RegisterCommandsEvent e) {
        var racine = Commands.literal("basket");
        for (String n : new String[] {"rouge", "bleu"})
            racine.then(Commands.literal(n).executes(c -> lancer(c, "function bball:" + n)));
        racine.then(Commands.literal("auto").executes(c -> lancer(c, "team leave @s")));
        racine.then(Commands.literal("match")
                .then(Commands.argument("taille", IntegerArgumentType.integer(0, 3))
                        .then(Commands.argument("points", IntegerArgumentType.integer(1, 99)).executes(c -> {
                            Match.demarrer(c.getSource().getPlayerOrException(),
                                    IntegerArgumentType.getInteger(c, "taille"), IntegerArgumentType.getInteger(c, "points"));
                            return 1;
                        }))));
        racine.then(Commands.literal("vote").then(Commands.argument("map", IntegerArgumentType.integer(0, 4)).executes(c -> {
            Match.voter(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "map"));
            return 1;
        })));
        racine.then(Commands.literal("stat").then(Commands.argument("numero", IntegerArgumentType.integer(1, 6)).executes(c -> {
            Stats.ameliorer(c.getSource().getPlayerOrException(), Stats.REPARTIES[IntegerArgumentType.getInteger(c, "numero") - 1]);
            return 1;
        })));
        racine.then(Commands.literal("statreset").executes(c -> {
            Stats.reinitialiser(c.getSource().getPlayerOrException());
            return 1;
        }));
        racine.then(Commands.literal("boutique").then(Commands.argument("type", IntegerArgumentType.integer(0, 1))
                .then(Commands.argument("numero", IntegerArgumentType.integer(0, 4)).executes(c -> {
                    Tenues.choisir(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "type"),
                            IntegerArgumentType.getInteger(c, "numero"));
                    return 1;
                }))));
        racine.then(Commands.literal("quitter").executes(c -> {
            Match.quitter(c.getSource().getPlayerOrException());
            return 1;
        }));
        racine.then(Commands.literal("ballon")
                .executes(c -> lancer(c, "execute unless score #jeu bb matches 1 run give @s bball:ballon")));
        // réservé à l'hôte / aux OP : le terrain efface des blocs
        racine.then(Commands.literal("terrain").requires(s -> s.hasPermission(2))
                .executes(c -> lancer(c, "function bball:terrain")));
        for (String n : new String[] {"panier_rouge", "panier_bleu"})
            racine.then(Commands.literal(n).requires(s -> s.hasPermission(2))
                    .executes(c -> lancer(c, "give @s bball:" + n)));
        e.getDispatcher().register(racine);
    }

    private static int lancer(CommandContext<CommandSourceStack> c, String commande) {
        CommandSourceStack s = c.getSource();
        s.getServer().getCommands().performPrefixedCommand(s.withPermission(2), commande);
        return 1;
    }
}

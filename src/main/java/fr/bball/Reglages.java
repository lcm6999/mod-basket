package fr.bball;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraftforge.fml.loading.FMLPaths;

/** Paramètres du menu basket, gardés dans config/bball.properties. */
public class Reglages {
    static boolean vue3e = true, viseur = true, menuDemarrage = true;
    static int points = 21;

    static { charger(); }

    private static Path fichier() { return FMLPaths.CONFIGDIR.get().resolve("bball.properties"); }

    private static void charger() {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(fichier())) {
            p.load(r);
            vue3e = Boolean.parseBoolean(p.getProperty("vue3e", "true"));
            viseur = Boolean.parseBoolean(p.getProperty("viseur", "true"));
            menuDemarrage = Boolean.parseBoolean(p.getProperty("menuDemarrage", "true"));
            points = Math.max(1, Math.min(99, Integer.parseInt(p.getProperty("points", "21"))));
        } catch (Exception e) {
            // pas encore de fichier, ou fichier abîmé : on garde les valeurs par défaut
        }
    }

    static void sauver() {
        Properties p = new Properties();
        p.setProperty("vue3e", String.valueOf(vue3e));
        p.setProperty("viseur", String.valueOf(viseur));
        p.setProperty("menuDemarrage", String.valueOf(menuDemarrage));
        p.setProperty("points", String.valueOf(points));
        try (Writer w = Files.newBufferedWriter(fichier())) {
            p.store(w, "Basket");
        } catch (Exception e) {
            // impossible d'écrire : les réglages restent valables jusqu'à la fermeture du jeu
        }
    }
}

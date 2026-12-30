package fr.bball;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

public class MenuBasket extends Screen {
    private enum Page { ACCUEIL, JOUER, BOUTIQUE, PARAMETRES, STATS, SKINS, BALLES, OBJETS }
    private int[] vues;
    private Page page = Page.ACCUEIL;
    private static final ResourceLocation FOND = new ResourceLocation("bball", "textures/gui/fond.png");

    private static int equipe = 0;   // 0 = auto, 1 = rouge, 2 = bleue

    public MenuBasket() { super(Component.literal("Basket")); }

    private void bouton(int ligne, String texte, int couleur, Runnable action) {
        int w = Math.min(170, width * 45 / 100);
        addRenderableWidget(new Bouton(width - w - 16, height / 5 + ligne * 30, w, 26, texte, couleur, action));
    }

    private void aller(Page p) { page = p; rebuildWidgets(); }

    private void commande(String c, boolean fermer) {
        minecraft.player.connection.sendCommand("basket " + c);
        if (fermer) onClose();
    }

    private void reglage(int ligne, String texte, int couleur, Runnable action) {
        int w = Math.min(230, width - 40);
        addRenderableWidget(new Bouton((width - w) / 2, height / 2 - 62 + ligne * 25, w, 21, texte, couleur, () -> {
            action.run();
            Reglages.sauver();
            rebuildWidgets();
        }));
    }

    private void match(int taille) {
        commande("match " + taille + " 21", true);
    }

    /** Le bouton FERMER du menu ferme Minecraft, après confirmation. */
    private void quitterLeJeu() {
        minecraft.setScreen(new ConfirmScreen(oui -> {
            if (oui) minecraft.stop();
            else minecraft.setScreen(this);
        }, Component.literal("Quitter le jeu ?"), Component.literal("Minecraft va se fermer."),
                Component.literal("Oui, quitter"), Component.literal("Non")));
    }

    private static String ouiNon(boolean b) { return b ? "OUI" : "NON"; }

    @Override
    protected void init() {
        if (page == Page.ACCUEIL) {
            bouton(0, "JOUER", 0xFF2E9E3A, () -> aller(Page.JOUER));
            bouton(1, "PARAMÈTRES", 0xFFC26A1E, () -> aller(Page.PARAMETRES));
            bouton(2, "BOUTIQUE", 0xFF6A3FB5, () -> aller(Page.BOUTIQUE));
            bouton(3, "STATS", 0xFF1E8C8C, () -> aller(Page.STATS));
            bouton(4, "FERMER", 0xFF555555, this::quitterLeJeu);
        } else if (page == Page.STATS) {
            vues = Stats.client;
            String[] noms = {"PRÉCISION", "VITESSE", "STAMINA", "PASSE", "POWER", "GROW UP"};
            boolean grand = vues[Stats.GRAND] > 0;
            int sprint = 8 + 2 * vues[Stats.STAMINA];
            String[] bonus = {"Panier : +" + Math.round(vues[Stats.PRECISION] * 35 / 5.5f) + " %",
                    "Vitesse : +" + 5 * vues[Stats.VITESSE] + " %",
                    "Sprint : " + (grand ? sprint / 2 : sprint) + " s",
                    "Passe : +" + Math.round(vues[Stats.PASSE] * 1500 / 70f) + " %",
                    "Tir : +" + 6 * vues[Stats.POWER] + " %",
                    "Taille +" + Math.round(5.5f * vues[Stats.GRAND]) + " %" + (grand ? ", stamina /2" : "")};
            int w = Math.min(380, width - 20);
            for (int i = 0; i < 6; i++) {
                int n = i + 1, stat = Stats.REPARTIES[i];
                addRenderableWidget(new Bouton((width - w) / 2 + i % 2 * (w / 2 + 3), height / 2 - 30 + i / 2 * 30,
                        w / 2 - 3, 26, noms[i] + " " + vues[stat] + "/" + Stats.MAX + "  +\n" + bonus[i],
                        0xFF2D3FB0, () -> commande("stat " + n, false)));
            }
            addRenderableWidget(new Bouton((width - w) / 2, height / 2 + 64, w / 2 - 4, 21, "RESET", 0xFFB02A2A,
                    () -> commande("statreset", false)));
            addRenderableWidget(new Bouton(width / 2 + 4, height / 2 + 64, w / 2 - 4, 21, "RETOUR", 0xFF555555,
                    () -> aller(Page.ACCUEIL)));
        } else if (page == Page.JOUER) {
            bouton(0, "1 CONTRE 1", 0xFF2E9E3A, () -> match(1));
            bouton(1, "2 CONTRE 2", 0xFF2E9E3A, () -> match(2));
            bouton(2, "3 CONTRE 3", 0xFF2E9E3A, () -> match(3));
            bouton(3, "ENTRAÎNEMENT", 0xFFC26A1E, () -> match(0));
            String[] noms = {"ÉQUIPE : AUTO", "ÉQUIPE : ROUGE", "ÉQUIPE : BLEUE"};
            int[] couleurs = {0xFF6A3FB5, 0xFFB02A2A, 0xFF2D3FB0};
            bouton(4, noms[equipe], couleurs[equipe], () -> {
                equipe = (equipe + 1) % 3;
                commande(new String[] {"auto", "rouge", "bleu"}[equipe], false);
                rebuildWidgets();
            });
            bouton(5, "RETOUR", 0xFF555555, () -> aller(Page.ACCUEIL));
        } else if (page == Page.PARAMETRES) {
            reglage(0, "VUE 3e PERSONNE : " + ouiNon(Reglages.vue3e), 0xFF2D3FB0, () -> {
                Reglages.vue3e = !Reglages.vue3e;
                if (!Reglages.vue3e) minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            });
            reglage(1, "VISEUR : " + ouiNon(Reglages.viseur), 0xFF2D3FB0, () -> Reglages.viseur = !Reglages.viseur);
            reglage(2, "MENU AU DÉMARRAGE : " + ouiNon(Reglages.menuDemarrage), 0xFF2D3FB0,
                    () -> Reglages.menuDemarrage = !Reglages.menuDemarrage);
            reglage(3, "FERMER", 0xFF555555, () -> page = Page.ACCUEIL);
        } else if (page == Page.BOUTIQUE) {
            bouton(0, "SKINS JOUEUR", 0xFF6A3FB5, () -> aller(Page.SKINS));
            bouton(1, "SKINS BALLON", 0xFFC26A1E, () -> aller(Page.BALLES));
            bouton(2, "OBJETS", 0xFF2E9E3A, () -> aller(Page.OBJETS));
            bouton(3, "RETOUR", 0xFF555555, () -> aller(Page.ACCUEIL));
        } else if (page == Page.SKINS || page == Page.BALLES) {
            vues = Stats.client;
            int type = page == Page.SKINS ? 0 : 1;
            String[] noms = type == 0 ? Tenues.SKINS : Tenues.BALLES;
            int[] prix = type == 0 ? Tenues.PRIX_SKINS : Tenues.PRIX_BALLES;
            int porte = vues[type == 0 ? Stats.TENUE : Stats.BALLE];
            int achats = vues[type == 0 ? Stats.SKINS : Stats.BALLONS];
            for (int i = 0; i < noms.length; i++) {
                int n = i;
                String etat = porte == n ? "Équipé" : n == 0 || (achats & 1 << n) != 0 ? "Mettre" : prix[n] + " jetons";
                bouton(i, noms[i] + "\n" + etat, porte == n ? 0xFF2E9E3A : 0xFF6A3FB5,
                        () -> commande("boutique " + type + " " + n, false));
            }
            bouton(noms.length, "RETOUR", 0xFF555555, () -> aller(Page.BOUTIQUE));
        } else {
            bouton(0, "BALLON (gratuit)", 0xFFC26A1E, () -> commande("ballon", false));
            bouton(1, "PANIER ROUGE (gratuit)", 0xFFB02A2A, () -> commande("panier_rouge", false));
            bouton(2, "PANIER BLEU (gratuit)", 0xFF2D3FB0, () -> commande("panier_bleu", false));
            bouton(3, "RETOUR", 0xFF555555, () -> aller(Page.BOUTIQUE));
        }
    }

    /** Échap ferme d'abord la fenêtre des paramètres. */
    @Override
    public void onClose() {
        if (page == Page.PARAMETRES || page == Page.STATS) aller(Page.ACCUEIL);
        else super.onClose();
    }

    @Override
    public void tick() {
        if ((page == Page.STATS || page == Page.SKINS || page == Page.BALLES) && vues != Stats.client) rebuildWidgets();
    }

    // ---- match anime en 3D ----
    private static final class Face {
        final float prof; final float[] p; final int c;
        Face(float prof, float[] p, int c) { this.prof = prof; this.p = p; this.c = c; }
    }
    private float cos, sin, focale, horizon;

    /** monde (x, y, z) vers ecran (x, y, profondeur) */
    private float[] proj(float x, float y, float z) {
        float rx = x * cos - z * sin, rz = x * sin + z * cos;
        float d = 24 - rz;
        return new float[] {width / 2f + focale * rx / d, horizon + focale * (8 - y) / d, d};
    }

    private void quad(List<Face> l, int c, float... v) {
        float[] p = new float[8];
        float prof = 0;
        for (int i = 0; i < 4; i++) {
            float[] s = proj(v[i * 3], v[i * 3 + 1], v[i * 3 + 2]);
            p[i * 2] = s[0]; p[i * 2 + 1] = s[1]; prof += s[2] / 4;
        }
        l.add(new Face(prof, p, c));
    }

    private static int ombre(int c, float k) {
        return 0xFF000000 | Math.min(255, (int) ((c >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((c >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((c & 255) * k));
    }

    private void boite(List<Face> l, float x, float y, float z, float lx, float ly, float lz, int c) {
        float a = x - lx / 2, b = x + lx / 2, h = y + ly, f = z - lz / 2, n = z + lz / 2;
        quad(l, ombre(c, 0.88f), a, y, n, b, y, n, b, h, n, a, h, n);              // face avant
        quad(l, ombre(c, 1f), a, h, f, a, h, n, b, h, n, b, h, f);                 // dessus
        float cote = proj(x, y, z)[0] > width / 2f ? a : b;                         // cote visible
        quad(l, ombre(c, 0.62f), cote, y, f, cote, y, n, cote, h, n, cote, h, f);
    }

    private void sol(List<Face> l, float x1, float z1, float x2, float z2, int c) {
        quad(l, c, x1, 0, z1, x1, 0, z2, x2, 0, z2, x2, 0, z1);
    }

    private void dessiner(GuiGraphics g, List<Face> l) {
        VertexConsumer v = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        for (Face f : l) {
            float aire = 0;
            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                aire += f.p[i * 2] * f.p[j * 2 + 1] - f.p[j * 2] * f.p[i * 2 + 1];
            }
            for (int n = 0; n < 4; n++) {
                int i = aire < 0 ? n : 3 - n;               // sens attendu par le rendu
                v.vertex(m, f.p[i * 2], f.p[i * 2 + 1], 0).color(f.c >> 16 & 255, f.c >> 8 & 255, f.c & 255, f.c >>> 24).endVertex();
            }
        }
        g.flush();
    }

    private void plat(List<Face> l, float prof, int c, float... p) { l.add(new Face(prof, p, c)); }

    /** membre arrondi entre deux points 3D, avec une ombre et un reflet */
    private void tube(List<Face> l, float x1, float y1, float z1, float x2, float y2, float z2, float r1, float r2, int c) {
        float[] a = proj(x1, y1, z1), b = proj(x2, y2, z2);
        float dx = b[0] - a[0], dy = b[1] - a[1], n = (float) Math.sqrt(dx * dx + dy * dy) + 0.001f;
        float nx = -dy / n, ny = dx / n, ra = r1 * focale / a[2], rb = r2 * focale / b[2], d = (a[2] + b[2]) / 2;
        int alpha = c & 0xFF000000;
        float[][] bandes = {{-1, 1, 0.75f}, {-0.65f, 0.65f, 1f}, {-0.35f, 0.05f, 1.15f}};
        for (float[] s : bandes)
            plat(l, d, ombre(c, s[2]) & 0xFFFFFF | alpha,
                    a[0] + nx * ra * s[0], a[1] + ny * ra * s[0], a[0] + nx * ra * s[1], a[1] + ny * ra * s[1],
                    b[0] + nx * rb * s[1], b[1] + ny * rb * s[1], b[0] + nx * rb * s[0], b[1] + ny * rb * s[0]);
    }

    private void disque(List<Face> l, float x, float y, float prof, float r, int c) {
        for (int i = 0; i < 16; i += 2) {
            float a = (float) (i * Math.PI / 8), b = a + (float) Math.PI / 8, e = b + (float) Math.PI / 8;
            plat(l, prof, c, x, y, x + r * (float) Math.cos(a), y + r * (float) Math.sin(a),
                    x + r * (float) Math.cos(b), y + r * (float) Math.sin(b), x + r * (float) Math.cos(e), y + r * (float) Math.sin(e));
        }
    }

    private void boule(List<Face> l, float x, float y, float z, float r, int c) {
        float[] p = proj(x, y, z);
        float k = r * focale / p[2];
        disque(l, p[0], p[1], p[2], k, ombre(c, 0.75f));
        disque(l, p[0] - k * 0.12f, p[1] - k * 0.12f, p[2] - 0.001f, k * 0.8f, c);
        disque(l, p[0] - k * 0.3f, p[1] - k * 0.35f, p[2] - 0.002f, k * 0.3f, ombre(c, 1.15f));
    }

    /** bloc tourne autour de son pivot, comme un membre Minecraft */
    private void membre(List<Face> l, float px, float py, float pz, float angle, float de, float a, float ep, float larg, int c) {
        float co = (float) Math.cos(angle), si = (float) Math.sin(angle);
        float[][] v = new float[8][];
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? -ep / 2 : ep / 2, y = (i & 2) == 0 ? de : a, z = (i & 4) == 0 ? -larg / 2 : larg / 2;
            v[i] = new float[] {px + x * co - y * si, py + x * si + y * co, pz + z};
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        float[] k = {0.8f, 0.8f, 0.5f, 1f, 0.62f, 0.62f};
        for (int f = 0; f < 6; f++) {
            float[] p = new float[12];
            for (int i = 0; i < 4; i++) System.arraycopy(v[faces[f][i]], 0, p, i * 3, 3);
            quad(l, ombre(c, k[f]), p);
        }
    }

    private void joueur(List<Face> l, float x, float z, int maillot, float pas, boolean tire, float s) {
        float y = tire ? 0.7f : 0;
        int peau = 0xFFC69072;
        for (int c : new int[] {-1, 1}) {
            float jambe = tire ? 0 : pas * c * 0.6f * s;
            membre(l, x, y + 1.2f, z + c * 0.2f, jambe, -1.2f, 0, 0.4f, 0.39f, 0xFF2E3A78);
        }
        membre(l, x, y + 1.2f, z, 0, 0, 1.2f, 0.4f, 0.8f, maillot);
        membre(l, x, y + 2.4f, z, 0, 0, 0.8f, 0.8f, 0.8f, peau);                    // tete
        membre(l, x - s * 0.04f, y + 3.2f, z, 0, 0, 0.14f, 0.82f, 0.82f, 0xFF3A2414);  // cheveux
        float[] avant = proj(x + s * 0.42f, y + 2.7f, z), arriere = proj(x - s * 0.42f, y + 2.7f, z);
        if (avant[2] < arriere[2])                                                    // visage visible
            for (int c : new int[] {-1, 1}) {
                float ex = x + s * 0.41f, ez = z + c * 0.18f;
                quad(l, 0xFF3B3B8A, ex, y + 2.72f, ez - 0.08f, ex, y + 2.72f, ez + 0.08f,
                        ex, y + 2.84f, ez + 0.08f, ex, y + 2.84f, ez - 0.08f);
            }
        for (int c : new int[] {-1, 1}) {
            float bras = s * (tire ? 2.7f : -pas * c * 0.6f);
            membre(l, x, y + 2.3f, z + c * 0.6f, bras, -0.5f, 0.1f, 0.4f, 0.4f, maillot);   // manche
            membre(l, x, y + 2.3f, z + c * 0.6f, bras, -1.1f, -0.5f, 0.39f, 0.39f, peau);
        }
    }

    private void animation(GuiGraphics g) {
        float t = (System.currentTimeMillis() % 12000) / 1000f;
        float angle = 0.13f * (float) Math.sin(System.currentTimeMillis() % 20000 / 20000.0 * Math.PI * 2);
        cos = (float) Math.cos(angle); sin = (float) Math.sin(angle);
        focale = width * 0.75f;
        horizon = height * 0.62f - focale * 8 / 31f;

        List<Face> terrain = new ArrayList<>();
        sol(terrain, -20, -8, 20, 11, 0xFF5A3418);
        for (int i = -14; i < 14; i += 2) sol(terrain, i, -7, i + 2, 7, (i & 2) == 0 ? 0xFFC98D4C : 0xFFBD8043);
        int blanc = 0xFFF5F0E6;
        for (float z : new float[] {-7, 6.85f}) sol(terrain, -14, z, 14, z + 0.15f, blanc);
        for (float x : new float[] {-14, -0.07f, 13.85f}) sol(terrain, x, -7, x + 0.15f, 7, blanc);
        sol(terrain, -14, -2.5f, -9, 2.5f, 0xFFA93232);
        sol(terrain, 9, -2.5f, 14, 2.5f, 0xFF35479E);
        for (int i = 0; i < 32; i++) {
            float a = (float) (i * Math.PI / 16), x = 2.5f * (float) Math.cos(a), z = 2.5f * (float) Math.sin(a);
            sol(terrain, x - 0.12f, z - 0.12f, x + 0.12f, z + 0.12f, blanc);
        }
        for (int i = -28; i < 28; i++) sol(terrain, i * 0.5f, -7, i * 0.5f + 0.03f, 7, 0x40583010);
        for (int s : new int[] {-1, 1})
            for (int i = -30; i <= 30; i++) {
                float a = i * 0.045f, x = s * (12.6f - 6.2f * (float) Math.cos(a)), z = 6.2f * (float) Math.sin(a);
                sol(terrain, x - 0.1f, z - 0.14f, x + 0.1f, z + 0.14f, blanc);
            }
        dessiner(g, terrain);

        List<Face> l = new ArrayList<>();
        List<Face> ombres = new ArrayList<>();
        for (int s : new int[] {-1, 1}) {
            tube(l, s * 15f, 0, 0, s * 15f, 2.6f, 0, 0.3f, 0.22f, 0xFF4A505A);          // mat coude
            tube(l, s * 15f, 2.6f, 0, s * 13.5f, 3.9f, 0, 0.22f, 0.16f, 0xFF4A505A);
            tube(l, s * 15f, 0, 0, s * 15f, 1.5f, 0, 0.5f, 0.45f, 0xFF27306A);          // mousse
            float bx0 = s * 13.4f;
            quad(l, 0x55BFE4FF, bx0, 3f, -1.7f, bx0, 3f, 1.7f, bx0, 5.2f, 1.7f, bx0, 5.2f, -1.7f);   // vitre
            float[][] cadre = {{3, -1.7f, 3, 1.7f}, {5.2f, -1.7f, 5.2f, 1.7f}, {3, -1.7f, 5.2f, -1.7f}, {3, 1.7f, 5.2f, 1.7f},
                    {3.25f, -0.55f, 4.05f, -0.55f}, {3.25f, 0.55f, 4.05f, 0.55f}, {4.05f, -0.55f, 4.05f, 0.55f}};
            for (float[] k : cadre) tube(l, bx0, k[0], k[1], bx0, k[2], k[3], 0.06f, 0.06f, 0xFFF4F6FA);
            float cx = s * 12.6f;
            for (int i = 0; i < 14; i++) {
                double a1 = i * Math.PI / 7, a2 = (i + 1) * Math.PI / 7;
                float x1 = cx + 0.65f * (float) Math.cos(a1), z1 = 0.65f * (float) Math.sin(a1);
                float x2 = cx + 0.65f * (float) Math.cos(a2), z2 = 0.65f * (float) Math.sin(a2);
                tube(l, x1, 3.25f, z1, x2, 3.25f, z2, 0.07f, 0.07f, 0xFFFF6A10);
                for (int sens : new int[] {-1, 1}) {
                    double a3 = a1 + sens * 0.6;
                    tube(l, x1, 3.2f, z1, cx + 0.38f * (float) Math.cos(a3), 2.35f, 0.38f * (float) Math.sin(a3), 0.022f, 0.022f, 0xFFEDEDED);
                }
            }
        }

        boolean rouge = t < 6;
        float a = t % 6;
        float glisse = (float) -Math.cos(Math.PI * t / 6);
        float[] ox = {-4f, 0.5f, 4f}, oz = {1.5f, 5f, -3.5f};
        float[][] pos = new float[6][2];
        for (int i = 0; i < 6; i++) {
            int k = i % 3;
            pos[i][0] = 5.5f * glisse + ox[k] + (i < 3 ? 0 : 1.6f) + 0.4f * (float) Math.sin(t * 3 + i);
            pos[i][1] = oz[k] + (i < 3 ? 0 : -0.8f) + 0.4f * (float) Math.cos(t * 2 + i);
        }
        int base = rouge ? 0 : 3;
        float s = rouge ? 1 : -1;
        int tireur = base + (rouge ? 2 : 0), passeur = base + 1, premier = base + (rouge ? 0 : 2);
        boolean saute = a > 4.2f && a < 5.1f;
        for (int i = 0; i < 6; i++)
            joueur(l, pos[i][0], pos[i][1], i < 3 ? 0xFFC62F2F : 0xFF3350C8, (float) Math.sin(t * 9 + i * 1.7f), saute && i == tireur, s);

        for (int i = 0; i < 6; i++) {
            float[] p = proj(pos[i][0], 0, pos[i][1]);
            float w = 0.7f * focale / p[2], h = w * 0.3f;
            plat(ombres, p[2], 0x66201000, p[0] - w, p[1], p[0], p[1] + h, p[0] + w, p[1], p[0], p[1] - h);
        }
        dessiner(g, ombres);
        float bx, by, bz;
        int q = a < 2 ? premier : a < 3.7f ? passeur : tireur;
        if (a < 1.5f || a >= 2 && a < 3.2f) {
            bx = pos[q][0] + s * 0.7f; bz = pos[q][1] + 0.5f; by = 0.25f + 1.4f * Math.abs((float) Math.sin(a * 7));
        } else if (a >= 1.5f && a < 2 || a >= 3.2f && a < 3.7f) {
            int de = a < 2 ? premier : passeur, vers = a < 2 ? passeur : tireur;
            float k = (a - (a < 2 ? 1.5f : 3.2f)) * 2;
            bx = lerp(pos[de][0], pos[vers][0], k); bz = lerp(pos[de][1], pos[vers][1], k); by = 1.7f;
        } else if (a < 4.5f) {
            bx = pos[tireur][0] + s * 0.4f; bz = pos[tireur][1]; by = a < 4.2f ? 2.4f : 4.1f;
        } else {
            float k = Math.min(1, (a - 4.5f) / 1.1f);
            bx = lerp(pos[tireur][0], s * 12.6f, k); bz = lerp(pos[tireur][1], 0, k);
            by = lerp(4.1f, 3.4f, k) + 3 * 4 * k * (1 - k);
            if (a > 5.6f) by = Math.max(0.3f, 3.4f - 8 * (a - 5.6f));
        }
        boule(l, bx, by, bz, 0.36f, 0xFFE8741A);
        float[] bp = proj(bx, by, bz);
        float br = 0.36f * focale / bp[2];
        double rot = t * 9;
        for (double o : new double[] {0, Math.PI / 2}) {                       // coutures qui tournent
            float cx = br * (float) Math.cos(rot + o), cy = br * (float) Math.sin(rot + o);
            float ex = -cy / br * 0.8f, ey = cx / br * 0.8f;
            plat(l, bp[2] - 0.01f, 0xFF2A140A, bp[0] - cx - ex, bp[1] - cy - ey, bp[0] - cx + ex, bp[1] - cy + ey,
                    bp[0] + cx + ex, bp[1] + cy + ey, bp[0] + cx - ex, bp[1] + cy - ey);
        }
        l.sort((u, w) -> Float.compare(w.prof, u.prof));     // du plus loin au plus proche
        dessiner(g, l);
    }

    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.blit(FOND, 0, 0, width, height, 0, 0, 960, 540, 960, 540);
        g.fillGradient(0, 0, width, height / 3, 0xAA000000, 0x00000000);
        animation(g);

        g.pose().pushPose();
        g.pose().translate(16, 16, 0);
        g.pose().scale(2f, 2f, 1f);
        g.drawString(font, "BASKET", 0, 0, 0xFFFFFFFF);
        g.drawString(font, "ARENA", 0, 11, 0xFFFFA51E);
        g.pose().popPose();

        g.pose().pushPose();
        g.pose().translate(96, 14, 0);
        g.pose().scale(2.5f, 2.5f, 1f);
        g.renderItem(new ItemStack(Basket.BALLON.get()), 0, 0);
        g.pose().popPose();

        if (minecraft.player != null) {
            int x = width / 4, y = height - 24, taille = height / 4;
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, y, taille, x - mx, y - taille * 1.5f - my, minecraft.player);
            g.drawCenteredString(font, minecraft.player.getName(), x, height - 16, 0xFFFFFFFF);
        }
        if (page == Page.BOUTIQUE || page == Page.SKINS || page == Page.BALLES)
            g.drawString(font, "Jetons : " + Stats.client[Stats.JETONS], 16, 46, 0xFFFFC21E);
        if (page == Page.STATS) {
            int[] v = Stats.client;
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.fill(0, 0, width, height, 0xAA000000);
            int w = Math.min(400, width - 8), x = (width - w) / 2, y = height / 2 - 100;
            g.fill(x - 2, y - 2, x + w + 2, y + 194, 0xFFFFC21E);
            g.fill(x, y, x + w, y + 192, 0xFF1B1F2E);
            g.drawCenteredString(font, "STATS", width / 2, y + 7, 0xFFFFC21E);
            g.drawCenteredString(font, "Matchs : " + v[Stats.MATCHS] + "   Victoires : " + v[Stats.VICTOIRES]
                    + "   Points : " + v[Stats.POINTS], width / 2, y + 21, 0xFFFFFFFF);
            g.drawCenteredString(font, "Paniers : " + v[Stats.PANIERS] + "   Tirs : " + v[Stats.TIRS]
                    + "   Dunks : " + v[Stats.DUNKS] + "   Passes : " + v[Stats.PASSES], width / 2, y + 34, 0xFFFFFFFF);
            g.drawCenteredString(font, "Points à répartir : " + v[Stats.LIBRES], width / 2, y + 52, 0xFF35D05A);
            super.render(g, mx, my, partial);
            g.pose().popPose();
            return;
        }
        if (page != Page.PARAMETRES) {
            super.render(g, mx, my, partial);
            return;
        }
        // fenêtre pop-up par-dessus le menu (z = 400 : devant les objets et le joueur)
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, height, 0xAA000000);
        int w = Math.min(260, width - 16), x = (width - w) / 2, y = height / 2 - 90;
        g.fill(x - 2, y - 2, x + w + 2, y + 162, 0xFFFFC21E);
        g.fill(x, y, x + w, y + 160, 0xFF1B1F2E);
        g.drawCenteredString(font, "PARAMÈTRES", width / 2, y + 10, 0xFFFFC21E);
        super.render(g, mx, my, partial);
        g.pose().popPose();
    }

    @Override public boolean isPauseScreen() { return false; }

    private static class Bouton extends AbstractButton {
        private final int couleur;
        private final Runnable action;
        private final ItemStack icone;

        Bouton(int x, int y, int w, int h, String texte, int couleur, Runnable action) {
            super(x, y, w, h, Component.literal(texte));
            this.couleur = couleur;
            this.action = action;
            this.icone = new ItemStack(texte.endsWith("jetons") ? Items.GOLD_NUGGET
                    : texte.endsWith("Équipé") ? Items.LIME_DYE
                    : texte.endsWith("Mettre") ? Items.CHEST
                    : texte.startsWith("OBJETS") ? Items.CHEST
                    : texte.startsWith("SKINS") ? Items.ARMOR_STAND
                    : texte.matches("[123] CONTRE.*") ? Basket.BALLON.get()
                    : texte.startsWith("ENTRA") ? Items.TARGET
                    : texte.startsWith("STATS") ? Items.PAPER
                    : texte.startsWith("PRÉCISION") ? Items.TARGET
                    : texte.startsWith("GROW") ? Items.BONE_MEAL
                    : texte.startsWith("POWER") ? Items.BLAZE_POWDER
                    : texte.startsWith("VITESSE") ? Items.FEATHER
                    : texte.startsWith("STAMINA") ? Items.GOLDEN_APPLE
                    : texte.startsWith("PASSE") ? Basket.BALLON.get()
                    : texte.startsWith("RETOUR") ? Items.ARROW
                    : texte.startsWith("VUE") ? Items.SPYGLASS
                    : texte.startsWith("VISEUR") ? Items.CROSSBOW
                    : texte.startsWith("MENU") ? Items.BOOK
                    : texte.startsWith("POINTS") ? Items.CLOCK
                    : texte.startsWith("QUITTER") ? Items.IRON_DOOR
                    : texte.endsWith("AUTO") ? Items.WHITE_WOOL
                    : texte.startsWith("JOUER") || texte.startsWith("BALLON") || texte.startsWith("LANCER") ? Basket.BALLON.get()
                    : texte.startsWith("PARAM") ? Items.COMPARATOR
                    : texte.startsWith("BOUTIQUE") ? Items.EMERALD
                    : texte.startsWith("CRÉER") ? Items.BRICKS
                    : texte.contains("ROUGE") ? Items.RED_WOOL
                    : texte.contains("BLEU") ? Items.BLUE_WOOL : Items.BARRIER);
        }

        @Override public void onPress() { action.run(); }

        private static int teinte(int c, float k) {
            int r = Math.min(255, (int) ((c >> 16 & 255) * k));
            int v = Math.min(255, (int) ((c >> 8 & 255) * k));
            int b = Math.min(255, (int) ((c & 255) * k));
            return 0xFF000000 | r << 16 | v << 8 | b;
        }

        private static void biais(GuiGraphics g, int x, int y, int w, int h, int couleur) {
            for (int i = 0; i < h; i++) {
                int d = (h - i) / 3;
                g.fill(x + d, y + i, x + w + d, y + i + 1, couleur);
            }
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            boolean survol = isHoveredOrFocused();
            int x = getX() - (survol ? 8 : 0), y = getY(), w = width - 6, h = height;
            biais(g, x + 3, y + 4, w, h, 0x88000000);                       // ombre
            biais(g, x - 2, y - 2, w + 4, h + 4, survol ? 0xFFFFFFFF : 0xFFFFC21E);
            for (int i = 0; i < h; i++) {                                    // degrade
                int d = (h - i) / 3;
                float k = 1.35f - 0.75f * i / h + (survol ? 0.15f : 0f);
                g.fill(x + d, y + i, x + w + d, y + i + 1, teinte(couleur, k));
            }
            biais(g, x, y, w, h / 2, 0x22FFFFFF);
            if (survol) {                                                    // reflet qui passe
                int r = x + (int) (System.currentTimeMillis() / 6 % (w - 14));
                biais(g, r, y, 10, h, 0x44FFFFFF);
            }
            g.fill(x + 10, y + 3, x + 32, y + h - 3, 0x66000000);
            g.renderItem(icone, x + 13, y + (h - 16) / 2);
            var police = Minecraft.getInstance().font;
            String[] lignes = getMessage().getString().split("\n");
            if (lignes.length == 1) g.drawCenteredString(police, lignes[0], x + w / 2 + 18, y + (h - 8) / 2, 0xFFFFFFFF);
            else {  // nom de la stat, puis son bonus en dessous
                g.drawCenteredString(police, lignes[0], x + w / 2 + 18, y + 4, 0xFFFFFFFF);
                g.drawCenteredString(police, lignes[1], x + w / 2 + 18, y + 15, 0xFFFFE08A);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}

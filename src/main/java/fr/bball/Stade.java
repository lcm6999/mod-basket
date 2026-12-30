package fr.bball;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Un stade fermé dans les airs. Un stade par mode, construit une seule fois. */
public class Stade {
    public record Pose(BlockPos pos, BlockState etat) {}

    private static final int HAUTEUR = 15;
    /** mode : 0 = entraînement, 1 = 1v1, 2 = 2v2, 3 = 3v3 */
    final int panierX, demiLong, demiLarg;
    final BlockPos centre;

    static final String[] MAPS = {"Basket dans la rue", "Stade Pierre-Mauroy", "LDLC Arena",
            "CO'Met Arena", "Palais omnisports de Paris-Bercy"};
    private static final int RUE = 0, MAUROY = 1, LDLC = 2, COMET = 3, BERCY = 4;
    final int map;

    Stade(int mode, int map) {
        this.map = map;
        panierX = mode == 3 ? 21 : mode == 2 ? 18 : 15;
        demiLong = panierX + 2;
        demiLarg = mode == 3 ? 15 : mode == 2 ? 13 : 11;
        centre = new BlockPos(20000 + mode * 200, 200, 31000 + map * 200);
    }

    int murX() { return demiLong + 13; }
    int murZ() { return demiLarg + 10; }

    /** Dernier bloc posé : s'il est là, le stade est terminé. */
    BlockPos temoin() { return centre.offset(0, HAUTEUR + 3, 0); }

    private int toit(int x, int z) {
        int bord = Math.min(murX() - Math.abs(x), murZ() - Math.abs(z));
        return HAUTEUR + Math.min(3, bord / 3);
    }

    List<Pose> blocs() {
        List<Pose> l = new ArrayList<>();
        int mx = murX(), mz = murZ();
        for (int x = -mx; x <= mx; x++)
            for (int z = -mz; z <= mz; z++)
                poser(l, x, -1, z, sol(x, z));
        for (int y = 0; y <= HAUTEUR; y++) {
            for (int x = -mx; x <= mx; x++)
                for (int z : new int[] {-mz, mz}) poser(l, x, y, z, mur(x, y));
            for (int z = -mz + 1; z < mz; z++)
                for (int x : new int[] {-mx, mx}) poser(l, x, y, z, mur(z, y));
        }
        if (map == RUE) terrainDeRue(l);
        else {
            gradins(l);
            bordDuTerrain(l);
            cubeCentral(l);
        }
        ecran(l, 0, 0);
        for (int s : new int[] {-1, 1}) support(l, s);
        paniers(l);
        toiture(l);
        return l;
    }

    /** Tribunes en escalier sur les quatre côtés, coins ouverts pour circuler. */
    private void gradins(List<Pose> l) {
        int rangs = map == MAUROY || map == BERCY ? 7 : map == LDLC ? 6 : 5;
        for (int rang = 0; rang < rangs; rang++)
            for (int s : new int[] {-1, 1}) {
                for (int x = -demiLong; x <= demiLong; x++)
                    place(l, x, s * (demiLarg + 3 + rang), x, rang, s < 0 ? Direction.NORTH : Direction.SOUTH, s < 0 ? 8 : 0);
                for (int z = -demiLarg; z <= demiLarg; z++)
                    place(l, s * (demiLong + 5 + rang), z, z, rang, s < 0 ? Direction.WEST : Direction.EAST, s < 0 ? 4 : 12);
            }
    }

    /** Une place : béton dessous, siège ou marche, et parfois un spectateur. */
    private void place(List<Pose> l, int x, int z, int le, int rang, Direction dos, int regard) {
        for (int y = 0; y < rang; y++) poser(l, x, y, z, Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        boolean allee = Math.floorMod(le, 9) == 4;
        Block a = map == MAUROY ? Blocks.WARPED_STAIRS : map == LDLC ? Blocks.CRIMSON_STAIRS
                : map == COMET ? Blocks.DARK_PRISMARINE_STAIRS : Blocks.PURPUR_STAIRS;
        Block b = map == MAUROY ? Blocks.PRISMARINE_BRICK_STAIRS : map == LDLC ? Blocks.BLACKSTONE_STAIRS
                : map == COMET ? Blocks.SPRUCE_STAIRS : Blocks.CRIMSON_STAIRS;
        Block siege = allee ? Blocks.SMOOTH_QUARTZ_STAIRS : (Math.floorDiv(le + 4, 9) & 1) == 0 ? a : b;
        poser(l, x, rang, z, siege.defaultBlockState().setValue(StairBlock.FACING, dos));
        if (!allee && Math.floorMod(le * 7 + rang * 13, 9) == 0)
            poser(l, x, rang + 1, z, Blocks.PLAYER_HEAD.defaultBlockState()
                    .setValue(BlockStateProperties.ROTATION_16, regard));
    }

    /** Panneaux publicitaires, bancs des équipes et table de marque. */
    private void bordDuTerrain(List<Pose> l) {
        Block couleur = map == MAUROY ? Blocks.LIGHT_BLUE_CONCRETE : map == LDLC ? Blocks.RED_CONCRETE
                : map == COMET ? Blocks.BLUE_CONCRETE : Blocks.PURPLE_CONCRETE;
        for (int x = -demiLong; x <= demiLong; x++)
            for (int s : new int[] {-1, 1}) {
                int z = s * (demiLarg + 2), ax = Math.abs(x);
                if (s < 0 && ax >= 4 && ax <= 9)        // bancs : rouge à gauche, bleu à droite
                    poser(l, x, 0, z, (x < 0 ? Blocks.CRIMSON_STAIRS : Blocks.WARPED_STAIRS).defaultBlockState()
                            .setValue(StairBlock.FACING, Direction.NORTH));
                else if (s > 0 && ax <= 3)              // table de marque
                    poser(l, x, 0, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState()
                            .setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
                else poser(l, x, 0, z, (Math.floorMod(x, 8) < 4 ? couleur : Blocks.BLACK_CONCRETE).defaultBlockState());
            }
        for (int z = -demiLarg; z <= demiLarg; z++)
            for (int s : new int[] {-1, 1})
                poser(l, s * (demiLong + 4), 0, z, (Math.floorMod(z, 8) < 4 ? couleur : Blocks.BLACK_CONCRETE).defaultBlockState());
    }

    /** Écran cubique suspendu au-dessus du rond central, comme dans les vraies salles. */
    private void cubeCentral(List<Pose> l) {
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                boolean bord = Math.abs(x) == 2 || Math.abs(z) == 2;
                poser(l, x, 11, z, (bord ? Blocks.IRON_BLOCK : Blocks.SEA_LANTERN).defaultBlockState());
                if (!bord) continue;
                poser(l, x, 12, z, (Math.abs(x) == Math.abs(z) ? Blocks.BLACK_CONCRETE : Blocks.SEA_LANTERN).defaultBlockState());
                poser(l, x, 13, z, Blocks.BLACK_CONCRETE.defaultBlockState());
                if (Math.abs(x) == 2 && Math.abs(z) == 2)
                    for (int y = 14; y < toit(x, z); y++) poser(l, x, y, z, Blocks.CHAIN.defaultBlockState());
            }
    }

    /** Terrain de rue : grillage avec deux entrées, bancs et arbres sur le trottoir. */
    private void terrainDeRue(List<Pose> l) {
        int gx = demiLong + 4, gz = demiLarg + 3;
        for (int y = 0; y <= 2; y++) {
            for (int x = -gx; x <= gx; x++)
                for (int s : new int[] {-1, 1}) {
                    if (Math.abs(x) <= 1) continue;  // l'entrée
                    BlockState g = Blocks.IRON_BARS.defaultBlockState()
                            .setValue(BlockStateProperties.EAST, x < gx)
                            .setValue(BlockStateProperties.WEST, x > -gx);
                    if (Math.abs(x) == gx)
                        g = g.setValue(s < 0 ? BlockStateProperties.SOUTH : BlockStateProperties.NORTH, true);
                    poser(l, x, y, s * gz, g);
                }
            for (int z = -gz + 1; z < gz; z++)
                for (int s : new int[] {-1, 1})
                    poser(l, s * gx, y, z, Blocks.IRON_BARS.defaultBlockState()
                            .setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true));
        }
        for (int x = 5; x <= 8; x++)
            for (int sx : new int[] {-1, 1})
                for (int s : new int[] {-1, 1})
                    poser(l, sx * x, 0, s * (demiLarg + 2), Blocks.SPRUCE_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, s < 0 ? Direction.NORTH : Direction.SOUTH));
        BlockState feuilles = Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int ax : new int[] {-16, -6, 6, 16})
            for (int s : new int[] {-1, 1}) {
                int az = s * (demiLarg + 7);
                for (int x = -1; x <= 1; x++)
                    for (int z = -1; z <= 1; z++)
                        for (int y = 3; y <= 5; y++)
                            if (y < 5 || x == 0 || z == 0) poser(l, ax + x, y, az + z, feuilles);
                for (int y = 0; y <= 3; y++) poser(l, ax, y, az, Blocks.OAK_LOG.defaultBlockState());
            }
    }

    private void toiture(List<Pose> l) {
        int mx = murX(), mz = murZ();
        if (map == RUE) {  // ciel ouvert, avec des lampadaires
            for (int x : new int[] {-demiLong, 0, demiLong})
                for (int s : new int[] {-1, 1}) {
                    int z = s * (demiLarg + 5);
                    for (int y = 0; y < 7; y++) poser(l, x, y, z, Blocks.IRON_BARS.defaultBlockState());
                    poser(l, x, 7, z, Blocks.SEA_LANTERN.defaultBlockState());
                }
            l.add(new Pose(temoin(), Blocks.BARRIER.defaultBlockState()));
            return;
        }
        for (int x = -mx; x <= mx; x++)
            for (int z = -mz; z <= mz; z++) {
                if (x == 0 && z == 0) continue;
                Block b = switch (map) {
                    case MAUROY -> Math.abs(z) < 3 ? Blocks.GLASS : x % 6 == 0 ? Blocks.IRON_BLOCK : Blocks.LIGHT_GRAY_CONCRETE;
                    case LDLC -> Blocks.BLACK_CONCRETE;
                    case COMET -> z % 4 == 0 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.WHITE_CONCRETE;
                    default -> (Math.abs(x) + Math.abs(z)) % 6 == 0 || (Math.abs(x) - Math.abs(z)) % 6 == 0
                            ? Blocks.IRON_BLOCK : Blocks.BLACK_CONCRETE;
                };
                if (x % 5 == 0 && z % 5 == 0) b = Blocks.SEA_LANTERN;
                poser(l, x, toit(x, z), z, b.defaultBlockState());
            }
        l.add(new Pose(temoin(), Blocks.SEA_LANTERN.defaultBlockState()));
    }

    private static final String[] CHIFFRES = {"111101101101111", "010110010010111", "111001111100111", "111001111001111",
            "101101111001001", "111100111001111", "111100111101111", "111001001001001", "111101111101111", "111101111001111"};

    /** Écrans géants aux deux bouts : score rouge à gauche, score bleu à droite. */
    void ecran(List<Pose> l, int rouge, int bleu) {
        for (int s : new int[] {-1, 1}) {
            int x = s * (murX() - 1);
            for (int u = -9; u <= 9; u++)
                for (int y = 8; y <= 14; y++) {
                    Block b = Blocks.BLACK_CONCRETE;
                    if (y == 8 || y == 14 || Math.abs(u) == 9) b = Blocks.GRAY_CONCRETE;
                    else if (allume(u + 8, 13 - y, rouge)) b = Blocks.REDSTONE_BLOCK;
                    else if (allume(u - 2, 13 - y, bleu)) b = Blocks.DIAMOND_BLOCK;
                    else if (u == 0 && (y == 10 || y == 12)) b = Blocks.SEA_LANTERN;
                    poser(l, x, y, s * u, b.defaultBlockState());
                }
        }
    }

    /** Case (colonne, ligne) d'un nombre à deux chiffres de 3 x 5. */
    private static boolean allume(int col, int ligne, int nombre) {
        if (col < 0 || col > 6 || col == 3 || ligne < 0 || ligne > 4) return false;
        int chiffre = col < 3 ? nombre / 10 % 10 : nombre % 10;
        return CHIFFRES[chiffre].charAt(ligne * 3 + col % 4) == '1';
    }

    /** Support incliné : socle derrière la ligne de fond, bras blanc qui monte jusqu'à la planche. */
    private void support(List<Pose> l, int s) {
        Direction dedans = s < 0 ? Direction.EAST : Direction.WEST;
        BlockState dessus = Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dedans);
        BlockState dessous = Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dedans.getOpposite())
                .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
        for (int k = 1; k <= 3; k++) {
            poser(l, s * (panierX + k), 4 - k, 0, dessus);
            poser(l, s * (panierX + k), 3 - k, 0, dessous);
        }
        for (int k = 3; k <= 4; k++) {
            for (int z : new int[] {-1, 1}) poser(l, s * (panierX + k), 0, z, Blocks.BLUE_WOOL.defaultBlockState());
        }
        poser(l, s * (panierX + 4), 0, 0, Blocks.QUARTZ_BLOCK.defaultBlockState());
        poser(l, s * (panierX + 4), 1, 0, Blocks.BLUE_WOOL.defaultBlockState());
    }

    /** Remis à chaque match, au cas où un panier aurait été cassé. */
    void paniers(List<Pose> l) {
        poser(l, -panierX, 3, 0, Basket.PANIER_ROUGE.get().defaultBlockState().setValue(PanierBlock.FACING, Direction.EAST));
        poser(l, panierX, 3, 0, Basket.PANIER_BLEU.get().defaultBlockState().setValue(PanierBlock.FACING, Direction.WEST));
    }

    private void poser(List<Pose> l, int x, int y, int z, BlockState etat) {
        l.add(new Pose(centre.offset(x, y, z), etat));
    }

    private BlockState mur(int le, int y) {
        if (map == RUE) {  // façades d'immeubles avec fenêtres et graffitis
            int facade = Math.floorMod(le, 24) / 8;
            int haut = facade == 0 ? 11 : facade == 1 ? 14 : 8;
            if (y > haut) return Blocks.BARRIER.defaultBlockState();  // ciel visible, ballon retenu
            if (y == haut) return Blocks.SMOOTH_STONE.defaultBlockState();
            if (y <= 2 && Math.floorMod(le, 8) == 3) return Blocks.DARK_OAK_PLANKS.defaultBlockState();
            Block c = facade == 0 ? Blocks.BRICKS : facade == 1 ? Blocks.TERRACOTTA : Blocks.STONE_BRICKS;
            if (y >= 4 && y % 3 != 0 && Math.floorMod(le, 4) >= 2) c = Blocks.GLASS;
            if (y >= 1 && y <= 2 && Math.floorMod(le * 3 + y, 7) < 3)
                c = facade == 0 ? Blocks.YELLOW_CONCRETE : facade == 1 ? Blocks.LIME_CONCRETE : Blocks.PINK_CONCRETE;
            return c.defaultBlockState();
        }
        if (map != MAUROY) {
            Block c = map == LDLC ? (y == 6 ? Blocks.RED_CONCRETE : Blocks.BLACK_CONCRETE)
                    : map == COMET ? (Math.floorMod(le, 3) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.BIRCH_PLANKS)
                    : (y == 6 ? Blocks.PURPLE_CONCRETE : Blocks.GRAY_CONCRETE);
            return c.defaultBlockState();
        }
        Block b = y >= 6 && y <= 9 ? (le % 5 == 0 ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_BLUE_STAINED_GLASS)
                : y == 4 ? Blocks.BLACK_CONCRETE
                : le % 7 == 0 ? Blocks.GRAY_CONCRETE : Blocks.WHITE_CONCRETE;
        return b.defaultBlockState();
    }

    private BlockState sol(int x, int z) {
        int ax = Math.abs(x), az = Math.abs(z);
        BlockState blanc = Blocks.WHITE_CONCRETE.defaultBlockState();
        if (map == RUE && (ax > demiLong + 4 || az > demiLarg + 3)) return Blocks.SMOOTH_STONE.defaultBlockState();
        if (ax > demiLong || az > demiLarg)
            return (map == RUE ? Blocks.STONE : map == COMET ? Blocks.BLUE_TERRACOTTA : map == LDLC ? Blocks.BLACK_CONCRETE
                    : map == MAUROY ? Blocks.LIGHT_BLUE_TERRACOTTA : Blocks.DARK_OAK_PLANKS).defaultBlockState();
        if (ax == demiLong || az == demiLarg || x == 0) return blanc;
        double rond = Math.sqrt(x * x + z * z);
        if (rond >= 2.5 && rond < 3.5) return blanc;
        double panier = Math.hypot(ax - panierX, z);
        int coin = Math.min(12, demiLarg - 2);
        if (az <= coin && ax <= panierX && panier >= 12 && panier < 13) return blanc;   // arc à 3 points
        if (az == coin && ax >= panierX - Math.sqrt(144 - coin * coin)) return blanc;   // coins
        if (ax >= panierX - 5 && az <= 3) {                                 // raquette
            if (ax == panierX - 5 || az == 3) return blanc;
            return (x < 0 ? Blocks.RED_CONCRETE : Blocks.BLUE_CONCRETE).defaultBlockState();
        }
        if (map == RUE) return (panier < 12 ? Blocks.GRAY_CONCRETE : Blocks.CYAN_TERRACOTTA).defaultBlockState();
        if (map == LDLC) return (panier < 12 ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS).defaultBlockState();
        if (map == BERCY) return (panier < 12 ? Blocks.BIRCH_PLANKS : Blocks.OAK_PLANKS).defaultBlockState();
        if (panier < 12) return Blocks.BIRCH_PLANKS.defaultBlockState();
        return Blocks.STRIPPED_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    }
}

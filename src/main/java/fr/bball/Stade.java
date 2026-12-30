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
        centre = new BlockPos(20000 + mode * 200, 200, 21000 + map * 200);
    }

    int murX() { return demiLong + 3; }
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
        gradins(l);
        ecran(l, 0, 0);
        for (int s : new int[] {-1, 1}) support(l, s);
        paniers(l);
        toiture(l);
        return l;
    }

    private void gradins(List<Pose> l) {
        int rangs = map == RUE ? 0 : map == MAUROY ? 7 : map == BERCY ? 6 : map == LDLC ? 5 : 4;
        Block a = map == MAUROY ? Blocks.WARPED_STAIRS : map == LDLC ? Blocks.BLACKSTONE_STAIRS
                : map == COMET ? Blocks.DARK_PRISMARINE_STAIRS : Blocks.CRIMSON_STAIRS;
        Block b = map == MAUROY ? Blocks.PRISMARINE_BRICK_STAIRS : map == LDLC ? Blocks.MANGROVE_STAIRS
                : map == COMET ? Blocks.SPRUCE_STAIRS : Blocks.PURPUR_STAIRS;
        for (int rang = 0; rang < rangs; rang++)
            for (int x = -demiLong; x <= demiLong; x++)
                for (int s : new int[] {-1, 1}) {
                    int z = s * (demiLarg + 2 + rang);
                    if (Math.abs(x) % 9 == 4) {  // escaliers d'accès
                        for (int y = 0; y <= rang; y++) poser(l, x, y, z, Blocks.SMOOTH_STONE.defaultBlockState());
                        continue;
                    }
                    for (int y = 0; y < rang; y++) poser(l, x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    poser(l, x, rang, z, (rang % 4 < 2 ? a : b).defaultBlockState()
                            .setValue(StairBlock.FACING, s < 0 ? Direction.NORTH : Direction.SOUTH));
                }
    }

    private void toiture(List<Pose> l) {
        int mx = murX(), mz = murZ();
        if (map == RUE) {  // ciel ouvert, avec des lampadaires
            for (int x : new int[] {-demiLong, 0, demiLong})
                for (int s : new int[] {-1, 1}) {
                    int z = s * (demiLarg + 4);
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
        if (map == LDLC)  // cube lumineux suspendu au centre
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++)
                    for (int y = 11; y <= 13; y++)
                        if (Math.abs(x) == 2 || Math.abs(z) == 2)
                            poser(l, x, y, z, (y == 12 ? Blocks.SEA_LANTERN : Blocks.BLACK_CONCRETE).defaultBlockState());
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

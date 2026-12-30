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

    Stade(int mode) {
        panierX = mode == 3 ? 21 : mode == 2 ? 18 : 15;
        demiLong = panierX + 2;
        demiLarg = mode == 3 ? 15 : mode == 2 ? 13 : 11;
        centre = new BlockPos(20000 + mode * 200, 200, 20600);
    }

    int murX() { return demiLong + 3; }
    int murZ() { return demiLarg + 5; }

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
        // murs avec une bande de vitres
        for (int y = 0; y <= HAUTEUR; y++) {
            for (int x = -mx; x <= mx; x++)
                for (int z : new int[] {-mz, mz}) poser(l, x, y, z, mur(x, y));
            for (int z = -mz + 1; z < mz; z++)
                for (int x : new int[] {-mx, mx}) poser(l, x, y, z, mur(z, y));
        }
        // gradins le long des deux grands côtés
        for (int rang = 0; rang < 3; rang++) {
            for (int x = -demiLong; x <= demiLong; x++) {
                for (int s : new int[] {-1, 1}) {
                    int z = s * (demiLarg + 2 + rang);
                    for (int y = 0; y < rang; y++) poser(l, x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    Block siege = x < 0 ? Blocks.MANGROVE_STAIRS : Blocks.WARPED_STAIRS;
                    poser(l, x, rang, z, siege.defaultBlockState()
                            .setValue(StairBlock.FACING, s < 0 ? Direction.NORTH : Direction.SOUTH));
                }
            }
        }
        for (int s : new int[] {-1, 1}) support(l, s);
        paniers(l);
        // toit fermé, avec des lampes
        for (int x = -mx; x <= mx; x++)
            for (int z = -mz; z <= mz; z++) {
                if (x == 0 && z == 0) continue;
                boolean lampe = x % 5 == 0 && z % 5 == 0;
                boolean poutre = x % 5 == 0;
                poser(l, x, toit(x, z), z, (lampe ? Blocks.SEA_LANTERN
                        : poutre ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE).defaultBlockState());
            }
        l.add(new Pose(temoin(), Blocks.SEA_LANTERN.defaultBlockState()));
        return l;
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
        Block b = y >= 6 && y <= 9 ? (le % 5 == 0 ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_BLUE_STAINED_GLASS)
                : y == 4 ? Blocks.BLACK_CONCRETE
                : le % 7 == 0 ? Blocks.GRAY_CONCRETE : Blocks.WHITE_CONCRETE;
        return b.defaultBlockState();
    }

    private BlockState sol(int x, int z) {
        int ax = Math.abs(x), az = Math.abs(z);
        BlockState blanc = Blocks.WHITE_CONCRETE.defaultBlockState();
        if (ax > demiLong || az > demiLarg) return Blocks.DARK_OAK_PLANKS.defaultBlockState();
        if (ax == demiLong || az == demiLarg || x == 0) return blanc;
        double rond = Math.sqrt(x * x + z * z);
        if (rond >= 2.5 && rond < 3.5) return blanc;
        double panier = Math.hypot(ax - panierX, z);
        if (az <= demiLarg - 2 && panier >= 12 && panier < 13) return blanc;           // ligne à 3 points
        if (ax >= panierX - 5 && az <= 3) {                                 // raquette
            if (ax == panierX - 5 || az == 3) return blanc;
            return (x < 0 ? Blocks.RED_CONCRETE : Blocks.BLUE_CONCRETE).defaultBlockState();
        }
        if (panier < 12) return Blocks.BIRCH_PLANKS.defaultBlockState();
        return Blocks.STRIPPED_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    }
}

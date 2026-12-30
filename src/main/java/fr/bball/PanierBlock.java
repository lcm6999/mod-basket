package fr.bball;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PanierBlock extends HorizontalDirectionalBlock {
    /** 0 = au repos, 1 à 3 = images du filet qui bouge */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty FILET =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("filet", 0, 3);

    static void secouer(net.minecraft.world.level.Level level, BlockPos pos, int image) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof PanierBlock)) return;
        level.setBlock(pos, s.setValue(FILET, image), 3);
        level.scheduleTick(pos, s.getBlock(), 4);
    }

    @Override
    public void tick(BlockState s, net.minecraft.server.level.ServerLevel level, BlockPos pos,
                     net.minecraft.util.RandomSource alea) {
        int image = s.getValue(FILET);
        if (image == 0) return;
        level.setBlock(pos, s.setValue(FILET, (image + 1) % 4), 3);
        if (image < 3) level.scheduleTick(pos, this, 4);
    }

    public PanierBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILET, 0));
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case SOUTH -> Block.box(-14, 4, 0, 30, 32, 2);
            case EAST -> Block.box(0, 4, -14, 2, 32, 30);
            case WEST -> Block.box(14, 4, -14, 16, 32, 30);
            default -> Block.box(-14, 4, 14, 30, 32, 16);
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, FILET); }
}

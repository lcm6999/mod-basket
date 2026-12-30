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
    public PanierBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case SOUTH -> Block.box(0, 10, 0, 16, 24, 2);
            case EAST -> Block.box(0, 10, 0, 2, 24, 16);
            case WEST -> Block.box(14, 10, 0, 16, 24, 16);
            default -> Block.box(0, 10, 14, 16, 24, 16);
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
}

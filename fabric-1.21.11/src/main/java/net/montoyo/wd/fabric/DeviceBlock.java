package net.montoyo.wd.fabric;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Placeable device (laptop, PC, TV). Each placed block keeps its own page. */
public class DeviceBlock extends HorizontalDirectionalBlock {
    private final Device device;
    private final DeviceColor color;
    private final VoxelShape northSouth;
    private final VoxelShape eastWest;
    private final MapCodec<DeviceBlock> codec;

    public DeviceBlock(Device device, DeviceColor color, Properties properties) {
        super(properties);
        this.device = device;
        this.color = color;
        this.codec = simpleCodec(p -> new DeviceBlock(device, color, p));
        switch (device) {
            case LAPTOP -> {
                northSouth = Block.box(1, 0, 2, 15, 11, 14);
                eastWest = Block.box(2, 0, 1, 14, 11, 15);
            }
            case TV -> {
                northSouth = Block.box(0, 0, 6, 16, 12, 10);
                eastWest = Block.box(6, 0, 0, 10, 12, 16);
            }
            default -> {
                northSouth = Block.box(1, 0, 1, 15, 14, 15);
                eastWest = Block.box(1, 0, 1, 15, 14, 15);
            }
        }
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<DeviceBlock> codec() {
        return codec;
    }

    public Device device() {
        return device;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? northSouth : eastWest;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide())
            DevicesMod.opener.open(device, color, device.name() + "@" + level.dimension() + "/" + pos.asLong());
        return InteractionResult.SUCCESS;
    }
}

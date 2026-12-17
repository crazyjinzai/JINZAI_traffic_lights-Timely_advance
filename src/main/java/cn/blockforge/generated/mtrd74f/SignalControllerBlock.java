package cn.blockforge.generated.mtrd74f;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * 控制盒：存相位数量与每个相位的秒数，只管用调试棒绑到它身上的灯位。
 *
 * 摆放：跟纽约灯一样，可以朝方块的前后左右四个方向摆（正面对着放它的人）。
 *
 * 交互：
 *   直接右键它（空手 / 拿别的东西，或者潜行拿调试棒）—— 打开相位与时间设置界面；
 *   拿调试棒右键它 —— 开始绑定（调试棒记住它），再点一次结束绑定；
 *   调试棒已经绑着别的控制盒时点它 —— 提示先解绑上一个。
 * 拆掉它 —— 名下灯位立刻回到装饰模式。
 */
public class SignalControllerBlock extends Block implements BlockEntityProvider {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    /**
     * 轮廓箱/碰撞箱：照用户给的 timely_advance.bbmodel 量出来，
     * 模型占 x 2~14、y 0~17、z 5~11，方块只有一格高，所以上沿裁到 16。
     * 这里写的是「正面朝北」的那份，别的朝向在 shapeFor 里转。
     */
    private static final double[] BASE_SHAPE = {2, 0, 5, 14, 16, 11};

    public SignalControllerBlock(Settings settings) {
        super(settings);
        setDefaultState(this.stateManager.getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        // 正面对着放它的人：人朝北看就摆成朝南（前后左右四个方向都能摆）
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new SignalControllerBlockEntity(pos, state);
    }

    /**
     * 控制盒每刻走一下，把这一刻过去的时间加进相位计时。
     * 单人游戏一暂停，服务端就不再来刻了，相位也就跟着停住。
     */
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return (w, pos, s, be) -> {
            if (be instanceof SignalControllerBlockEntity controller) {
                controller.serverTick();
            }
        };
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SignalShapes.rotate(BASE_SHAPE, state.get(FACING));
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }
        ItemStack stack = player.getStackInHand(hand);
        if (!(player instanceof ServerPlayerEntity serverPlayer)
            || !(world.getBlockEntity(pos) instanceof SignalControllerBlockEntity controller)) {
            return ActionResult.SUCCESS;
        }
        // 不拿调试棒（或者潜行拿调试棒）：就是打开相位设置界面，和 r14 一样
        if (!stack.isOf(TrafficLightMod.SIGNAL_WAND) || player.isSneaking()) {
            SignalNetworking.sendOpenController(serverPlayer, pos, controller);
            return ActionResult.SUCCESS;
        }
        BlockPos bound = SignalWandItem.boundController(stack);
        if (pos.equals(bound)) {
            SignalWandItem.unbind(stack);
            serverPlayer.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".bind_end",
                    String.valueOf(pos.getX()), String.valueOf(pos.getY()), String.valueOf(pos.getZ()))
                .formatted(Formatting.YELLOW), true);
        } else if (bound != null) {
            serverPlayer.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".bind_other")
                .formatted(Formatting.RED), true);
        } else {
            SignalWandItem.bindTo(stack, pos);
            serverPlayer.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".bind_start",
                    String.valueOf(pos.getX()), String.valueOf(pos.getY()), String.valueOf(pos.getZ()))
                .formatted(Formatting.YELLOW), true);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient
            && world.getBlockEntity(pos) instanceof SignalControllerBlockEntity controller) {
            controller.releasePlates(world);
            controller.releaseCrossingButtons(world);
            // 被拆掉的这个控制盒，所有记着它的调试棒也一起恢复成未绑定
            SignalWandItem.unbindEverywhere(world, pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}

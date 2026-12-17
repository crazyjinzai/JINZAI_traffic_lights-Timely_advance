package cn.blockforge.generated.mtrd74f;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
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
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * 过街按钮：模型照「津仔的交通灯」里的过街按钮（jinzai_traffic_annex_9）搬过来。
 *
 *   右键按钮 —— 播放拉杆声；如果绑了控制盒并且控制盒在过街模式，
 *               相位 1 开始 20 秒倒计时；
 *   拿调试棒右键 —— 绑到调试棒正在绑的控制盒上，提示「已绑定过街按钮」；
 *                   再点一次解绑，提示「已解除过街按钮」。
 */
public class CrossingButtonBlock extends Block implements BlockEntityProvider {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    /**
     * 轮廓箱：照过街按钮原模型量出来（x 6~10、y 4~10.8、z 19.55~23.5），
     * 原模就是往外挂的，这里保持原位不动。
     */
    private static final double[] BASE_SHAPE = {6, 4, 19.55, 10, 10.8, 23.5};

    public CrossingButtonBlock(Settings settings) {
        super(settings);
        setDefaultState(this.stateManager.getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new CrossingButtonBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SignalShapes.rotate(BASE_SHAPE, state.get(FACING));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return VoxelShapes.empty();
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
            || !(world.getBlockEntity(pos) instanceof CrossingButtonBlockEntity button)) {
            return ActionResult.SUCCESS;
        }
        if (stack.isOf(TrafficLightMod.SIGNAL_WAND)) {
            bindWithWand(serverPlayer, stack, world, pos, button);
            return ActionResult.SUCCESS;
        }
        // 按按钮：拉杆声 + 让绑定的控制盒开始 20 秒过街倒计时
        world.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 1.0f, 1.0f);
        SignalControllerBlockEntity controller = button.resolveController();
        if (controller != null) {
            controller.triggerCrossing();
        }
        return ActionResult.SUCCESS;
    }

    /** 调试棒：把过街按钮绑到调试棒正在绑的控制盒上；已经绑着就解绑。 */
    private static void bindWithWand(ServerPlayerEntity player, ItemStack stack, World world, BlockPos pos,
                                     CrossingButtonBlockEntity button) {
        BlockPos bound = SignalWandItem.boundController(stack);
        if (bound == null) {
            player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".bind_need_controller"), true);
            return;
        }
        if (!(world.getBlockEntity(bound) instanceof SignalControllerBlockEntity controller)) {
            SignalWandItem.unbind(stack);
            player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".bind_missing"), true);
            return;
        }
        BlockPos current = button.getControllerPos();
        if (current != null && !current.equals(bound)) {
            player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".crossing_button_already_bound")
                .formatted(Formatting.RED), true);
            return;
        }
        if (current != null) {
            controller.removeCrossingButton(pos);
            button.unbind();
            player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".crossing_button_unbound")
                .formatted(Formatting.YELLOW), true);
            return;
        }
        controller.addCrossingButton(pos);
        button.bindTo(bound);
        player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".crossing_button_bound")
            .formatted(Formatting.GREEN), true);
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient
            && world.getBlockEntity(pos) instanceof CrossingButtonBlockEntity button) {
            BlockPos controllerPos = button.getControllerPos();
            if (controllerPos != null
                && world.getBlockEntity(controllerPos) instanceof SignalControllerBlockEntity controller) {
                controller.removeCrossingButton(pos);
            }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}

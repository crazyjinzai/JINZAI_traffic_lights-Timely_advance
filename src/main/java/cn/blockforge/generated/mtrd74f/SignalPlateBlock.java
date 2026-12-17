package cn.blockforge.generated.mtrd74f;

import java.util.HashMap;
import java.util.Map;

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
import net.minecraft.state.property.EnumProperty;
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
 * 交通灯灯片：贴在红绿灯灯壳前面的那块灯面，图案/颜色/形态/朝向四个属性决定显示哪张图。
 * 一块灯片上有整排灯位（竖型/横型 3 个，人行道 2 个），同一时间只亮一个：
 * 红→上（横型是左）、黄→中、绿→下（横型是右），不亮的灯位直接透明，跟真灯一样。
 * 灯位的位置和贴图都照用户给的指示灯文件原样搬，没有缩放、没有重画。
 * 灯片没有物理碰撞（可以穿过去），轮廓箱保留原来的大小用来点选。
 *
 * 交互：
 *   调试棒右键 —— 绑到调试棒正在绑的控制盒上（再点一次解绑）；
 *   扳手右键 —— 装饰模式直接打开自定义指示灯设置界面；绑了控制盒就换相位；
 *   潜行 + 扳手右键 —— 任何时候都打开自定义指示灯设置界面（图案、形态、相位/颜色）；
 *   空手 / 其它物品点击 —— 什么都不做，也不弹任何提示。
 */
public class SignalPlateBlock extends Block implements BlockEntityProvider {
    public static final EnumProperty<PlatePattern> PATTERN = EnumProperty.of("pattern", PlatePattern.class);
    public static final EnumProperty<PlateColour> COLOUR = EnumProperty.of("colour", PlateColour.class);
    public static final EnumProperty<PlateForm> FORM = EnumProperty.of("form", PlateForm.class);
    public static final DirectionProperty FACING = Properties.FACING;

    private static final Map<String, VoxelShape> SHAPES = new HashMap<>();

    public SignalPlateBlock(Settings settings) {
        super(settings);
        setDefaultState(this.stateManager.getDefaultState()
            .with(PATTERN, PlatePattern.CIRCLE)
            .with(COLOUR, PlateColour.RED)
            .with(FORM, PlateForm.VERTICAL)
            .with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(PATTERN, COLOUR, FORM, FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        PlatePattern pattern = PlatePattern.CIRCLE;
        if (ctx.getStack().getItem() instanceof SignalPlateItem plate) {
            pattern = plate.getPattern();
        }
        return getDefaultState()
            .with(PATTERN, pattern)
            .with(FORM, PlateForm.defaultFor(pattern))
            .with(FACING, facingFor(pattern, ctx));
    }

    /**
     * 纽约（美式）、读秒灯和提示语牌只装在方块的前后左右四个面上（跟着人看的方向走），
     * 别的灯还是点哪面贴哪面。
     */
    private static Direction facingFor(PlatePattern pattern, ItemPlacementContext ctx) {
        Direction side = ctx.getSide();
        if ((pattern.isAmerican() || pattern.isCountdown() || pattern.isPrompt())
            && side.getAxis().isVertical()) {
            return ctx.getHorizontalPlayerFacing();
        }
        return side;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new SignalPlateBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return (w, pos, s, be) -> {
            if (be instanceof SignalPlateBlockEntity plate) {
                plate.serverTick();
            }
        };
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapeFor(state.get(PATTERN), state.get(FORM), state.get(FACING));
    }

    /**
     * 碰撞箱大小不变，只是不挡人：准星点选仍然用上面那个轮廓箱（跟津仔的交通灯里的指示灯一样），
     * 玩家和实体可以直接穿过去，不会撞到灯片。
     */
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return VoxelShapes.empty();
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        ItemStack held = player.getStackInHand(hand);
        boolean wand = held.isOf(TrafficLightMod.SIGNAL_WAND);
        boolean wrench = held.isOf(TrafficLightMod.SIGNAL_WRENCH);
        // 不拿扳手 / 调试棒点灯位：什么都不做，也不给任何提示（绑没绑都一样）
        if (!wand && !wrench) {
            return ActionResult.PASS;
        }
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        if (hand != Hand.MAIN_HAND
            || !(player instanceof ServerPlayerEntity serverPlayer)
            || !(world.getBlockEntity(pos) instanceof SignalPlateBlockEntity plate)) {
            return ActionResult.SUCCESS;
        }
        if (wand) {
            useWand(serverPlayer, held, world, pos, plate);
        } else {
            useWrench(serverPlayer, world, pos, state, plate);
        }
        return ActionResult.SUCCESS;
    }

    /** 调试棒：把灯位绑到调试棒正在绑的控制盒上；已经绑在这个控制盒上就解绑。 */
    private static void useWand(ServerPlayerEntity player, ItemStack stack, World world, BlockPos pos,
                                SignalPlateBlockEntity plate) {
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
        BlockPos current = plate.getControllerPos();
        if (current != null && !current.equals(bound)) {
            player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".already_bound")
                .formatted(Formatting.RED), true);
            return;
        }
        if (current != null) {
            controller.removePlate(pos);
            plate.unbind();
            plate.applyColour();
            plate.flushCountdown();
            player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".plate_unbound")
                .formatted(Formatting.YELLOW), true);
            return;
        }
        controller.addPlate(pos);
        plate.bindTo(bound);
        // 「（计时）」形态：绑上来就把控制盒的「内置倒计时」打开，默认双位 / 全部
        if (plate.isTimed()) {
            controller.setBuiltInCountdown(true);
            controller.setCountdownLens(CountdownLens.DOUBLE);
            controller.setCountdownRange(CountdownRange.ALL);
        }
        plate.applyColour();
        plate.flushCountdown();
        player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".plate_bound",
                String.valueOf(controller.plateCount()))
            .formatted(Formatting.GREEN), true);
    }

    /**
     * 扳手：
     *   装饰模式（没绑控制盒）—— 直接打开自定义指示灯设置界面（图案 / 形态 / 颜色）；
     *   已绑控制盒 —— 右键一下换下一个相位，潜行右键才打开设置界面。
     */
    private static void useWrench(ServerPlayerEntity player, World world, BlockPos pos, BlockState state,
                                  SignalPlateBlockEntity plate) {
        if (!plate.hasController() || player.isSneaking()) {
            SignalNetworking.sendOpenPlate(player, pos, state, plate);
            return;
        }
        int count = Math.max(1, plate.getControllerPhaseCount());
        plate.setPhase((plate.getPhase() + 1) % count);
        plate.applyColour();
        player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".phase_set",
            String.valueOf(plate.getPhase() + 1), String.valueOf(count)), true);
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient
            && world.getBlockEntity(pos) instanceof SignalPlateBlockEntity plate) {
            BlockPos controllerPos = plate.getControllerPos();
            if (controllerPos != null
                && world.getBlockEntity(controllerPos) instanceof SignalControllerBlockEntity controller) {
                controller.removePlate(pos);
            }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    /** 把北面朝向的盒子按朝向转过去，跟 blockstate 里的 x / y 旋转保持一致。 */
    public static VoxelShape shapeFor(PlatePattern pattern, PlateForm form, Direction facing) {
        String key = pattern.id() + "/" + form.id() + "/" + facing.asString();
        return SHAPES.computeIfAbsent(key, k -> SignalShapes.rotate(baseBox(pattern, form), facing));
    }

    /**
     * 灯片方块的碰撞箱 / 轮廓箱：按用户要求「保持原位、不要动」，
     * 一直留在方块内部（朝北、贴在南面这一格），不跟着灯面模型往外跑。
     * 灯面模型本身已经挪到方块外（竖型/横型/人行道 z 28.95，左右钛和美式 z 20.95），
     * 这里只负责方块本身能不能点到、怎么占位，跟模型的灯位宽度一致：
     *   竖型   上 y 13~19、中 y 5~11、下 y -3~3，x 5~11（裁进 0~16）
     *   横型   左 x 14~20、中 x 5~11、右 x -4~2，y 5~11（裁进 0~16）
     *   人行道（竖型 / 左右钛）  上 y 9~15、下 y 1~7，x 5~11
     *   美式（纽约）           r15 那块显示面 x 4.79~12.21、y 2.25~14.25
     *   读秒                  只剩两位数字 x 3.8~12.4、y 4.7~11.2（灯罩已经去掉）
     *   提示语                 r12a 那块竖显示面是 x 5~11、y 0.5~31，方块里只能占 x 5~11、y 0~16
     */
    private static double[] baseBox(PlatePattern pattern, PlateForm form) {
        if (pattern.isFourLight()) {
            // 四灯式横排四格（参考 h18）：x -8~25、y 5~11，轮廓箱裁进方块里
            return new double[]{0.0, 5.0, 15.85, 16.0, 11.0, 15.95};
        }
        if (pattern.isDualCombo()) {
            // 双组合两列三行（参考 c22）：x -1~17、y -3~19，轮廓箱裁进方块里
            return new double[]{0.0, 0.0, 15.85, 16.0, 16.0, 15.95};
        }
        if (pattern.isFiveLight()) {
            // 五灯式横排五格（参考 h38）：x -13~29、y 5~11，轮廓箱裁进方块里
            return new double[]{0.0, 5.0, 15.85, 16.0, 11.0, 15.95};
        }
        if (pattern.isPedestrianThree()) {
            // 人行道（三灯式）：竖排三格（参考 r12），y 1~23，裁进方块里
            return new double[]{5.0, 1.0, 15.85, 11.0, 16.0, 15.95};
        }
        if (pattern.isPrompt()) {
            return new double[]{5.0, 0.0, 15.85, 11.0, 16.0, 15.95};
        }
        if (pattern.isCountdown()) {
            return new double[]{3.8, 4.7, 15.85, 12.4, 11.2, 15.95};
        }
        if (pattern.isVehicle()) {
            // 「（计时）」形态用的是普通形态的模型，这里也跟着普通形态走
            return form.baseForm() == PlateForm.HORIZONTAL
                ? new double[]{0.0, 5.0, 15.85, 16.0, 11.0, 15.95}
                : new double[]{5.0, 0.0, 15.85, 11.0, 16.0, 15.95};
        }
        return form.baseForm() == PlateForm.AMERICAN
            ? new double[]{4.7857, 2.25, 15.85, 12.2143, 14.25, 15.95}
            : new double[]{5.0, 1.0, 15.85, 11.0, 15.0, 15.95};
    }
}

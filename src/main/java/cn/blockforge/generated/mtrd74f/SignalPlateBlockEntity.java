package cn.blockforge.generated.mtrd74f;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 每块灯面的状态：属于第几相位、装饰颜色、绑在哪个控制盒上。
 *
 * 没绑控制盒 = 装饰模式，颜色由装饰颜色决定（用扳手换）。
 * 绑了控制盒 = 跟着控制盒的相位走，相位用扳手切。
 */
public class SignalPlateBlockEntity extends BlockEntity {
    /** 装饰模式读秒显示的数字（秒），界面里填的。 */
    public static final int DEFAULT_COUNT_SECONDS = 15;
    public static final int MAX_COUNT_SECONDS = 99;

    private int phase = 0;
    private PlateColour manualColour = PlateColour.RED;
    private BlockPos controllerPos;
    /** 装饰模式：读秒灯位 / 计时形态显示几秒（界面里填的）。 */
    private int countSeconds = DEFAULT_COUNT_SECONDS;
    /**
     * 这块灯位是不是「（计时）」形态（竖型（计时）等）。
     * 方块状态里的 form 只写普通形态，这个标记单独存在这里，
     * 免得 blockstate 里为每种图案再加一大堆计时变体。
     */
    private boolean timed;
    /** 现在该显示的数字，99 秒以上服务端给的是固定的 99（读秒最长两位）。 */
    private int displayedCount = -1;
    /** 现在该画几位数字：0 = 不画，1 = 单位，2 = 双位。 */
    private int displayedMode;
    /** 上次把这个数字发给客户端是什么时候（游戏刻），用来隔一会儿补发一次。 */
    private long countSentAt;

    public SignalPlateBlockEntity(BlockPos pos, BlockState state) {
        super(TrafficLightMod.PLATE_ENTITY, pos, state);
    }

    public int getPhase() {
        return phase;
    }

    public void setPhase(int phase) {
        this.phase = Math.max(0, Math.min(SignalControllerBlockEntity.MAX_PHASES - 1, phase));
        markDirty();
    }

    public PlateColour getManualColour() {
        return manualColour;
    }

    public void setManualColour(PlateColour colour) {
        this.manualColour = colour;
        markDirty();
    }

    /** 装饰模式换颜色：只在这个图案能用的颜色里轮（人行道没有黄灯）。 */
    public void cycleManualColour() {
        World world = getWorld();
        PlatePattern pattern = PlatePattern.CIRCLE;
        if (world != null) {
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof SignalPlateBlock) {
                pattern = state.get(SignalPlateBlock.PATTERN);
            }
        }
        PlateColour[] values = PlateColour.selectableFor(pattern);
        if (values.length == 0) {
            return;
        }
        int next = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == manualColour) {
                next = (i + 1) % values.length;
                break;
            }
        }
        setManualColour(values[next]);
    }

    public int getCountSeconds() {
        return countSeconds;
    }

    public void setCountSeconds(int seconds) {
        this.countSeconds = Math.max(0, Math.min(MAX_COUNT_SECONDS, seconds));
        markDirty();
    }

    /** 这块灯位是不是「（计时）」形态。 */
    public boolean isTimed() {
        if (timed) {
            return true;
        }
        BlockState state = getCachedState();
        return state.getBlock() instanceof SignalPlateBlock && state.get(SignalPlateBlock.FORM).isTimed();
    }

    public void setTimed(boolean value) {
        this.timed = value;
        markDirty();
    }

    /** 这块灯位的方块状态：图案 / 形态 / 朝向。 */
    public BlockState state() {
        World world = getWorld();
        return world == null ? getCachedState() : world.getBlockState(pos);
    }

    /** 现在该画几位数字：0 = 不画，1 = 单位，2 = 双位。 */
    public int countdownMode() {
        BlockState state = state();
        if (!(state.getBlock() instanceof SignalPlateBlock)) {
            return 0;
        }
        PlatePattern pattern = state.get(SignalPlateBlock.PATTERN);
        // 整块读秒灯位：一直是两位数字
        if (pattern.isCountdown()) {
            return 2;
        }
        // 没有空着的那格灯位（美式 / 读秒 / 提示语）就画不了数字
        if (!state.get(SignalPlateBlock.FORM).canShowDigits()) {
            return 0;
        }
        SignalControllerBlockEntity controller = resolveController();
        if (controller == null) {
            // 装饰模式：计时形态先显示界面上填的那个秒数，方便挑形态；普通形态不画
            return isTimed() ? 2 : 0;
        }
        if (pattern.isPedestrianThree()) {
            // 人行道（三灯式）：第三灯位固定双位倒计时，不跟控制盒的「单位」设置走
            return controller.builtInCountdown() ? 2 : 0;
        }
        // 混合模式下：车行灯单位、所有人行道系列双位
        return controller.countdownDigits(pattern.isPedestrianSeries());
    }

    /** 现在该画是多少：-1 = 不画。 */
    public int countdownValue() {
        int digits = countdownMode();
        if (digits == 0) {
            return -1;
        }
        SignalControllerBlockEntity controller = resolveController();
        if (controller == null) {
            // 装饰模式：读秒灯位和计时灯位都显示界面上填的秒数
            return Math.max(0, Math.min(MAX_COUNT_SECONDS, countSeconds));
        }
        PlatePattern pattern = state().get(SignalPlateBlock.PATTERN);
        if (pattern.isCountdown()) {
            return controller.countdownFor(phase);
        }
        if (pattern.isPedestrianThree()) {
            return controller.timedCountdownFor(phase, 2);
        }
        return controller.timedCountdownFor(phase, digits);
    }

    /** 现在该显示的数字；-1 = 还没收到服务端的数字，先不画。 */
    public int displayedCount() {
        return displayedCount;
    }

    /** 现在该画几位数字：0 = 不画，1 = 单位，2 = 双位。 */
    public int displayedMode() {
        return displayedMode;
    }

    public void setDisplayed(int mode, int value) {
        this.displayedMode = mode;
        this.displayedCount = value;
    }

    /** 这块灯位是不是读秒图案。 */
    public boolean isCountdown() {
        World world = getWorld();
        if (world == null) {
            return false;
        }
        BlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof SignalPlateBlock
            && state.get(SignalPlateBlock.PATTERN).isCountdown();
    }

    public BlockPos getControllerPos() {
        return controllerPos;
    }

    public void setControllerPos(BlockPos pos) {
        this.controllerPos = pos;
        markDirty();
    }

    public boolean hasController() {
        return resolveController() != null;
    }

    public int getControllerPhaseCount() {
        SignalControllerBlockEntity controller = resolveController();
        return controller == null ? 0 : controller.getPhaseCount();
    }

    public SignalControllerBlockEntity resolveController() {
        World world = getWorld();
        if (world == null || controllerPos == null) {
            return null;
        }
        if (!world.isChunkLoaded(controllerPos)) {
            // 控制盒那头还没加载：这次先当没连上，但别把绑定弄丢
            return null;
        }
        if (world.getBlockEntity(controllerPos) instanceof SignalControllerBlockEntity controller) {
            return controller;
        }
        // 区块加载着却找不到控制盒，说明它真的被拆了
        controllerPos = null;
        return null;
    }

    /** 绑到某个控制盒上（由调试棒触发，不自动绑定）。 */
    public void bindTo(BlockPos controllerPos) {
        this.controllerPos = controllerPos;
        this.phase = 0;
        markDirty();
    }

    /** 解绑，回到装饰模式。 */
    public void unbind() {
        this.controllerPos = null;
        markDirty();
    }

    public Text describe() {
        SignalControllerBlockEntity controller = resolveController();
        if (controller == null) {
            return Text.translatable("message." + TrafficLightMod.MOD_ID + ".no_controller");
        }
        return Text.translatable("message." + TrafficLightMod.MOD_ID + ".plate_info",
            String.valueOf(phase + 1),
            String.valueOf(controller.getPhaseCount()),
            controller.colourFor(phase).displayName(),
            String.valueOf(controller.remainingSeconds()));
    }

    /** 这块灯位现在该显示什么颜色：绑了控制盒看相位，没绑看装饰颜色。 */
    public PlateColour currentColour() {
        SignalControllerBlockEntity controller = resolveController();
        if (controller == null) {
            return manualColour;
        }
        // 黄闪、红灯末尾红闪 / 红黄同亮都在控制盒里按「是不是车行灯」算好
        return controller.colourFor(phase, isVehiclePlate());
    }

    /** 这块灯位是不是车行灯（圆盘 / 左转 / 直行 / 右转 / 掉头）。 */
    public boolean isVehiclePlate() {
        BlockState state = getCachedState();
        return state.getBlock() instanceof SignalPlateBlock
            && state.get(SignalPlateBlock.PATTERN).isVehicle();
    }

    /** 马上把方块状态的颜色属性改成当前该显示的颜色，不用等下一个 tick。 */
    public void applyColour() {
        World world = getWorld();
        if (world == null || world.isClient) {
            return;
        }
        BlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof SignalPlateBlock)) {
            return;
        }
        PlateColour target = currentColour();
        if (state.get(SignalPlateBlock.COLOUR) != target) {
            world.setBlockState(pos, state.with(SignalPlateBlock.COLOUR, target), Block.NOTIFY_ALL);
        }
    }

    public void serverTick() {
        World world = getWorld();
        if (world == null || world.isClient) {
            return;
        }
        // 每 2 刻（0.1 秒）对一次颜色，灯位换色最多晚 0.1 秒，肉眼看不出卡顿。
        if (world.getTime() % 2 != 0) {
            return;
        }
        applyColour();
        // 倒计时数字：变了就发；没变也隔 2 秒补发一次，
        // 免得玩家刚进到这一片区块时客户端上还是旧的数字
        int mode = countdownMode();
        int value = mode == 0 ? -1 : countdownValue();
        boolean keepAlive = mode != 0 && world.getTime() - countSentAt > 40;
        if (mode != displayedMode || value != displayedCount || keepAlive) {
            displayedMode = mode;
            displayedCount = value;
            countSentAt = world.getTime();
            SignalNetworking.sendCountdown(this, mode, value);
        }
    }

    /** 马上把现在该画什么发给客户端（改设置、绑定以后不用等下一次 tick）。 */
    public void flushCountdown() {
        World world = getWorld();
        if (world == null || world.isClient) {
            return;
        }
        int mode = countdownMode();
        int value = mode == 0 ? -1 : countdownValue();
        displayedMode = mode;
        displayedCount = value;
        countSentAt = world.getTime();
        SignalNetworking.sendCountdown(this, mode, value);
    }

    @Override
    public void readNbt(NbtCompound nbt) {
        super.readNbt(nbt);
        phase = nbt.getInt("Phase");
        manualColour = PlateColour.byOrdinal(nbt.getInt("ManualColour"));
        controllerPos = nbt.contains("Controller") ? BlockPos.fromLong(nbt.getLong("Controller")) : null;
        countSeconds = nbt.contains("CountSeconds") ? nbt.getInt("CountSeconds") : DEFAULT_COUNT_SECONDS;
        timed = nbt.getBoolean("Timed");
        // 刚读出来先按装饰模式的值显示，绑了控制盒的等服务端把真实数字发过来
        displayedCount = countSeconds;
        BlockState cached = getCachedState();
        boolean countdownPattern = cached.getBlock() instanceof SignalPlateBlock
            && cached.get(SignalPlateBlock.PATTERN).isCountdown();
        displayedMode = countdownPattern || (timed && controllerPos == null) ? 2 : 0;
    }

    @Override
    protected void writeNbt(NbtCompound nbt) {
        super.writeNbt(nbt);
        nbt.putInt("Phase", phase);
        nbt.putInt("ManualColour", manualColour.ordinal());
        nbt.putInt("CountSeconds", countSeconds);
        nbt.putBoolean("Timed", timed);
        if (controllerPos != null) {
            nbt.putLong("Controller", controllerPos.asLong());
        }
    }
}

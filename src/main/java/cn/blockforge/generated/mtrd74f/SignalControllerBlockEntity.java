package cn.blockforge.generated.mtrd74f;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 交通灯控制盒的相位与时间设置。
 *
 * 普通模式：一个控制盒管 2~4 个相位，每个相位只需填两个秒数：
 *   green  = 这个相位亮绿灯多少秒（最后 5 秒固定是绿闪）
 *   yellow = 绿灯结束后亮黄灯多少秒
 * 相位按 1 → 2 → 3 → 4 依次推进，最后一个相位走完回到第一个相位。
 *
 * 过街模式：相位数量固定 2 个。
 *   相位 1 平时一直是绿灯等待（绿灯填「无限」，不用填秒数），相位 2 正常填绿灯 / 黄灯。
 *   过街按钮按下后：相位 1 开始 20 秒倒计时（最后 5 秒绿闪），接着相位 2 按设置好的时间走完，
 *   然后回到相位 1 等待下一次按钮。
 *
 * 灯位设置里还有三个末尾提示 / 绿灯闪烁开关：
 *   redFlash5s   —— 红灯最后 5 秒闪烁（红闪）；亮黄灯开着时自动关闭且不可用；
 *   redYellow5s  —— 红灯最后 5 秒红灯和黄灯一起亮（类似英国）；开启内置倒计时时自动关闭且不可用；
 *   greenNoFlash5s —— 绿灯最后 5 秒不闪烁（打开后绿灯常亮到底）。
 *
 * 时间单位：界面里填的「秒」是现实时间的秒；暂停时一刻也不走，相位也跟着停。
 */
public class SignalControllerBlockEntity extends BlockEntity {
    public static final int MAX_PHASES = 4;
    public static final int MIN_PHASES = 2;
    /** 单个相位的绿灯 15~180 秒（太低路口来不及过车，太高一个方向占太久）。 */
    public static final int MIN_GREEN = 15;
    public static final int MAX_GREEN = 180;
    /** 单个相位的黄灯 3~9 秒，默认 3 秒。 */
    public static final int MIN_YELLOW = 3;
    public static final int MAX_YELLOW = 9;
    /** 整轮（所有相位加起来）30~400 秒。 */
    public static final int MIN_CYCLE = 30;
    public static final int MAX_CYCLE = 400;
    /** 默认绿灯 35 秒。 */
    public static final int DEFAULT_GREEN = 35;
    /** 默认黄灯 3 秒。 */
    public static final int DEFAULT_YELLOW = 3;
    /** 绿灯最后这几秒固定闪烁，不跟界面设置走。 */
    public static final int FLASH_SECONDS = 5;
    /** 内置单数读秒：最后这几秒开始显示数字（绿灯最后 9 秒、红灯最后 9 秒）。 */
    public static final int UNIT_COUNTDOWN_SECONDS = 9;
    /** 过街模式：按钮按下后相位 1 倒计时的秒数。 */
    public static final int CROSSING_PHASE1_SECONDS = 20;
    /** 红灯最后这几秒触发红闪 / 亮黄灯。 */
    public static final int RED_WARNING_SECONDS = 5;
    /** 现实时间：1 秒 = 1000 毫秒。 */
    public static final int MILLIS_PER_SECOND = 1000;
    /**
     * 一刻最多算多少毫秒。服务器卡一下（一刻超过 0.25 秒）也只按 0.25 秒算，
     * 免得一卡回来相位就跳好几秒；暂停后重新开始的那一刻也只会多加这么一点点。
     */
    private static final long MAX_TICK_MILLIS = 250;
    /** 「无限等待」用的哨兵值（过街模式相位 1 没按按钮时没有结束时间）。 */
    private static final long INFINITE_MILLIS = Long.MAX_VALUE / 4;

    private int phaseCount = 4;
    private final int[] green = {DEFAULT_GREEN, DEFAULT_GREEN, DEFAULT_GREEN, DEFAULT_GREEN};
    private final int[] yellow = {DEFAULT_YELLOW, DEFAULT_YELLOW, DEFAULT_YELLOW, DEFAULT_YELLOW};
    /** 相位设置里的「内置倒计时」：给带空灯位的灯位（竖型/横型/左右钛）画倒计时数字。默认关。 */
    private boolean builtInCountdown = false;
    /** 「倒计时灯位」：单位 / 双位 / 混合。 */
    private CountdownLens countdownLens = CountdownLens.SINGLE;
    /** 「显示范围」：双位倒计时从什么时候开始显示（全部 / 15s / 9s）。 */
    private CountdownRange countdownRange = CountdownRange.ALL;
    /** 相位设置里的「进入黄灯时黄闪」：黄灯那几秒改闪黄（黄闪），不再常亮。 */
    private boolean yellowFlash = true;
    /** 过街模式：相位 1 平时绿灯无限等待，按下过街按钮才开始 20 秒倒计时。 */
    private boolean crossingMode = false;
    /** 黄闪模式：所有灯位一律黄闪，相位秒数输入框全部不可用（跟过街模式二选一）。 */
    private boolean yellowFlashMode = false;
    /** 红灯结束前 5 秒是否闪烁。 */
    private boolean redFlash5s = false;
    /** 红灯结束前 5 秒红灯和黄灯是否一起亮（开启内置倒计时时自动关掉且不可用）。 */
    private boolean redYellow5s = false;
    /** 绿灯最后 5 秒是否不闪烁（默认关 = 跟原来一样闪绿）。 */
    private boolean greenNoFlash5s = false;
    /** 过街模式是否正在走（相位 1 的 20 秒倒计时 + 相位 2）。 */
    private boolean crossingRunning = false;
    /** 过街模式从按钮按下开始已经走了多少毫秒。 */
    private long crossingTimer = 0;
    /** 整轮已经走了多少毫秒（自己取模到 0..整轮长度，只在游戏走刻时增加）。 */
    private long elapsed;
    /** 上一刻的现实时间；Long.MIN_VALUE = 还没开始走。 */
    private long lastTickMillis = Long.MIN_VALUE;
    /** 绑在这个控制盒上的灯位坐标（用调试棒一个个绑上来的）。 */
    private final Set<BlockPos> plates = new LinkedHashSet<>();
    /** 绑在这个控制盒上的过街按钮坐标。 */
    private final Set<BlockPos> crossingButtons = new LinkedHashSet<>();

    public SignalControllerBlockEntity(BlockPos pos, BlockState state) {
        super(TrafficLightMod.CONTROLLER_ENTITY, pos, state);
    }

    public void addPlate(BlockPos platePos) {
        if (plates.add(platePos)) {
            markDirty();
        }
    }

    public void removePlate(BlockPos platePos) {
        if (plates.remove(platePos)) {
            markDirty();
        }
    }

    public int plateCount() {
        return plates.size();
    }

    public void addCrossingButton(BlockPos buttonPos) {
        if (crossingButtons.add(buttonPos)) {
            markDirty();
        }
    }

    public void removeCrossingButton(BlockPos buttonPos) {
        if (crossingButtons.remove(buttonPos)) {
            markDirty();
        }
    }

    /** 控制盒被拆掉时调用：把自己名下的灯位全部解绑，立刻回到装饰模式。 */
    public int releasePlates(World world) {
        int released = 0;
        for (BlockPos platePos : plates) {
            if (world.getBlockEntity(platePos) instanceof SignalPlateBlockEntity plate) {
                plate.unbind();
                plate.applyColour();
                plate.flushCountdown();
                released++;
            }
        }
        plates.clear();
        markDirty();
        return released;
    }

    /** 控制盒被拆掉时调用：把绑在它身上的过街按钮全部解绑。 */
    public int releaseCrossingButtons(World world) {
        int released = 0;
        for (BlockPos buttonPos : crossingButtons) {
            if (world.getBlockEntity(buttonPos) instanceof CrossingButtonBlockEntity button) {
                button.unbind();
                released++;
            }
        }
        crossingButtons.clear();
        markDirty();
        return released;
    }

    public int getPhaseCount() {
        return phaseCount;
    }

    public int getGreen(int index) {
        return green[index];
    }

    public int getYellow(int index) {
        return yellow[index];
    }

    /** 相位设置里的「内置倒计时」开没开。 */
    public boolean builtInCountdown() {
        return builtInCountdown;
    }

    public void setBuiltInCountdown(boolean value) {
        this.builtInCountdown = value;
        if (value) {
            // 开了内置倒计时，「红灯结束前亮黄灯」自动关闭
            this.redYellow5s = false;
        }
        markDirty();
    }

    /** 「倒计时灯位」：单位 / 双位 / 混合。 */
    public CountdownLens countdownLens() {
        return countdownLens;
    }

    public void setCountdownLens(CountdownLens lens) {
        this.countdownLens = lens == null ? CountdownLens.SINGLE : lens;
        markDirty();
    }

    /** 「显示范围」：双位倒计时从什么时候开始显示。 */
    public CountdownRange countdownRange() {
        return countdownRange;
    }

    public void setCountdownRange(CountdownRange range) {
        this.countdownRange = range == null ? CountdownRange.ALL : range;
        markDirty();
    }

    /** 内嵌倒计时现在给这种灯画几位数字：0 = 不显示，1 = 单位，2 = 双位。 */
    public int countdownDigits(boolean pedestrian) {
        if (!builtInCountdown) {
            return 0;
        }
        switch (countdownLens) {
            case DOUBLE:
                return 2;
            case MIXED:
                // 混合：车行灯是一律单位（第 9 秒开始），所有人行道系列一律双位
                return pedestrian ? 2 : 1;
            case SINGLE:
            default:
                return 1;
        }
    }

    /** 兼容旧调用：不传图案时按车行灯算。 */
    public int countdownDigits() {
        return countdownDigits(false);
    }

    /** 相位设置里的「进入黄灯时黄闪」开没开。 */
    public boolean yellowFlash() {
        return yellowFlash;
    }

    public void setYellowFlash(boolean value) {
        this.yellowFlash = value;
        markDirty();
    }

    public boolean crossingMode() {
        return crossingMode;
    }

    /** 黄闪模式：整个路口所有灯位一直黄闪，跟过街模式二选一。 */
    public boolean yellowFlashMode() {
        return yellowFlashMode;
    }

    /** 红灯结束前 5 秒是否闪烁。 */
    public boolean redFlash5s() {
        return redFlash5s;
    }

    public void setRedFlash5s(boolean value) {
        this.redFlash5s = value && redFlashAvailable();
        markDirty();
    }

    /** 「红灯最后 5 秒闪烁」这个按钮现在能不能用：红灯和黄灯一起亮开着时不可用。 */
    public boolean redFlashAvailable() {
        return !redYellow5s();
    }

    /** 红灯结束前 5 秒红灯与黄灯是否一起亮（开了内置倒计时时不可用，直接算关）。 */
    public boolean redYellow5s() {
        return redYellow5s && redYellowAvailable();
    }

    /** 「红灯最后 5 秒亮黄灯」这个按钮现在能不能用。 */
    public boolean redYellowAvailable() {
        return !builtInCountdown;
    }

    public void setRedYellow5s(boolean value) {
        this.redYellow5s = value && redYellowAvailable();
        if (this.redYellow5s) {
            // 红灯和黄灯一起亮开着时，红闪自动关掉
            this.redFlash5s = false;
        }
        markDirty();
    }

    /** 绿灯最后 5 秒是否不闪烁。 */
    public boolean greenNoFlash5s() {
        return greenNoFlash5s;
    }

    public void setGreenNoFlash5s(boolean value) {
        this.greenNoFlash5s = value;
        markDirty();
    }

    /** 过街按钮现在有没有在走（相位 1 的 20 秒倒计时或相位 2 进行中）。 */
    public boolean crossingRunning() {
        return crossingMode && crossingRunning;
    }

    /**
     * 过街按钮按下：相位 1 开始 20 秒倒计时。
     * 不是过街模式、或者已经在走的时候按了没反应。
     */
    public boolean triggerCrossing() {
        if (!crossingMode || crossingRunning) {
            return false;
        }
        crossingRunning = true;
        crossingTimer = 0;
        markDirty();
        notifyBoundPlates();
        return true;
    }

    /** 第 index 个相位一共多少秒（绿灯 + 黄灯）。 */
    public int phaseLengthSeconds(int index) {
        return green[index] + yellow[index];
    }

    /** 单个绿灯秒数在不在允许范围里（15~180）。 */
    public static boolean greenInRange(int value) {
        return value >= MIN_GREEN && value <= MAX_GREEN;
    }

    /** 单个黄灯秒数在不在允许范围里（3~9）。 */
    public static boolean yellowInRange(int value) {
        return value >= MIN_YELLOW && value <= MAX_YELLOW;
    }

    /** 界面上填的这套秒数合不合理（普通模式）。 */
    public static boolean configInRange(int count, int[] green, int[] yellow) {
        return configInRange(count, green, yellow, false);
    }

    /**
     * 界面上填的这套秒数合不合理：
     * 普通模式 —— 单个绿灯 15~180 秒、单个黄灯 3~9 秒、整轮 30~400 秒；
     * 过街模式 —— 相位 1 固定无限绿灯，只看相位 2 的绿灯 / 黄灯，
     *             整轮按「20 秒倒计时 + 相位 2」算。
     */
    public static boolean configInRange(int count, int[] green, int[] yellow, boolean crossingMode) {
        return configInRange(count, green, yellow, crossingMode, false);
    }

    /**
     * 黄闪模式下相位秒数框全部不可用，所以不校验秒数（直接算通过），
     * 切回其他相位时再按原来的规则校验。
     */
    public static boolean configInRange(int count, int[] green, int[] yellow,
                                        boolean crossingMode, boolean yellowFlashMode) {
        if (yellowFlashMode) {
            return true;
        }
        if (crossingMode) {
            if (!greenInRange(green[1]) || !yellowInRange(yellow[1])) {
                return false;
            }
            int total = CROSSING_PHASE1_SECONDS + green[1] + yellow[1];
            return total >= MIN_CYCLE && total <= MAX_CYCLE;
        }
        int phases = clamp(count, MIN_PHASES, MAX_PHASES);
        int total = 0;
        for (int i = 0; i < phases; i++) {
            if (!greenInRange(green[i]) || !yellowInRange(yellow[i])) {
                return false;
            }
            total += green[i] + yellow[i];
        }
        return total >= MIN_CYCLE && total <= MAX_CYCLE;
    }

    /** 整轮（所有相位加起来）多少秒。 */
    public int totalCycle() {
        if (crossingMode) {
            return CROSSING_PHASE1_SECONDS + green[1] + yellow[1];
        }
        int total = 0;
        for (int i = 0; i < phaseCount; i++) {
            total += phaseLengthSeconds(i);
        }
        return Math.max(1, total);
    }

    /** 现实时间（毫秒）。用系统时钟，改 /time 指令的白天黑夜不会打乱相位。 */
    private static long now() {
        return System.currentTimeMillis();
    }

    private static long millis(int seconds) {
        return (long) seconds * MILLIS_PER_SECOND;
    }

    private long totalCycleMillis() {
        return (long) totalCycle() * MILLIS_PER_SECOND;
    }

    /** 第 index 个相位多少毫秒。 */
    private long phaseMillis(int index) {
        return millis(phaseLengthSeconds(index));
    }

    /** 过街模式相位 1 那 20 秒倒计时。 */
    private long crossingPhase1Millis() {
        return millis(CROSSING_PHASE1_SECONDS);
    }

    /** 过街模式一轮（20 秒 + 相位 2）总时长。 */
    private long crossingTotalMillis() {
        return crossingPhase1Millis() + phaseMillis(1);
    }

    /** 整轮已经走了多少毫秒（0..totalCycleMillis）。 */
    private long elapsedMillis() {
        return Math.floorMod(elapsed, totalCycleMillis());
    }

    /**
     * 每个游戏刻调用一次（只在服务端世界的刻里走）。
     *
     * 这一拍把「距离上一拍实际过去的时间」加到累计时间里：正常玩 = 现实时间；
     * 游戏一暂停刻就停了，一拍都不来，相位原地不动；松开暂停接着往下数。
     */
    public void serverTick() {
        World world = getWorld();
        if (world == null || world.isClient) {
            return;
        }
        long time = now();
        if (lastTickMillis == Long.MIN_VALUE) {
            lastTickMillis = time;
            return;
        }
        long delta = time - lastTickMillis;
        lastTickMillis = time;
        if (delta <= 0) {
            return;
        }
        long step = Math.min(delta, MAX_TICK_MILLIS);
        if (crossingMode) {
            if (crossingRunning) {
                crossingTimer += step;
                if (crossingTimer >= crossingTotalMillis()) {
                    crossingRunning = false;
                    crossingTimer = 0;
                    markDirty();
                }
            }
            return;
        }
        elapsed = Math.floorMod(elapsed + step, totalCycleMillis());
    }

    /** 当前是第几个相位（0 开始）。 */
    public int currentPhase() {
        if (crossingMode) {
            if (!crossingRunning) {
                return 0;
            }
            return crossingTimer < crossingPhase1Millis() ? 0 : 1;
        }
        long elapsed = elapsedMillis();
        long acc = 0;
        for (int i = 0; i < phaseCount; i++) {
            long length = phaseMillis(i);
            if (elapsed < acc + length) {
                return i;
            }
            acc += length;
        }
        return 0;
    }

    /** 当前相位已经走了多少毫秒。 */
    public long currentPhaseMillis() {
        if (crossingMode) {
            if (!crossingRunning) {
                return 0;
            }
            return crossingTimer < crossingPhase1Millis()
                ? crossingTimer : crossingTimer - crossingPhase1Millis();
        }
        long elapsed = elapsedMillis();
        long acc = 0;
        for (int i = 0; i < phaseCount; i++) {
            long length = phaseMillis(i);
            if (elapsed < acc + length) {
                return elapsed - acc;
            }
            acc += length;
        }
        return 0;
    }

    /** 当前相位已经走了多少秒（现实时间，向下取整）。 */
    public long currentPhaseSeconds() {
        return currentPhaseMillis() / MILLIS_PER_SECOND;
    }

    /** 当前相位还剩多少秒（现实时间，向上取整，刚切换时显示满秒）。 */
    public long remainingSeconds() {
        if (crossingMode) {
            long rem = currentPhaseRemainingMillis();
            return Math.max(0, (rem + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND);
        }
        long remaining = phaseMillis(currentPhase()) - currentPhaseMillis();
        return Math.max(0, (remaining + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND);
    }

    /**
     * 属于 phaseIndex 这个相位的灯，现在该显示什么颜色。
     *
     * 普通模式：自己的相位时间里 绿灯（最后 5 秒绿闪）→ 黄灯；别的相位时间红灯。
     * 过街模式：相位 1 等待时一直绿灯；按钮按下后相位 1 走 20 秒，然后相位 2 走完回到等待。
     * 红灯最后 5 秒按开关决定是红闪还是亮黄灯（亮黄灯只对车行灯生效）。
     */
    public PlateColour colourFor(int phaseIndex, boolean vehiclePlate) {
        if (phaseCount <= 0) {
            return PlateColour.RED;
        }
        if (phaseIndex < 0 || phaseIndex >= phaseCount) {
            phaseIndex = Math.floorMod(phaseIndex, phaseCount);
        }
        if (yellowFlashMode) {
            // 黄闪模式：所有灯位一直黄闪，不看相位
            return PlateColour.FLASH;
        }
        if (crossingMode) {
            return crossingColour(phaseIndex, vehiclePlate);
        }
        long elapsed = elapsedMillis();
        long acc = 0;
        for (int i = 0; i < phaseCount; i++) {
            long length = phaseMillis(i);
            if (elapsed < acc + length) {
                if (i != phaseIndex) {
                    return redWarning(PlateColour.RED, phaseIndex, vehiclePlate);
                }
                return activeColour(i, elapsed - acc, vehiclePlate);
            }
            acc += length;
        }
        return PlateColour.RED;
    }

    public PlateColour colourFor(int phaseIndex) {
        return colourFor(phaseIndex, true);
    }

    private PlateColour crossingColour(int phaseIndex, boolean vehiclePlate) {
        if (!crossingRunning) {
            return phaseIndex == 0
                ? PlateColour.GREEN
                : redWarning(PlateColour.RED, phaseIndex, vehiclePlate);
        }
        long p1 = crossingPhase1Millis();
        if (crossingTimer < p1) {
            if (phaseIndex == 0) {
                long local = crossingTimer;
                long flash = Math.min(millis(FLASH_SECONDS), p1);
                if (greenNoFlash5s || local < p1 - flash) {
                    return PlateColour.GREEN;
                }
                return PlateColour.GREEN_FLASH;
            }
            return redWarning(PlateColour.RED, phaseIndex, vehiclePlate);
        }
        long local = crossingTimer - p1;
        if (phaseIndex == 1) {
            return activeColour(1, local, vehiclePlate);
        }
        return redWarning(PlateColour.RED, phaseIndex, vehiclePlate);
    }

    /** 自己的相位进行中：绿灯 → 绿闪 → 黄灯（可设黄闪）。 */
    private PlateColour activeColour(int index, long local, boolean vehiclePlate) {
        long greenMillis = millis(green[index]);
        long flashMillis = Math.min(millis(FLASH_SECONDS), greenMillis);
        if (local < greenMillis) {
            // 开了「绿灯最后 5 秒不闪烁」就一直常绿；没开就照旧最后 5 秒绿闪
            if (greenNoFlash5s || local < greenMillis - flashMillis) {
                return PlateColour.GREEN;
            }
            return PlateColour.GREEN_FLASH;
        }
        if (yellowFlash && vehiclePlate) {
            return PlateColour.FLASH;
        }
        return PlateColour.YELLOW;
    }

    /** 红灯最后 5 秒：按设置改成红闪，或者红灯与黄灯一起亮。 */
    private PlateColour redWarning(PlateColour base, int phaseIndex, boolean vehiclePlate) {
        if (base != PlateColour.RED) {
            return base;
        }
        long remaining = remainingMillisUntil(phaseIndex);
        if (remaining <= 0 || remaining >= INFINITE_MILLIS) {
            return base;
        }
        if (remaining > millis(RED_WARNING_SECONDS)) {
            return base;
        }
        if (redFlash5s) {
            return PlateColour.RED_FLASH;
        }
        if (redYellow5s() && vehiclePlate) {
            // 类似英国：红灯和黄灯同时亮，不是只亮黄灯
            return PlateColour.RED_YELLOW;
        }
        return base;
    }

    /**
     * 读秒灯位现在该显示的数字（0~99）。
     * 读秒最长两位，还剩 99 秒以上就一直显示固定的 99 不动。
     */
    public int countdownFor(int phaseIndex) {
        if (phaseCount <= 0) {
            return 0;
        }
        if (yellowFlashMode) {
            // 黄闪模式没有相位倒计时
            return -1;
        }
        int index = Math.floorMod(phaseIndex, phaseCount);
        long remaining = remainingMillisUntil(index);
        if (remaining >= INFINITE_MILLIS) {
            return 99;
        }
        long seconds = (remaining + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND;
        if (seconds > 99) {
            return 99;
        }
        return (int) Math.max(0, seconds);
    }

    /** 按指定位数算内嵌倒计时（人行道三灯式固定双位，传 2 进来）。 */
    public int timedCountdownFor(int phaseIndex, int digits) {
        if (digits == 0 || phaseCount <= 0 || yellowFlashMode) {
            return -1;
        }
        int index = Math.floorMod(phaseIndex, phaseCount);
        long remaining = remainingMillisUntil(index);
        // 过街模式等待按钮时没有倒计时
        if (remaining >= INFINITE_MILLIS) {
            return -1;
        }
        // 自己的相位、黄灯段不显示（那格要亮黄灯）
        if (currentPhase() == index && currentPhaseMillis() >= greenMillisFor(index)) {
            return -1;
        }
        long seconds = (remaining + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND;
        if (seconds <= 0) {
            return -1;
        }
        if (digits == 1) {
            if (seconds > UNIT_COUNTDOWN_SECONDS) {
                return -1;
            }
            return (int) seconds;
        }
        if (!countdownRange.showsAt(seconds)) {
            return -1;
        }
        return (int) Math.min(99, seconds);
    }

    public int timedCountdownFor(int phaseIndex) {
        return timedCountdownFor(phaseIndex, countdownDigits(false));
    }

    /** 某个相位绿灯段多长（过街模式相位 1 是固定的 20 秒）。 */
    private long greenMillisFor(int index) {
        if (crossingMode && index == 0) {
            return crossingPhase1Millis();
        }
        return millis(green[index]);
    }

    /**
     * 从「现在」算到属于 index 这个相位的绿灯开始（自己正在绿灯段就是绿灯结束）还剩多少毫秒。
     */
    private long remainingMillisUntil(int index) {
        if (crossingMode) {
            if (!crossingRunning) {
                return INFINITE_MILLIS;
            }
            long p1 = crossingPhase1Millis();
            if (crossingTimer < p1) {
                long left = p1 - crossingTimer;
                return index == 0 || index == 1 ? left : 0;
            }
            long local = crossingTimer - p1;
            long p2 = phaseMillis(1);
            if (index == 1) {
                long greenMillis = millis(green[1]);
                return local < greenMillis ? greenMillis - local : p2 - local;
            }
            if (index == 0) {
                return p2 - local;
            }
            return 0;
        }
        int current = currentPhase();
        long local = currentPhaseMillis();
        if (current == index) {
            long greenMillis = millis(green[index]);
            return local < greenMillis ? greenMillis - local : phaseMillis(index) - local;
        }
        long remaining = 0;
        int i = current;
        long offset = local;
        while (i != index) {
            remaining += Math.max(0, phaseMillis(i) - offset);
            offset = 0;
            i = (i + 1) % phaseCount;
        }
        return remaining;
    }

    /** 当前相位还剩多少毫秒（现实时间）。 */
    public long currentPhaseRemainingMillis() {
        if (crossingMode) {
            if (!crossingRunning) {
                return 0;
            }
            long p1 = crossingPhase1Millis();
            if (crossingTimer < p1) {
                return p1 - crossingTimer;
            }
            return Math.max(0, phaseMillis(1) - (crossingTimer - p1));
        }
        return Math.max(0, phaseMillis(currentPhase()) - currentPhaseMillis());
    }

    /**
     * 保存界面传来的设置。
     * 收绿灯、黄灯两个秒数（相位长度自动算成 green + yellow）和几个开关。
     */
    public void setConfig(int count, int[] newGreen, int[] newYellow,
                          boolean newBuiltInCountdown, CountdownLens newLens, CountdownRange newRange,
                          boolean newYellowFlash, boolean newCrossingMode,
                          boolean newRedFlash5s, boolean newRedYellow5s,
                          boolean newGreenNoFlash5s, boolean newYellowFlashMode) {
        this.crossingMode = newCrossingMode;
        // 过街模式和黄闪模式二选一：过街优先
        this.yellowFlashMode = newYellowFlashMode && !this.crossingMode;
        this.phaseCount = this.crossingMode ? 2 : clamp(count, MIN_PHASES, MAX_PHASES);
        for (int i = 0; i < MAX_PHASES; i++) {
            this.green[i] = clamp(newGreen[i], MIN_GREEN, MAX_GREEN);
            this.yellow[i] = clamp(newYellow[i], MIN_YELLOW, MAX_YELLOW);
        }
        if (!this.crossingMode) {
            trimCycle();
        }
        this.builtInCountdown = newBuiltInCountdown;
        this.countdownLens = newLens == null ? CountdownLens.SINGLE : newLens;
        this.countdownRange = newRange == null ? CountdownRange.ALL : newRange;
        this.yellowFlash = newYellowFlash;
        this.redYellow5s = newRedYellow5s && !this.builtInCountdown;
        // 红灯和黄灯一起亮优先：它开着时红闪自动关掉
        this.redFlash5s = newRedFlash5s && !this.redYellow5s;
        this.greenNoFlash5s = newGreenNoFlash5s;
        // 改完设置从第 1 个相位重新开始走
        this.elapsed = 0;
        this.crossingRunning = false;
        this.crossingTimer = 0;
        this.lastTickMillis = now();
        clampPlatePhases();
        notifyBoundPlates();
        markDirty();
    }

    /** 立刻把新设置刷到绑定的灯位上（不用等下一个 tick）。 */
    private void notifyBoundPlates() {
        World world = getWorld();
        if (world == null || world.isClient) {
            return;
        }
        for (BlockPos platePos : plates) {
            if (world.getBlockEntity(platePos) instanceof SignalPlateBlockEntity plate) {
                plate.applyColour();
                plate.flushCountdown();
            }
        }
    }

    /**
     * 整轮超过 400 秒时兜底：从最后一个相位往前压绿灯（每次压到 15 秒为止），
     * 客户端的界面本来就先拦住了，这里只是防止别的客户端塞进来一个超长的整轮。
     */
    private void trimCycle() {
        int total = 0;
        for (int i = 0; i < phaseCount; i++) {
            total += green[i] + yellow[i];
        }
        for (int i = phaseCount - 1; i >= 0 && total > MAX_CYCLE; i--) {
            int cut = Math.min(green[i] - MIN_GREEN, total - MAX_CYCLE);
            if (cut > 0) {
                green[i] -= cut;
                total -= cut;
            }
        }
    }

    /** 相位数量变少以后，把超出范围的灯位相位收回来，免得它们一直红着。 */
    private void clampPlatePhases() {
        World world = getWorld();
        if (world == null || world.isClient) {
            return;
        }
        for (BlockPos platePos : plates) {
            if (world.getBlockEntity(platePos) instanceof SignalPlateBlockEntity plate
                && plate.getPhase() >= phaseCount) {
                plate.setPhase(phaseCount - 1);
                plate.applyColour();
            }
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public void readNbt(NbtCompound nbt) {
        super.readNbt(nbt);
        phaseCount = clamp(nbt.getInt("Phases"), MIN_PHASES, MAX_PHASES);
        readArray(nbt, "Green", green, DEFAULT_GREEN);
        readArray(nbt, "Yellow", yellow, DEFAULT_YELLOW);
        builtInCountdown = nbt.contains("BuiltInCount") && nbt.getBoolean("BuiltInCount");
        countdownLens = CountdownLens.byOrdinal(nbt.getInt("CountLens"));
        countdownRange = CountdownRange.byOrdinal(nbt.getInt("CountRange"));
        yellowFlash = !nbt.contains("YellowFlash") || nbt.getBoolean("YellowFlash");
        crossingMode = nbt.getBoolean("Crossing");
        if (crossingMode) {
            phaseCount = 2;
        }
        yellowFlashMode = nbt.getBoolean("YellowFlashMode") && !crossingMode;
        redYellow5s = nbt.getBoolean("RedYellow5") && !builtInCountdown;
        redFlash5s = nbt.getBoolean("RedFlash5") && !redYellow5s;
        greenNoFlash5s = nbt.getBoolean("GreenNoFlash5");
        crossingRunning = crossingMode && nbt.getBoolean("CrossingRun");
        crossingTimer = crossingRunning ? Math.max(0, nbt.getLong("CrossingTimer")) : 0;
        elapsed = nbt.contains("Elapsed") ? nbt.getLong("Elapsed") : 0L;
        lastTickMillis = now();
        plates.clear();
        for (long packed : nbt.getLongArray("Plates")) {
            plates.add(BlockPos.fromLong(packed));
        }
        crossingButtons.clear();
        for (long packed : nbt.getLongArray("Buttons")) {
            crossingButtons.add(BlockPos.fromLong(packed));
        }
    }

    private static void readArray(NbtCompound nbt, String key, int[] target, int fallback) {
        int[] stored = nbt.getIntArray(key);
        for (int i = 0; i < target.length; i++) {
            target[i] = i < stored.length ? stored[i] : fallback;
        }
    }

    @Override
    protected void writeNbt(NbtCompound nbt) {
        super.writeNbt(nbt);
        nbt.putInt("Phases", phaseCount);
        nbt.putIntArray("Green", green.clone());
        nbt.putIntArray("Yellow", yellow.clone());
        nbt.putBoolean("BuiltInCount", builtInCountdown);
        nbt.putInt("CountLens", countdownLens.ordinal());
        nbt.putInt("CountRange", countdownRange.ordinal());
        nbt.putBoolean("YellowFlash", yellowFlash);
        nbt.putBoolean("Crossing", crossingMode);
        nbt.putBoolean("YellowFlashMode", yellowFlashMode);
        nbt.putBoolean("RedFlash5", redFlash5s);
        nbt.putBoolean("RedYellow5", redYellow5s);
        nbt.putBoolean("GreenNoFlash5", greenNoFlash5s);
        nbt.putBoolean("CrossingRun", crossingRunning);
        nbt.putLong("CrossingTimer", crossingTimer);
        nbt.putLong("Elapsed", elapsed);
        nbt.putLongArray("Plates", pack(plates));
        nbt.putLongArray("Buttons", pack(crossingButtons));
    }

    private static long[] pack(Set<BlockPos> positions) {
        long[] packed = new long[positions.size()];
        int index = 0;
        for (BlockPos pos : positions) {
            packed[index++] = pos.asLong();
        }
        return packed;
    }
}

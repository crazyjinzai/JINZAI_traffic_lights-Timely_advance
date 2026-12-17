package cn.blockforge.generated.mtrd74f;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * 控制盒的主界面：选 2/3/4 个相位，每个相位填 绿灯 / 黄灯 秒数。
 *
 * 没有「周期」了：一个相位的时间 = 绿灯 + 黄灯，绿灯最后 5 秒固定闪烁，
 * 走完黄灯就立刻轮到下一个相位，最后一个相位走完回到第一个相位。
 *
 * 秒数有上下限（详见 SignalControllerBlockEntity）：
 *   单个绿灯 15~180 秒、单个黄灯 3~9 秒、整轮 30~400 秒。
 * 填超了就红字提示「当前设定的数值过高或过低，请先调整合理相位数值」，
 * 并且不给保存、不给进「设置」；都在范围内时一句话都不多显示。
 *
 * 右下角不再写「倒计时 单位 · 黄闪 开」这种状态了（一般玩家不看这个）。
 */
public class ControllerConfigScreen extends Screen {
    private static final int ROWS = SignalControllerBlockEntity.MAX_PHASES;
    private static final int WIDTH = 288;
    private static final int ROW_HEIGHT = 17;

    private final BlockPos pos;
    private final int plateCount;
    private final int[] green = new int[ROWS];
    private final int[] yellow = new int[ROWS];
    private final TextFieldWidget[] greenFields = new TextFieldWidget[ROWS];
    private final TextFieldWidget[] yellowFields = new TextFieldWidget[ROWS];
    private int phaseCount;
    private boolean builtInCountdown;
    private CountdownLens lens;
    private CountdownRange range;
    private boolean yellowFlash;
    private boolean crossingMode;
    /** 顶排的「黄闪」：所有相位框不可用，灯位一律黄闪。 */
    private boolean yellowFlashMode;
    private boolean redFlash5s;
    private boolean redYellow5s;
    private boolean greenNoFlash5s;
    private int left;
    private int top;
    private boolean needsRebuild;

    public ControllerConfigScreen(BlockPos pos, int phaseCount, int plateCount,
                                  int[] green, int[] yellow,
                                  boolean builtInCountdown, CountdownLens lens, CountdownRange range,
                                  boolean yellowFlash, boolean crossingMode,
                                  boolean redFlash5s, boolean redYellow5s,
                                  boolean greenNoFlash5s, boolean yellowFlashMode) {
        super(Text.translatable("screen.jinzai_timely_advance.controller"));
        this.pos = pos;
        this.phaseCount = crossingMode ? 2 : phaseCount;
        this.plateCount = plateCount;
        this.builtInCountdown = builtInCountdown;
        this.lens = lens;
        this.range = range;
        this.yellowFlash = yellowFlash;
        this.crossingMode = crossingMode && !yellowFlashMode;
        this.yellowFlashMode = yellowFlashMode && !this.crossingMode;
        this.redYellow5s = redYellow5s;
        this.redFlash5s = redFlash5s && !this.redYellow5s;
        this.greenNoFlash5s = greenNoFlash5s;
        System.arraycopy(green, 0, this.green, 0, ROWS);
        System.arraycopy(yellow, 0, this.yellow, 0, ROWS);
    }

    @Override
    protected void init() {
        this.left = this.width / 2 - WIDTH / 2;
        this.top = Math.max(2, this.height / 2 - 99);

        // 最上面一排：过街 / 2 / 3 / 4（照用户草图，过街放在最前面）
        int rowX = this.left + 70;
        Text crossingLabel = Text.literal((this.crossingMode ? "● " : ""))
            .append(Text.translatable("gui.jinzai_timely_advance.crossing"));
        addDrawableChild(ButtonWidget.builder(crossingLabel, button -> {
            capture();
            this.crossingMode = true;
            this.yellowFlashMode = false;
            this.phaseCount = 2;
            this.needsRebuild = true;
        }).dimensions(rowX, this.top + 15, 40, 16).build());
        for (int i = 0; i < 3; i++) {
            final int count = i + 2;
            boolean selected = !this.crossingMode && !this.yellowFlashMode && this.phaseCount == count;
            Text label = Text.literal((selected ? "● " : "") + count);
            addDrawableChild(ButtonWidget.builder(label, button -> {
                capture();
                this.crossingMode = false;
                this.yellowFlashMode = false;
                this.phaseCount = count;
                this.needsRebuild = true;
            }).dimensions(rowX + 44 * (i + 1), this.top + 15, 40, 16).build());
        }
        // 黄闪：排在 2 / 3 / 4 后面，选中后所有相位框不可用
        Text yellowFlashLabel = Text.literal((this.yellowFlashMode ? "● " : ""))
            .append(Text.translatable("gui.jinzai_timely_advance.yellow_flash_mode"));
        addDrawableChild(ButtonWidget.builder(yellowFlashLabel, button -> {
            capture();
            this.crossingMode = false;
            this.yellowFlashMode = true;
            this.needsRebuild = true;
        }).dimensions(rowX + 44 * 4, this.top + 15, 40, 16).build());

        for (int i = 0; i < ROWS; i++) {
            int y = this.top + 47 + i * ROW_HEIGHT;
            boolean allowInfinite = this.crossingMode && i == 0;
            greenFields[i] = numberField(this.left + 80, y, this.green[i], allowInfinite);
            yellowFields[i] = numberField(this.left + 164, y, this.yellow[i], allowInfinite);
            if (this.yellowFlashMode) {
                // 黄闪模式：相位框里的秒数照旧显示，但全部不能改
                // 绿灯框灰掉；黄灯框仍亮白字（只是锁住不让改），跟界面草图一致
                greenFields[i].setEditable(false);
                yellowFields[i].setUneditableColor(0xFFFFFF);
                yellowFields[i].setEditable(false);
            } else if (this.crossingMode) {
                if (i == 0) {
                    // 过街模式：相位 1 平时无限等待，绿灯 / 黄灯填「无限」且不能改
                    String infinite = Text.translatable("gui.jinzai_timely_advance.infinite").getString();
                    greenFields[i].setText(infinite);
                    greenFields[i].setEditable(false);
                    yellowFields[i].setText(infinite);
                    yellowFields[i].setEditable(false);
                } else if (i >= 2) {
                    // 过街模式只有相位 2 可以填
                    greenFields[i].setEditable(false);
                    yellowFields[i].setEditable(false);
                }
            }
        }

        // 最下面一行：保存 / 关闭 / 设置
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.jinzai_timely_advance.save"),
            button -> save()).dimensions(this.left + 40, this.top + 144, 64, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.jinzai_timely_advance.close"),
            button -> close()).dimensions(this.left + 112, this.top + 144, 64, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.jinzai_timely_advance.settings"), button -> {
            capture();
            // 秒数不合理就先别往下走，让玩家把数值改对
            if (!timesInRange() || this.client == null) {
                return;
            }
            this.client.setScreen(new ControllerSettingsScreen(this.pos, this.phaseCount, this.plateCount,
                this.green, this.yellow, this.builtInCountdown, this.lens, this.range, this.yellowFlash,
                this.crossingMode, this.redFlash5s, this.redYellow5s, this.greenNoFlash5s,
                this.yellowFlashMode));
        }).dimensions(this.left + 184, this.top + 144, 64, 18).build());
    }

    private TextFieldWidget numberField(int x, int y, int value, boolean allowInfinite) {
        TextFieldWidget field = new TextFieldWidget(this.textRenderer, x, y, 44, 16, Text.literal(""));
        field.setMaxLength(3);
        String infinite = Text.translatable("gui.jinzai_timely_advance.infinite").getString();
        field.setTextPredicate(text -> text.isEmpty() || text.matches("\\d{1,3}")
            || (allowInfinite && text.equals(infinite)));
        field.setText(String.valueOf(value));
        addDrawableChild(field);
        return field;
    }

    private void capture() {
        for (int i = 0; i < ROWS; i++) {
            this.green[i] = parseInt(greenFields[i], this.green[i]);
            this.yellow[i] = parseInt(yellowFields[i], this.yellow[i]);
        }
    }

    private static int parseInt(TextFieldWidget field, int fallback) {
        if (field == null) {
            return fallback;
        }
        String text = field.getText().trim();
        if (text.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    /** 按界面上现在填的值取每个相位的秒数（边输入边判断，不用先点保存）。 */
    private int[] currentGreen() {
        int[] values = new int[ROWS];
        for (int i = 0; i < ROWS; i++) {
            values[i] = parseInt(greenFields[i], this.green[i]);
        }
        return values;
    }

    private int[] currentYellow() {
        int[] values = new int[ROWS];
        for (int i = 0; i < ROWS; i++) {
            values[i] = parseInt(yellowFields[i], this.yellow[i]);
        }
        return values;
    }

    /** 灯位秒数、整轮秒数都在允许范围里吗（黄闪模式下相位框不可用，直接算通过）。 */
    private boolean timesInRange() {
        if (this.yellowFlashMode) {
            return true;
        }
        return SignalControllerBlockEntity.configInRange(this.phaseCount, currentGreen(), currentYellow(),
            this.crossingMode);
    }

    private void save() {
        capture();
        if (!timesInRange()) {
            // 数值不合理：留在界面上，红字提示已经显示在下面那行了
            return;
        }
        SignalClientNetworking.sendControllerConfig(this.pos, this.phaseCount, this.green, this.yellow,
            this.builtInCountdown, this.lens, this.range, this.yellowFlash,
            this.crossingMode, this.redFlash5s, this.redYellow5s, this.greenNoFlash5s,
            this.yellowFlashMode);
        close();
    }

    /** 按界面上现在填的值算整轮多少秒（边输入边变）。 */
    private int roundSeconds(int[] greenValues, int[] yellowValues) {
        if (this.crossingMode) {
            // 过街模式：相位 1 固定 20 秒倒计时 + 相位 2
            return SignalControllerBlockEntity.CROSSING_PHASE1_SECONDS
                + greenValues[1] + yellowValues[1];
        }
        int total = 0;
        for (int i = 0; i < this.phaseCount && i < ROWS; i++) {
            total += greenValues[i] + yellowValues[i];
        }
        return total;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.needsRebuild) {
            this.needsRebuild = false;
            clearAndInit();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int[] greenValues = currentGreen();
        int[] yellowValues = currentYellow();
        boolean inRange = this.yellowFlashMode
            || SignalControllerBlockEntity.configInRange(this.phaseCount, greenValues, yellowValues,
                this.crossingMode);

        renderBackground(context);
        super.render(context, mouseX, mouseY, delta);

        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
            this.width / 2, this.top, 0xFFFFFF);

        context.drawText(this.textRenderer, Text.translatable("gui.jinzai_timely_advance.phases"),
            this.left, this.top + 16, 0xFFFFFF, false);
        if (this.yellowFlashMode) {
            // 黄闪模式：提示直接写在两列上面——绿灯那列灰字「不可用」，黄灯那列黄字「黄闪」
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.yellow_flash_mode.green_header"),
                this.left + 80, this.top + 35, 0xAAAAAA, false);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.yellow_flash_mode.yellow_header"),
                this.left + 164, this.top + 35, 0xFFFF55, false);
        } else {
            context.drawText(this.textRenderer, Text.translatable("gui.jinzai_timely_advance.green"),
                this.left + 80, this.top + 35, 0xAAAAAA, false);
            context.drawText(this.textRenderer, Text.translatable("gui.jinzai_timely_advance.yellow"),
                this.left + 164, this.top + 35, 0xAAAAAA, false);
        }

        for (int i = 0; i < ROWS; i++) {
            int color = this.yellowFlashMode ? 0x707070 : (i < this.phaseCount ? 0xFFFFFF : 0x707070);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.phase", String.valueOf(i + 1)),
                this.left + 4, this.top + 51 + i * ROW_HEIGHT, color, false);
        }

        if (!this.yellowFlashMode) {
            // 黄闪模式里相位秒数不用算也不用显示整轮时长；提示已经放到两列表头了
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.round",
                    String.valueOf(roundSeconds(greenValues, yellowValues))),
                this.left + 4, this.top + 119, inRange ? 0xAAAAAA : 0xFF5555, false);
        }

        // 只有填错了才出现这一行红字，数值合理时这里空着
        if (!inRange) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.times_invalid"),
                this.left + WIDTH / 2, this.top + 131, 0xFF5555);
            // 超出范围的那几格描个红框，一眼看得出是哪格不对
            for (int i = 0; i < this.phaseCount && i < ROWS; i++) {
                if (greenFields[i] != null && !SignalControllerBlockEntity.greenInRange(greenValues[i])) {
                    markField(context, greenFields[i]);
                }
                if (yellowFields[i] != null && !SignalControllerBlockEntity.yellowInRange(yellowValues[i])) {
                    markField(context, yellowFields[i]);
                }
            }
        }

        // 提示统一放最下面：先绑了几个灯位，再说扳手/调试棒怎么用
        Text binding = this.plateCount > 0
            ? Text.translatable("gui.jinzai_timely_advance.plates_count", String.valueOf(this.plateCount))
            : Text.translatable("gui.jinzai_timely_advance.plates_none");
        context.drawText(this.textRenderer, binding,
            this.left + 4, this.top + 167, this.plateCount > 0 ? 0x55FF55 : 0xFFAA00, false);
        context.drawText(this.textRenderer, Text.translatable("gui.jinzai_timely_advance.tip.1"),
            this.left + 4, this.top + 179, 0xAAAAAA, false);
        context.drawText(this.textRenderer, Text.translatable("gui.jinzai_timely_advance.tip.2"),
            this.left + 4, this.top + 190, 0xAAAAAA, false);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** 给超范围的输入框描一圈红边。 */
    private static void markField(DrawContext context, TextFieldWidget field) {
        context.drawBorder(field.getX() - 1, field.getY() - 1, field.getWidth() + 2, field.getHeight() + 2,
            0xFFFF5555);
    }
}

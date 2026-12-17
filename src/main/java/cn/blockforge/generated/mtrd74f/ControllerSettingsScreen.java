package cn.blockforge.generated.mtrd74f;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * 相位设置里的「设置」二级界面：照用户画的草图排成左右两栏。
 *
 *   左边两个标签 —— 「灯位」「读秒」，点哪个，右边虚线框里就换成哪个的选项；
 *   灯位栏   —— 进入黄灯状态时是否黄闪、红灯结束前 5 秒是否闪烁、
 *               红灯最后 5 秒是否亮黄灯（红灯和黄灯一起亮，开了内置倒计时时不可用；
 *               它一打开，红闪就自动关掉且不可用）、绿灯最后 5 秒是否不闪烁；
 *   读秒栏   —— 是否启用内置读秒；打开后才有「倒计时灯位」单位 / 双位 / 混合，
 *               选双位或混合再出「显示范围」全部 / 15s / 9s。
 *
 * 点「完成」把开关连同相位秒数一起存回控制盒，然后回到相位设置界面；
 * 点「返回」不保存，直接回相位设置界面。
 */
public class ControllerSettingsScreen extends Screen {
    private static final int WIDTH = 316;
    private static final int TAB_W = 70;
    private static final int TAB_H = 20;
    private static final int TAB_GAP = 6;
    /** 右侧虚线框相对界面左边缘的位置和宽度。 */
    private static final int PANEL_LEFT = 76;
    private static final int PANEL_PAD = 8;
    private static final int ROW = 30;
    /** 虚线框顶部相对界面顶部的偏移（跟左边第一个标签齐平）。 */
    private static final int PANEL_TOP = 28;

    /** 左边两个标签。 */
    private enum Tab {
        LAMP,
        COUNTDOWN
    }

    private final BlockPos pos;
    private final int phaseCount;
    private final int plateCount;
    private final int[] green;
    private final int[] yellow;
    private boolean builtInCountdown;
    private CountdownLens lens;
    private CountdownRange range;
    private boolean yellowFlash;
    private final boolean crossingMode;
    private final boolean yellowFlashMode;
    private boolean redFlash5s;
    private boolean redYellow5s;
    private boolean greenNoFlash5s;
    private Tab tab = Tab.LAMP;

    private int left;
    private int top;
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int rowButtons;
    private boolean needsRebuild;

    public ControllerSettingsScreen(BlockPos pos, int phaseCount, int plateCount,
                                    int[] green, int[] yellow,
                                    boolean builtInCountdown, CountdownLens lens, CountdownRange range,
                                    boolean yellowFlash, boolean crossingMode,
                                    boolean redFlash5s, boolean redYellow5s,
                                    boolean greenNoFlash5s, boolean yellowFlashMode) {
        super(Text.translatable("screen.jinzai_timely_advance.controller_settings"));
        this.pos = pos;
        this.phaseCount = phaseCount;
        this.plateCount = plateCount;
        this.green = green.clone();
        this.yellow = yellow.clone();
        this.builtInCountdown = builtInCountdown;
        this.lens = lens == null ? CountdownLens.SINGLE : lens;
        this.range = range == null ? CountdownRange.ALL : range;
        this.yellowFlash = yellowFlash;
        this.crossingMode = crossingMode;
        this.yellowFlashMode = yellowFlashMode;
        this.redYellow5s = redYellow5s && !builtInCountdown;
        this.redFlash5s = redFlash5s && !this.redYellow5s;
        this.greenNoFlash5s = greenNoFlash5s;
    }

    private boolean showsLens() {
        return this.tab == Tab.COUNTDOWN && this.builtInCountdown;
    }

    private boolean showsRange() {
        return showsLens() && this.lens != CountdownLens.SINGLE;
    }

    /** 红灯最后 5 秒亮黄灯这个开关现在能不能点。 */
    private boolean redYellowAvailable() {
        return !this.builtInCountdown;
    }

    /** 红灯最后 5 秒闪烁这个开关现在能不能点：亮黄灯开着时不可用。 */
    private boolean redFlashAvailable() {
        return !this.redYellow5s;
    }

    /** 这个标签现在有几行内容（决定右边虚线框多高）。 */
    private int contentRows() {
        if (this.tab == Tab.LAMP) {
            return 4;
        }
        if (!this.builtInCountdown) {
            return 1;
        }
        return this.lens == CountdownLens.SINGLE ? 2 : 3;
    }

    @Override
    protected void init() {
        this.left = this.width / 2 - WIDTH / 2;
        this.panelW = WIDTH - PANEL_LEFT - 4;
        this.panelH = PANEL_PAD * 2 + contentRows() * ROW;

        int buttonsOffset = PANEL_TOP + this.panelH + 14;
        // 高度按行数最多的栏算死，切标签时标题和左边两个按钮不会上下跳
        int tallest = PANEL_TOP + PANEL_PAD * 2 + 4 * ROW + 14 + 18;
        this.top = Math.max(2, this.height / 2 - tallest / 2);
        this.panelX = this.left + PANEL_LEFT;
        this.panelY = this.top + PANEL_TOP;
        this.rowButtons = this.top + buttonsOffset;

        tabButton(Tab.LAMP, "gui.jinzai_timely_advance.tab.lamp", this.top + PANEL_TOP);
        tabButton(Tab.COUNTDOWN, "gui.jinzai_timely_advance.tab.countdown",
            this.top + PANEL_TOP + TAB_H + TAB_GAP);

        int toggleX = this.panelX + this.panelW - PANEL_PAD - 56;
        if (this.tab == Tab.LAMP) {
            addDrawableChild(ButtonWidget.builder(onOff(this.yellowFlash), button -> {
                this.yellowFlash = !this.yellowFlash;
                this.needsRebuild = true;
            }).dimensions(toggleX, rowY(0) + 5, 56, 18).build());
            ButtonWidget redFlashButton = ButtonWidget.builder(onOff(this.redFlash5s), button -> {
                if (!redFlashAvailable()) {
                    return;
                }
                this.redFlash5s = !this.redFlash5s;
                this.needsRebuild = true;
            }).dimensions(toggleX, rowY(1) + 5, 56, 18).build();
            redFlashButton.active = redFlashAvailable();
            addDrawableChild(redFlashButton);
            ButtonWidget redYellowButton = ButtonWidget.builder(onOff(this.redYellow5s), button -> {
                if (!redYellowAvailable()) {
                    return;
                }
                this.redYellow5s = !this.redYellow5s;
                if (this.redYellow5s) {
                    // 亮黄灯一开，红闪自动关掉
                    this.redFlash5s = false;
                }
                this.needsRebuild = true;
            }).dimensions(toggleX, rowY(2) + 5, 56, 18).build();
            redYellowButton.active = redYellowAvailable();
            addDrawableChild(redYellowButton);
            addDrawableChild(ButtonWidget.builder(onOff(this.greenNoFlash5s), button -> {
                this.greenNoFlash5s = !this.greenNoFlash5s;
                this.needsRebuild = true;
            }).dimensions(toggleX, rowY(3) + 5, 56, 18).build());
        } else {
            addDrawableChild(ButtonWidget.builder(onOff(this.builtInCountdown), button -> {
                this.builtInCountdown = !this.builtInCountdown;
                if (this.builtInCountdown) {
                    this.redYellow5s = false;
                }
                this.needsRebuild = true;
            }).dimensions(toggleX, rowY(0) + 5, 56, 18).build());
        }

        if (showsLens()) {
            int buttonW = 46;
            int gap = 3;
            int totalW = buttonW * 3 + gap * 2;
            int x = this.panelX + this.panelW - PANEL_PAD - totalW;
            for (CountdownLens candidate : CountdownLens.values()) {
                Text label = Text.literal(marker(this.lens == candidate)).append(candidate.displayName());
                final CountdownLens chosen = candidate;
                addDrawableChild(ButtonWidget.builder(label, button -> {
                    this.lens = chosen;
                    this.needsRebuild = true;
                }).dimensions(x, rowY(1) + 5, buttonW, 18).build());
                x += buttonW + gap;
            }
        }

        if (showsRange()) {
            int buttonW = 52;
            int gap = 3;
            int totalW = buttonW * 3 + gap * 2;
            int x = this.panelX + this.panelW - PANEL_PAD - totalW;
            for (CountdownRange candidate : CountdownRange.values()) {
                Text label = Text.literal(marker(this.range == candidate)).append(candidate.displayName());
                final CountdownRange chosen = candidate;
                addDrawableChild(ButtonWidget.builder(label, button -> {
                    this.range = chosen;
                    this.needsRebuild = true;
                }).dimensions(x, rowY(2) + 5, buttonW, 18).build());
                x += buttonW + gap;
            }
        }

        int bx = this.panelX + (this.panelW - 136) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.jinzai_timely_advance.done"),
            button -> saveAndBack()).dimensions(bx, this.rowButtons, 64, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.jinzai_timely_advance.back"),
            button -> back()).dimensions(bx + 72, this.rowButtons, 64, 18).build());
    }

    /** 左边一栏的标签按钮：选中的前面带个 ●。 */
    private void tabButton(Tab candidate, String key, int y) {
        Text label = Text.literal(marker(this.tab == candidate)).append(Text.translatable(key));
        addDrawableChild(ButtonWidget.builder(label, button -> {
            this.tab = candidate;
            this.needsRebuild = true;
        }).dimensions(this.left + 4, y, TAB_W, TAB_H).build());
    }

    /** 虚线框里第 row 行内容的顶边（标签文字、开关按钮都从这里往下排）。 */
    private int rowY(int row) {
        return this.panelY + PANEL_PAD + row * ROW;
    }

    private static String marker(boolean selected) {
        return selected ? "● " : "";
    }

    private void saveAndBack() {
        if (SignalControllerBlockEntity.configInRange(this.phaseCount, this.green, this.yellow,
            this.crossingMode, this.yellowFlashMode)) {
            SignalClientNetworking.sendControllerConfig(this.pos, this.phaseCount, this.green, this.yellow,
                this.builtInCountdown, this.lens, this.range, this.yellowFlash,
                this.crossingMode, this.redFlash5s, this.redYellow5s, this.greenNoFlash5s,
                this.yellowFlashMode);
        }
        back();
    }

    /** 回到相位设置界面（把当前填的秒数和开关一起带回去，界面上的状态才跟盒子对得上）。 */
    private void back() {
        if (this.client != null) {
            this.client.setScreen(new ControllerConfigScreen(this.pos, this.phaseCount, this.plateCount,
                this.green, this.yellow, this.builtInCountdown, this.lens, this.range, this.yellowFlash,
                this.crossingMode, this.redFlash5s, this.redYellow5s, this.greenNoFlash5s,
                this.yellowFlashMode));
        }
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
        renderBackground(context);
        drawPanel(context);
        super.render(context, mouseX, mouseY, delta);

        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
            this.width / 2, this.top, 0xFFFFFF);

        if (this.tab == Tab.LAMP) {
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.yellow_flash"),
                this.panelX + PANEL_PAD, rowY(0) + 6, 0xFFFFFF, false);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.yellow_flash.hint"),
                this.panelX + PANEL_PAD, rowY(0) + 18, 0x9C9C9C, false);
            int redFlashColor = redFlashAvailable() ? 0xFFFFFF : 0x808080;
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.red_flash_5s"),
                this.panelX + PANEL_PAD, rowY(1) + 6, redFlashColor, false);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.red_flash_5s.hint"),
                this.panelX + PANEL_PAD, rowY(1) + 18, 0x9C9C9C, false);
            int redYellowColor = redYellowAvailable() ? 0xFFFFFF : 0x808080;
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.red_yellow_5s"),
                this.panelX + PANEL_PAD, rowY(2) + 6, redYellowColor, false);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.red_yellow_5s.hint"),
                this.panelX + PANEL_PAD, rowY(2) + 18, 0x9C9C9C, false);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.green_no_flash_5s"),
                this.panelX + PANEL_PAD, rowY(3) + 6, 0xFFFFFF, false);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.green_no_flash_5s.hint"),
                this.panelX + PANEL_PAD, rowY(3) + 18, 0x9C9C9C, false);
        } else {
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.builtin_countdown"),
                this.panelX + PANEL_PAD, rowY(0) + 6, 0xFFFFFF, false);
            context.drawText(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.builtin_countdown.hint"),
                this.panelX + PANEL_PAD, rowY(0) + 18, 0x9C9C9C, false);
            if (showsLens()) {
                context.drawText(this.textRenderer,
                    Text.translatable("gui.jinzai_timely_advance.countdown_lens"),
                    this.panelX + PANEL_PAD, rowY(1) + 10, 0xFFFFFF, false);
            }
            if (showsRange()) {
                context.drawText(this.textRenderer,
                    Text.translatable("gui.jinzai_timely_advance.countdown_range"),
                    this.panelX + PANEL_PAD, rowY(2) + 10, 0xFFFFFF, false);
            }
        }
    }

    /** 右边那块的虚线框（照草图画成一段一段的线，框里垫一层淡黑底）。 */
    private void drawPanel(DrawContext context) {
        context.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 0x40000000);
        int color = 0xFFA8A8A8;
        int bottom = this.panelY + this.panelH - 1;
        int right = this.panelX + this.panelW - 1;
        for (int i = 0; i < this.panelW; i += 6) {
            int len = Math.min(3, this.panelW - i);
            context.fill(this.panelX + i, this.panelY, this.panelX + i + len, this.panelY + 1, color);
            context.fill(this.panelX + i, bottom, this.panelX + i + len, bottom + 1, color);
        }
        for (int j = 0; j < this.panelH; j += 6) {
            int len = Math.min(3, this.panelH - j);
            context.fill(this.panelX, this.panelY + j, this.panelX + 1, this.panelY + j + len, color);
            context.fill(right, this.panelY + j, right + 1, this.panelY + j + len, color);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static Text onOff(boolean value) {
        return Text.translatable(value
            ? "gui.jinzai_timely_advance.on" : "gui.jinzai_timely_advance.off");
    }
}

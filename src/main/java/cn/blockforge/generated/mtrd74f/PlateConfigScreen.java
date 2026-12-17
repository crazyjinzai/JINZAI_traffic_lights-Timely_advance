package cn.blockforge.generated.mtrd74f;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * 自定义指示灯的设置界面（扳手右键灯位打开）。
 *
 * 排版按用户这一轮给的草图（5c6713dd…jpg）重做：
 *   ┌───────────────────────────────┐
 *   │            自定义指示灯设置             │
 *   │ 图案     形态： [竖型][横型][竖型（计时）] │
 *   │ ┌────────┐                [横型（计时）] │
 *   │ │ ✓ 圆盘  │ 灯位： [红灯][黄灯][绿灯]      │
 *   │ │   左转  │        [黄闪][绿闪]           │
 *   │ │   直行  │ 读秒： [ 15 ] 秒               │
 *   │ │  ……    │                              │
 *   │ └────────┘                              │
 *   │            [ 保存 ]   [ 取消 ]            │
 *   └───────────────────────────────┘
 *   左边一整个列表是「图案」，右边从上到下是「形态 / 灯位 / 读秒」，
 *   「读秒」只在装饰模式的读秒灯位或「（计时）」形态时出现。
 *
 * 界面只改本地的选择，点「保存」才真正发给服务端：
 *   保存 —— 把图案 / 形态 / 灯位 / 秒数一起发过去，直接关掉界面，
 *           服务端回一句「已修改指示灯为【图案】，【形状】，【灯位】」；
 *   取消 —— 什么都不发，界面关掉。
 *   这样就不会再出现「图案保存了、读秒没保存」的情况（以前是两个保存按钮）。
 *
 * 可选项跟着图案走：
 *   圆盘 / 左转 / 直行 / 右转 / 掉头 / 自行车道 / 自行车道（左转） / 公交车道 /
 *   直行+右转 / 直行+左转 / 掉头+左转
 *       —— 形态：竖型、横型、竖型（计时）、横型（计时）
 *          灯位：红灯、黄灯、绿灯、黄闪、绿闪
 *          （选了「（计时）」形态以后黄灯那格要画倒计时数字，
 *            所以灯位里只留红灯、绿灯，黄灯 / 黄闪 / 绿闪自动藏起来）
 *   人行道 —— 形态：竖型、左右钛、竖型（计时）、左右钛（计时）；灯位：红灯、绿灯、绿闪
 *   人行道（纽约） —— 形态：美式；灯位：红灯、绿灯、绿闪
 *   读秒 —— 形态只有读秒；灯位：红灯、黄灯、绿灯；多一个「读秒」秒数框
 *   提示语 —— 形态只有一种；灯位：红灯、黄灯、绿灯、绿闪
 */
public class PlateConfigScreen extends Screen {
    /** 整块面板多宽（窗口太窄时会缩到这个宽度以内）。 */
    private static final int PANEL_W = 340;
    /** 面板左右留白。 */
    private static final int PAD = 10;
    /** 左边图案列表多宽、一行多高。 */
    private static final int LIST_W = 100;
    private static final int LIST_ROW_H = 16;
    /** 右边「形态 / 灯位 / 读秒」这三个字占的宽度，选项从它右边开始摆。 */
    private static final int LABEL_W = 26;
    private static final int BTN_H = 18;
    /** 一行选项占多高；一行放不下就往下挪这么多再排。 */
    private static final int ROW_H = 20;
    private static final int GAP = 4;
    private static final int COUNT_FIELD_W = 44;
    /** 列表相对面板顶部的位置（上面还有一行「图案」两个字）。 */
    private static final int HEADER_Y = 8;
    private static final int LIST_TOP = HEADER_Y + 14;

    private final BlockPos pos;
    private PlatePattern pattern;
    private PlateForm form;
    private int phase;
    private PlateColour colour;
    private final boolean bound;
    private final int phaseCount;
    private int countSeconds;
    private TextFieldWidget countField;
    /** 图案列表滚到第几行了（重建界面时保留，免得每点一下都跳回最上面）。 */
    private int listScroll;

    private int left;
    private int top;
    /** 这次实际用的面板宽度：窗口窄的时候按屏幕缩一点，免得界面伸出屏幕外。 */
    private int panelW;
    /** 右边那列字（形态 / 灯位 / 读秒）的 x。 */
    private int rightX;
    /** 右边选项从哪个 x 开始摆。 */
    private int buttonsX;
    /** 右边选项一共能用多宽。 */
    private int rightW;
    private int relFormTop;
    private int relThirdTop;
    private int relArrowTop;
    private int relCountTop;
    private int relButtonsY;
    private int panelHeight;
    private boolean needsRebuild;

    public PlateConfigScreen(BlockPos pos, PlatePattern pattern, PlateForm form, int phase,
                             PlateColour colour, boolean bound, int phaseCount, int countSeconds) {
        super(Text.translatable("screen.jinzai_timely_advance.plate"));
        this.pos = pos;
        this.pattern = pattern;
        this.form = form;
        this.phase = phase;
        this.colour = colour;
        this.bound = bound;
        this.phaseCount = phaseCount;
        this.countSeconds = Math.max(0, Math.min(SignalPlateBlockEntity.MAX_COUNT_SECONDS, countSeconds));
        // 老存档里可能是已经被藏起来的图案/形态，别让界面跟着错
        // （四灯式 / 双组合 / 五灯式的各个箭头组合都算同一组，不能因为不在列表里就退回圆盘）
        if (!this.pattern.selectable() && !this.pattern.hasArrowVariants()) {
            this.pattern = PlatePattern.CIRCLE;
        }
        if (!PlateForm.selectable(this.pattern, this.form)) {
            this.form = PlateForm.defaultFor(this.pattern);
        }
        if (!this.colour.allowedFor(this.pattern, this.form)) {
            this.colour = this.colour.fallbackWithoutYellow();
        }
    }

    @Override
    protected void init() {
        this.panelW = Math.min(PANEL_W, this.width - 16);
        this.left = this.width / 2 - this.panelW / 2;
        this.rightX = this.left + PAD + LIST_W + 14;
        this.buttonsX = this.rightX + LABEL_W;
        this.rightW = this.left + this.panelW - PAD - this.buttonsX;

        List<Option> forms = formOptions();
        List<Option> thirds = thirdOptions();
        List<Option> arrows = arrowOptions();
        int formRows = rowsNeeded(forms);
        int thirdRows = rowsNeeded(thirds);
        boolean arrowRow = showsArrow();
        int arrowRows = arrowRow ? rowsNeeded(arrows) : 0;

        // 先算每一行放在哪（都是相对面板顶部的偏移），再算出整块面板多高，好让它垂直居中
        this.relFormTop = HEADER_Y;
        this.relThirdTop = this.relFormTop + formRows * ROW_H + 4;
        int thirdBottom = this.relThirdTop + thirdRows * ROW_H;
        this.relArrowTop = thirdBottom + 6;
        int afterArrow = arrowRow ? this.relArrowTop + arrowRows * ROW_H : thirdBottom;
        this.relCountTop = afterArrow + 6;
        int contentBottom = showsCountField() ? this.relCountTop + BTN_H : afterArrow;
        int listHeight = Math.max(6 * LIST_ROW_H, contentBottom - LIST_TOP);
        this.relButtonsY = Math.max(LIST_TOP + listHeight, contentBottom) + 12;
        this.panelHeight = this.relButtonsY + BTN_H + 8;
        this.top = Math.max(20, (this.height - this.panelHeight) / 2);

        // 图案列表（左边那一整块，可以滚）
        List<PlatePattern> patterns = selectablePatterns();
        int listRows = Math.max(1, listHeight / LIST_ROW_H);
        int selectedIndex = patterns.indexOf(this.pattern);
        if (selectedIndex >= 0) {
            if (selectedIndex < this.listScroll) {
                this.listScroll = selectedIndex;
            } else if (selectedIndex >= this.listScroll + listRows) {
                this.listScroll = selectedIndex - listRows + 1;
            }
        }
        this.listScroll = Math.max(0, Math.min(this.listScroll, Math.max(0, patterns.size() - listRows)));
        addDrawableChild(new PatternList(this.left + PAD, this.top + LIST_TOP, LIST_W, listHeight, patterns));

        // 形态
        placeRow(this.top + this.relFormTop, forms);
        // 灯位（绑了控制盒时这里是第几相位）
        placeRow(this.top + this.relThirdTop, thirds);

        // 箭头：四灯式 / 五灯式选了绿灯 / 绿闪才出现；双组合红黄绿都用箭头，一直出现
        if (arrowRow) {
            placeRow(this.top + this.relArrowTop, arrows);
        }

        // 读秒秒数：只有装饰模式的读秒灯位 / 计时形态才有，保存按钮会一起提交
        if (showsCountField()) {
            this.countField = new TextFieldWidget(this.textRenderer,
                this.buttonsX, this.top + this.relCountTop, COUNT_FIELD_W, BTN_H, Text.literal(""));
            this.countField.setMaxLength(2);
            this.countField.setTextPredicate(text -> text.isEmpty() || text.matches("\\d{1,2}"));
            this.countField.setText(String.valueOf(this.countSeconds));
            addDrawableChild(this.countField);
        } else {
            this.countField = null;
        }

        // 最下面一排：保存 / 取消
        int saveW = 74;
        int cancelW = 74;
        int gap = 14;
        int startX = this.width / 2 - (saveW + gap + cancelW) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.jinzai_timely_advance.save"), button -> save())
            .dimensions(startX, this.top + this.relButtonsY, saveW, BTN_H).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.jinzai_timely_advance.cancel"), button -> close())
            .dimensions(startX + saveW + gap, this.top + this.relButtonsY, cancelW, BTN_H).build());
    }

    /** 界面上要列出来的图案（老的「左右人行道」不显示）。 */
    private static List<PlatePattern> selectablePatterns() {
        List<PlatePattern> list = new ArrayList<>();
        for (PlatePattern candidate : PlatePattern.selectableValues()) {
            list.add(candidate);
        }
        return list;
    }

    /** 这个图案能选的形态按钮。 */
    private List<Option> formOptions() {
        List<Option> options = new ArrayList<>();
        for (PlateForm candidate : PlateForm.selectableFor(this.pattern)) {
            Text label = marker(this.form == candidate, candidate.displayName());
            options.add(new Option(label, Math.max(46, this.textRenderer.getWidth(label) + 14), () -> {
                captureCount();
                this.form = candidate;
                // 换成「（计时）」形态：黄灯那格要画倒计时，灯位里就把黄灯 / 黄闪 / 绿闪藏起来
                normalizeColour();
                this.needsRebuild = true;
            }));
        }
        return options;
    }

    /**
     * 四灯式 / 五灯式选了绿灯 / 绿闪时，才在界面里多出「箭头」这一行；
     * 双组合红 / 黄 / 绿三种颜色都画箭头，所以箭头一直列出来。
     * 绑了控制盒时「灯位」那一行显示的是相位、看不到颜色，
     * 所以四灯式 / 五灯式绑上以后也把箭头列出来，方便先选好。
     */
    private boolean showsArrow() {
        if (this.pattern.isDualCombo()) {
            return true;
        }
        if (this.pattern.isFiveLight()) {
            return this.bound || this.colour == PlateColour.GREEN || this.colour == PlateColour.GREEN_FLASH;
        }
        return this.pattern.isFourLight()
            && (this.bound || this.colour == PlateColour.GREEN || this.colour == PlateColour.GREEN_FLASH);
    }

    /** 箭头这一行：按图案组列出对应的箭头组合。 */
    private List<Option> arrowOptions() {
        List<Option> options = new ArrayList<>();
        PlatePattern[] variants;
        if (this.pattern.isFourLight()) {
            variants = new PlatePattern[]{
                PlatePattern.FOUR_LIGHT_STRAIGHT_LEFT,
                PlatePattern.FOUR_LIGHT_STRAIGHT_RIGHT,
                PlatePattern.FOUR_LIGHT_UTURN_LEFT,
                PlatePattern.FOUR_LIGHT_UTURN_STRAIGHT,
            };
        } else if (this.pattern.isDualCombo()) {
            variants = new PlatePattern[]{
                PlatePattern.DUAL_COMBO_LEFT_STRAIGHT,
                PlatePattern.DUAL_COMBO_LEFT_RIGHT,
                PlatePattern.DUAL_COMBO_STRAIGHT_RIGHT,
                PlatePattern.DUAL_COMBO_UTURN_LEFT,
                PlatePattern.DUAL_COMBO_UTURN_STRAIGHT,
                PlatePattern.DUAL_COMBO_STRAIGHT_STRAIGHT,
            };
        } else if (this.pattern.isFiveLight()) {
            variants = new PlatePattern[]{
                PlatePattern.FIVE_LIGHT_LEFT_STRAIGHT_RIGHT,
                PlatePattern.FIVE_LIGHT_UTURN_LEFT_STRAIGHT,
            };
        } else {
            return options;
        }
        for (PlatePattern candidate : variants) {
            Text label = marker(this.pattern == candidate, candidate.arrowDisplayName());
            options.add(new Option(label, Math.max(46, this.textRenderer.getWidth(label) + 14), () -> {
                captureCount();
                this.pattern = candidate;
                this.needsRebuild = true;
            }));
        }
        return options;
    }

    /** 灯位这一行：绑了控制盒是「第几相位」，没绑是「红灯 / 黄灯 / 绿灯 / 黄闪 / 绿闪」。 */
    private List<Option> thirdOptions() {
        List<Option> options = new ArrayList<>();
        if (this.bound) {
            for (int i = 0; i < SignalControllerBlockEntity.MAX_PHASES; i++) {
                final int candidate = i;
                boolean usable = candidate < this.phaseCount;
                String sign = this.phase == candidate ? "● " : (usable ? "" : "× ");
                Text label = Text.literal(sign + (candidate + 1));
                options.add(new Option(label, 40, () -> {
                    captureCount();
                    this.phase = candidate;
                    this.needsRebuild = true;
                }));
            }
        } else {
            // 「（计时）」形态要拿黄灯那格画倒计时，所以黄灯 / 黄闪 / 绿闪不列出来
            for (PlateColour candidate : PlateColour.selectableFor(this.pattern, this.form)) {
                Text label = marker(this.colour == candidate, candidate.displayName());
                options.add(new Option(label, Math.max(40, this.textRenderer.getWidth(label) + 14), () -> {
                    captureCount();
                    this.colour = candidate;
                    this.needsRebuild = true;
                }));
            }
        }
        return options;
    }

    /** 这一排选项在右边那列里会占几行（只算行数，不摆按钮）。 */
    private int rowsNeeded(List<Option> options) {
        int rows = 1;
        int x = 0;
        for (Option option : options) {
            if (x > 0 && x + option.width() > this.rightW) {
                rows++;
                x = 0;
            }
            x += option.width() + GAP;
        }
        return rows;
    }

    /** 把一排选项从左往右摆开；右边放不下就换到下一行，返回这一排下面从哪开始。 */
    private int placeRow(int yTop, List<Option> options) {
        int x = 0;
        int y = yTop;
        for (Option option : options) {
            if (x > 0 && x + option.width() > this.rightW) {
                x = 0;
                y += ROW_H;
            }
            addDrawableChild(ButtonWidget.builder(option.label(), button -> option.action().run())
                .dimensions(this.buttonsX + x, y, option.width(), BTN_H).build());
            x += option.width() + GAP;
        }
        return y + BTN_H;
    }

    private static Text marker(boolean selected, Text name) {
        return Text.literal(selected ? "● " : "").append(name);
    }

    /** 读秒灯位和「（计时）」形态 + 装饰模式才给填秒数；绑了控制盒就跟着相位走。 */
    private boolean showsCountField() {
        return !this.bound && (this.pattern.isCountdown() || this.form.isTimed());
    }

    private void captureCount() {
        if (this.countField == null) {
            return;
        }
        String text = this.countField.getText().trim();
        if (!text.isEmpty()) {
            try {
                this.countSeconds = Math.max(0, Math.min(SignalPlateBlockEntity.MAX_COUNT_SECONDS,
                    Integer.parseInt(text)));
            } catch (NumberFormatException ignored) {
                // 填了怪东西就不动，保持原来的数字
            }
        }
    }

    /** 选图案：形态 / 灯位跟着换成这个图案能用的。 */
    private void selectPattern(PlatePattern candidate) {
        captureCount();
        if (candidate == this.pattern || candidate.sameGroup(this.pattern)) {
            return;
        }
        this.pattern = candidate;
        if (!PlateForm.selectable(candidate, this.form)) {
            this.form = PlateForm.defaultFor(candidate);
        }
        normalizeColour();
        this.needsRebuild = true;
    }

    /** 灯位换成新形态以后还看不看得见：看不见的（黄灯 / 黄闪 / 绿闪）挪到红或绿。 */
    private void normalizeColour() {
        if (!this.colour.allowedFor(this.pattern, this.form)) {
            this.colour = this.colour.fallbackWithoutYellow();
        }
    }

    /** 保存：图案 / 形态 / 灯位 / 秒数一起发过去，然后关掉界面等提示。 */
    private void save() {
        captureCount();
        SignalClientNetworking.sendPlateConfig(this.pos, this.pattern, this.form, this.phase,
            this.colour, this.countSeconds, true);
        close();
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
        // 先铺一块深色底：界面上的字是白/灰色的，野外背景太花时也能看清
        drawPanel(context);
        super.render(context, mouseX, mouseY, delta);

        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
            this.left + this.panelW / 2, this.top - 14, 0xFFFFFF);
        // 「图案」两个字在列表上方，其余三个字在各自那一行最左边
        context.drawTextWithShadow(this.textRenderer,
            Text.translatable("gui.jinzai_timely_advance.pattern"), this.left + PAD, this.top + HEADER_Y + 3, 0xFFFFFF);
        label(context, "gui.jinzai_timely_advance.form", this.relFormTop);
        label(context, "gui.jinzai_timely_advance.manual_colour", this.relThirdTop);
        if (showsArrow()) {
            label(context, "gui.jinzai_timely_advance.arrow", this.relArrowTop);
        }
        if (showsCountField()) {
            label(context, "gui.jinzai_timely_advance.countdown_row", this.relCountTop);
            context.drawTextWithShadow(this.textRenderer,
                Text.translatable("gui.jinzai_timely_advance.seconds_unit"),
                this.buttonsX + COUNT_FIELD_W + 6, this.top + this.relCountTop + 5, 0xFFFFFF);
        }
    }

    private void drawPanel(DrawContext context) {
        int x1 = this.left - 8;
        int y1 = this.top - 20;
        int x2 = this.left + this.panelW + 8;
        int y2 = this.top + this.panelHeight + 8;
        context.fill(x1, y1, x2, y2, 0xC8101010);
        context.drawBorder(x1, y1, x2 - x1, y2 - y1, 0xFF808080);
    }

    private void label(DrawContext context, String key, int row) {
        context.drawTextWithShadow(this.textRenderer, Text.translatable(key),
            this.rightX, this.top + row + 5, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** 一行选项：按钮上的字、多宽、点了干什么。 */
    private record Option(Text label, int width, Runnable action) {
    }

    /**
     * 左边的图案列表：一列图案，选中打「●」，右边有滚动条，滚轮可以上下翻。
     * 只是选中，不立刻生效；点最下面的「保存」才发给服务端。
     */
    private final class PatternList extends ClickableWidget {
        private final List<PlatePattern> patterns;

        private PatternList(int x, int y, int width, int height, List<PlatePattern> patterns) {
            super(x, y, width, height, Text.empty());
            this.patterns = patterns;
        }

        private int visibleRows() {
            return Math.max(1, this.height / LIST_ROW_H);
        }

        private int maxScroll() {
            return Math.max(0, this.patterns.size() - visibleRows());
        }

        @Override
        protected void renderButton(DrawContext context, int mouseX, int mouseY, float delta) {
            int x1 = getX();
            int y1 = getY();
            int x2 = x1 + this.width;
            int y2 = y1 + this.height;
            context.fill(x1, y1, x2, y2, 0xFF141414);
            context.drawBorder(x1, y1, this.width, this.height, 0xFF808080);

            int rows = visibleRows();
            for (int i = 0; i < rows; i++) {
                int index = PlateConfigScreen.this.listScroll + i;
                if (index >= this.patterns.size()) {
                    break;
                }
                int rowY = y1 + 1 + i * LIST_ROW_H;
                boolean hover = mouseX >= x1 + 1 && mouseX < x2 - 7
                    && mouseY >= rowY && mouseY < rowY + LIST_ROW_H;
                PlatePattern rowPattern = this.patterns.get(index);
                boolean selected = rowPattern == PlateConfigScreen.this.pattern
                    || rowPattern.sameGroup(PlateConfigScreen.this.pattern);
                if (selected) {
                    context.fill(x1 + 1, rowY, x2 - 1, rowY + LIST_ROW_H, 0xFF2F6B2F);
                } else if (hover) {
                    context.fill(x1 + 1, rowY, x2 - 1, rowY + LIST_ROW_H, 0xFF3C3C3C);
                }
                Text label = marker(selected, rowPattern.listName());
                context.drawTextWithShadow(PlateConfigScreen.this.textRenderer, label,
                    x1 + 7, rowY + 4, 0xFFFFFF);
            }

            // 滚动条：槽 + 滑块，滑块按「看得见几行 / 一共几行」的比例算长度
            int trackX = x2 - 6;
            context.fill(trackX, y1 + 2, trackX + 4, y2 - 2, 0xFF2A2A2A);
            int total = this.patterns.size();
            if (total > rows) {
                int trackH = this.height - 4;
                int thumbH = Math.max(12, trackH * rows / total);
                int thumbY = y1 + 2 + (trackH - thumbH) * PlateConfigScreen.this.listScroll / maxScroll();
                context.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, 0xFFB0B0B0);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            int index = PlateConfigScreen.this.listScroll + (int) Math.floor((mouseY - getY() - 1) / LIST_ROW_H);
            if (index >= 0 && index < this.patterns.size()) {
                selectPattern(this.patterns.get(index));
            }
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
            if (!this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            int step = amount > 0 ? -1 : 1;
            PlateConfigScreen.this.listScroll = Math.max(0,
                Math.min(maxScroll(), PlateConfigScreen.this.listScroll + step));
            return true;
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            this.appendDefaultNarrations(builder);
        }
    }
}

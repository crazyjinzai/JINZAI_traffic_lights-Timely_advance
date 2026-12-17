package cn.blockforge.generated.mtrd74f;

import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;

/**
 * 灯面形态：
 *   车行灯（圆盘 / 左转 / 直行 / 右转 / 掉头）—— 竖型、横型、竖型（计时）、横型（计时）；
 *   人行道 —— 竖型、左右钛、竖型（计时）、左右钛（计时）；
 *   人行道（纽约）—— 美式（照 r15 纽约灯壳那块显示面）；
 *   读秒 —— 读秒；
 *   提示语 —— 提示语（照 r12a 灯壳那块竖显示面）。
 *
 * 「（计时）」的形态跟普通形态的模型一模一样，只是多记住一件事：
 * 这块灯位要显示内嵌倒计时（数字画在空着的那格灯位里），
 * 绑到控制盒上时控制盒的「内置倒计时」会自动打开并设成双位 / 全部。
 * 这个标记存在方块实体里（见 SignalPlateBlockEntity#isTimed），
 * 方块状态里的 form 永远只写竖型 / 横型 / 左右钛，所以 blockstate 不用再加一大堆变体。
 *
 * 前两个老形态（人行道 / 左右人行道）已经并进「竖型 / 左右钛」里了，
 * 这里留着只为老存档里的方块还能读出来，界面上不再显示。
 * 顺序不能乱动：老存档里存的是序号，只能在末尾追加。
 */
public enum PlateForm implements StringIdentifiable {
    VERTICAL("vertical"),
    HORIZONTAL("horizontal"),
    PEDESTRIAN("pedestrian"),
    PEDESTRIAN_SIDE("pedestrian_side"),
    LEFT_RIGHT("left_right"),
    AMERICAN("american"),
    COUNTDOWN("countdown"),
    PROMPT("prompt"),
    /** 竖型（计时） */
    VERTICAL_TIMED("vertical_timed"),
    /** 横型（计时） */
    HORIZONTAL_TIMED("horizontal_timed"),
    /** 左右钛（计时） */
    LEFT_RIGHT_TIMED("left_right_timed"),
    /** 四灯式：固定横排四盏灯（红、黄、两盏绿灯箭头），没有竖型 / 横型之分。 */
    FOUR_LIGHT("four_light"),
    /** 四灯式（计时） */
    FOUR_LIGHT_TIMED("four_light_timed"),
    /** 双组合：固定竖排三行、每行两盏灯（两个箭头并排），没有竖型 / 横型之分。 */
    DUAL_COMBO("dual_combo"),
    /** 双组合（计时） */
    DUAL_COMBO_TIMED("dual_combo_timed");

    private final String id;

    PlateForm(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    /** 带「（计时）」的形态：要比普通形态多显示内嵌倒计时。 */
    public boolean isTimed() {
        return this == VERTICAL_TIMED || this == HORIZONTAL_TIMED || this == LEFT_RIGHT_TIMED
            || this == FOUR_LIGHT_TIMED || this == DUAL_COMBO_TIMED;
    }

    /** 去掉「（计时）」以后是哪个普通形态（决定用哪套模型、灯位怎么摆）。 */
    public PlateForm baseForm() {
        switch (this) {
            case VERTICAL_TIMED:
                return VERTICAL;
            case HORIZONTAL_TIMED:
                return HORIZONTAL;
            case LEFT_RIGHT_TIMED:
                return LEFT_RIGHT;
            case FOUR_LIGHT_TIMED:
                return FOUR_LIGHT;
            case DUAL_COMBO_TIMED:
                return DUAL_COMBO;
            default:
                return this;
        }
    }

    /** 普通形态对应的「（计时）」形态；没有计时的（美式 / 读秒 / 提示语）返回自己。 */
    public PlateForm timedForm() {
        switch (this) {
            case VERTICAL:
                return VERTICAL_TIMED;
            case HORIZONTAL:
                return HORIZONTAL_TIMED;
            case LEFT_RIGHT:
                return LEFT_RIGHT_TIMED;
            case FOUR_LIGHT:
                return FOUR_LIGHT_TIMED;
            case DUAL_COMBO:
                return DUAL_COMBO_TIMED;
            default:
                return this;
        }
    }

    /** 这个形态有没有空着的灯位可以画倒计时数字（车行灯是黄灯灯位，人行道是空着的那格）。 */
    public boolean canShowDigits() {
        PlateForm base = baseForm();
        return base == VERTICAL || base == HORIZONTAL || base == LEFT_RIGHT
            || base == PEDESTRIAN || base == PEDESTRIAN_SIDE || base == FOUR_LIGHT
            || base == DUAL_COMBO;
    }

    /** 这个形态有没有模型：车行灯只有竖型/横型，人行道类除了横型都有。 */
    public boolean allowedFor(PlatePattern pattern) {
        if (pattern.isFourLight()) {
            return this == FOUR_LIGHT || this == FOUR_LIGHT_TIMED;
        }
        if (pattern.isDualCombo()) {
            return this == DUAL_COMBO || this == DUAL_COMBO_TIMED;
        }
        if (pattern.isFiveLight()) {
            return this == HORIZONTAL || this == HORIZONTAL_TIMED;
        }
        if (pattern.isPedestrianThree()) {
            return this == VERTICAL || this == VERTICAL_TIMED;
        }
        if (pattern.isPrompt()) {
            return this == PROMPT;
        }
        if (pattern.isCountdown()) {
            return this == COUNTDOWN;
        }
        if (pattern.isVehicle()) {
            return this == VERTICAL || this == HORIZONTAL
                || this == VERTICAL_TIMED || this == HORIZONTAL_TIMED;
        }
        if (pattern.isAmerican()) {
            return this == AMERICAN;
        }
        // 人行道（含老存档里的「左右人行道」）：竖型 / 左右钛 和它们的计时版
        return this != HORIZONTAL && this != HORIZONTAL_TIMED && this != AMERICAN;
    }

    /** 界面上给这个图案显示哪几个形态按钮。 */
    public static PlateForm[] selectableFor(PlatePattern pattern) {
        if (pattern.isFourLight()) {
            return new PlateForm[]{FOUR_LIGHT, FOUR_LIGHT_TIMED};
        }
        if (pattern.isDualCombo()) {
            return new PlateForm[]{DUAL_COMBO, DUAL_COMBO_TIMED};
        }
        if (pattern.isFiveLight()) {
            return new PlateForm[]{HORIZONTAL, HORIZONTAL_TIMED};
        }
        if (pattern.isPedestrianThree()) {
            return new PlateForm[]{VERTICAL, VERTICAL_TIMED};
        }
        if (pattern.isPrompt()) {
            return new PlateForm[]{PROMPT};
        }
        if (pattern.isCountdown()) {
            return new PlateForm[]{COUNTDOWN};
        }
        if (pattern == PlatePattern.NEWYORK) {
            return new PlateForm[]{AMERICAN};
        }
        if (pattern.isVehicle()) {
            return new PlateForm[]{VERTICAL, HORIZONTAL, VERTICAL_TIMED, HORIZONTAL_TIMED};
        }
        return new PlateForm[]{VERTICAL, LEFT_RIGHT, VERTICAL_TIMED, LEFT_RIGHT_TIMED};
    }

    public static boolean selectable(PlatePattern pattern, PlateForm form) {
        for (PlateForm candidate : selectableFor(pattern)) {
            if (candidate == form) {
                return true;
            }
        }
        return false;
    }

    public Text displayName() {
        return Text.translatable("text." + TrafficLightMod.MOD_ID + ".form." + id);
    }

    public static PlateForm defaultFor(PlatePattern pattern) {
        if (pattern.isFourLight()) {
            return FOUR_LIGHT;
        }
        if (pattern.isDualCombo()) {
            return DUAL_COMBO;
        }
        if (pattern.isFiveLight()) {
            return HORIZONTAL;
        }
        if (pattern.isPedestrianThree()) {
            return VERTICAL;
        }
        if (pattern.isPrompt()) {
            return PROMPT;
        }
        if (pattern.isCountdown()) {
            return COUNTDOWN;
        }
        if (pattern == PlatePattern.NEWYORK) {
            return AMERICAN;
        }
        if (pattern == PlatePattern.PEDESTRIAN_DOUBLE) {
            return PEDESTRIAN_SIDE;
        }
        return VERTICAL;
    }

    public static PlateForm byOrdinal(int ordinal) {
        PlateForm[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return VERTICAL;
        }
        return values[ordinal];
    }

    @Override
    public String asString() {
        return id;
    }

    @Override
    public String toString() {
        return id;
    }
}

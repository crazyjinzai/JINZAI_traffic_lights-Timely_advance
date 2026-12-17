package cn.blockforge.generated.mtrd74f;

import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;

/** 灯面图案。id 同时是贴图 / 模型文件名里的一段。 */
public enum PlatePattern implements StringIdentifiable {
    CIRCLE("circle", true),
    LEFT("left", true),
    STRAIGHT("straight", true),
    RIGHT("right", true),
    UTURN("uturn", true),
    /** 自行车道：贴图来自用户这一轮发的 bike_lane_1~3（绿 / 黄 / 红），灯位跟圆盘一样。 */
    BIKE_LANE("bike_lane", true),
    /** 公交车道：贴图来自 brt_1~3（红 / 黄 / 绿），灯位跟圆盘一样。 */
    BUS_LANE("bus_lane", true),
    PEDESTRIAN("pedestrian", false),
    PEDESTRIAN_DOUBLE("pedestrian_double", false),
    NEWYORK("newyork", false),
    COUNTDOWN("countdown", false),
    /** 提示语：一块竖着的文字牌，只有文字，没有灯壳。 */
    PROMPT("prompt", false),
    /** 直行+右转：贴图来自「直行_右转-2.zip」（1 红 / 2 黄 / 3 绿），灯位跟圆盘一样。 */
    STRAIGHT_RIGHT("straight_right", true),
    /** 直行+左转：贴图来自「直行_左转.zip」（1 红 / 2 黄 / 3 绿）。 */
    STRAIGHT_LEFT("straight_left", true),
    /** 掉头+左转：贴图来自「掉头_左转.zip」（1 红 / 2 黄 / 3 绿）。 */
    UTURN_LEFT("uturn_left", true),
    /**
     * 四灯式：第一格红色圆盘、第二格黄色圆盘、第三四格是两盏绿色箭头灯。
     * 四个箭头组合各存一个枚举值（存档里读的是枚举名，界面上合起来显示成一个「四灯式」，
     * 箭头选项在第二列单独切换）。
     */
    FOUR_LIGHT_STRAIGHT_LEFT("four_light_sl", true),
    FOUR_LIGHT_STRAIGHT_RIGHT("four_light_sr", true),
    FOUR_LIGHT_UTURN_LEFT("four_light_ul", true),
    FOUR_LIGHT_UTURN_STRAIGHT("four_light_us", true),
    /** 人行道（三灯式）：第一格红灯人、第二格绿灯人、第三格固定双位倒计时。 */
    PEDESTRIAN_THREE("pedestrian_three", false),
    /** 自行车道（左转）：贴图来自用户这一轮发的 bike_lane_4~6（4 红 / 5 黄 / 6 绿），灯位跟圆盘一样。 */
    BIKE_LANE_LEFT("bike_lane_left", true),
    /**
     * 双组合：竖排三行（红 / 黄 / 绿），每行两盏灯并排显示两个箭头的组合。
     * 六个箭头组合各存一个枚举值（界面上合起来显示成一个「双组合」，箭头选项单独切换）。
     */
    DUAL_COMBO_LEFT_STRAIGHT("dual_combo_ls", true),
    DUAL_COMBO_LEFT_RIGHT("dual_combo_lr", true),
    DUAL_COMBO_STRAIGHT_RIGHT("dual_combo_sr", true),
    DUAL_COMBO_UTURN_LEFT("dual_combo_ul", true),
    DUAL_COMBO_UTURN_STRAIGHT("dual_combo_us", true),
    DUAL_COMBO_STRAIGHT_STRAIGHT("dual_combo_ss", true),
    /**
     * 五灯式：横排五盏灯，第一盏红圆盘、第二盏黄圆盘、后三盏绿灯箭头。
     * 两个箭头组合各存一个枚举值（界面上合起来显示成一个「五灯式」，箭头选项单独切换）。
     */
    FIVE_LIGHT_LEFT_STRAIGHT_RIGHT("five_light_lsr", true),
    FIVE_LIGHT_UTURN_LEFT_STRAIGHT("five_light_uls", true);

    private final String id;
    private final boolean vehicle;

    PlatePattern(String id, boolean vehicle) {
        this.id = id;
        this.vehicle = vehicle;
    }

    public boolean isVehicle() {
        return vehicle;
    }

    /** 四灯式（四个箭头组合共用一套界面选项和模型摆法）。 */
    public boolean isFourLight() {
        return this == FOUR_LIGHT_STRAIGHT_LEFT || this == FOUR_LIGHT_STRAIGHT_RIGHT
            || this == FOUR_LIGHT_UTURN_LEFT || this == FOUR_LIGHT_UTURN_STRAIGHT;
    }

    public static PlatePattern fourLightRepresentative() {
        return FOUR_LIGHT_STRAIGHT_LEFT;
    }

    /** 双组合（六个箭头组合共用一套界面选项和模型摆法）。 */
    public boolean isDualCombo() {
        return this == DUAL_COMBO_LEFT_STRAIGHT || this == DUAL_COMBO_LEFT_RIGHT
            || this == DUAL_COMBO_STRAIGHT_RIGHT || this == DUAL_COMBO_UTURN_LEFT
            || this == DUAL_COMBO_UTURN_STRAIGHT || this == DUAL_COMBO_STRAIGHT_STRAIGHT;
    }

    /** 五灯式（两个箭头组合共用一套界面选项和模型摆法）。 */
    public boolean isFiveLight() {
        return this == FIVE_LIGHT_LEFT_STRAIGHT_RIGHT || this == FIVE_LIGHT_UTURN_LEFT_STRAIGHT;
    }

    /** 四灯式 / 双组合 / 五灯式：界面上按一组显示，箭头选项单独切换。 */
    public boolean hasArrowVariants() {
        return isFourLight() || isDualCombo() || isFiveLight();
    }

    /** 两个枚举值是不是同一个「带箭头选项」的图案组。 */
    public boolean sameGroup(PlatePattern other) {
        if (other == null) {
            return false;
        }
        return (isFourLight() && other.isFourLight())
            || (isDualCombo() && other.isDualCombo())
            || (isFiveLight() && other.isFiveLight());
    }

    /** 人行道（三灯式）：竖排红人、绿人、双位倒计时。 */
    public boolean isPedestrianThree() {
        return this == PEDESTRIAN_THREE;
    }

    /** 人行道系列（竖型 / 左右钛 / 三灯式 / 纽约）：混合倒计时里显示双位。 */
    public boolean isPedestrianSeries() {
        return this == PEDESTRIAN || this == PEDESTRIAN_DOUBLE
            || this == NEWYORK || this == PEDESTRIAN_THREE;
    }

    /** 读秒：整块显示盒子，只有一个形态，数字是渲染的时候现画的。 */
    public boolean isCountdown() {
        return this == COUNTDOWN;
    }

    /** 人行道（纽约）：一盏方形显示面，形态只有美式。 */
    public boolean isAmerican() {
        return this == NEWYORK;
    }

    /** 提示语：参考 r12a 灯壳那块竖显示面的文字牌，形态只有一种。 */
    public boolean isPrompt() {
        return this == PROMPT;
    }

    /**
     * 界面上还显不显示这个图案。
     * 左右人行道已经并进「形态 = 左右钛」，纽约人行道改名「人行道（纽约）」，
     * 老枚举值留着只为老存档能读出来。
     */
    public boolean selectable() {
        if (this == PEDESTRIAN_DOUBLE) {
            return false;
        }
        // 四灯式 / 双组合 / 五灯式在图案列表里只列一行（用代表值），
        // 其余的箭头组合靠「箭头」那一行切换
        if (isFourLight()) {
            return this == FOUR_LIGHT_STRAIGHT_LEFT;
        }
        if (isDualCombo()) {
            return this == DUAL_COMBO_LEFT_STRAIGHT;
        }
        if (isFiveLight()) {
            return this == FIVE_LIGHT_LEFT_STRAIGHT_RIGHT;
        }
        return true;
    }

    public static PlatePattern[] selectableValues() {
        java.util.List<PlatePattern> list = new java.util.ArrayList<>();
        for (PlatePattern pattern : values()) {
            if (pattern.selectable()) {
                list.add(pattern);
            }
        }
        return list.toArray(new PlatePattern[0]);
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        if (isFourLight()) {
            return "text." + TrafficLightMod.MOD_ID + ".pattern.four_light";
        }
        if (isDualCombo()) {
            return "text." + TrafficLightMod.MOD_ID + ".pattern.dual_combo";
        }
        if (isFiveLight()) {
            return "text." + TrafficLightMod.MOD_ID + ".pattern.five_light";
        }
        return "text." + TrafficLightMod.MOD_ID + ".pattern." + id;
    }

    /** 四灯式 / 双组合 / 五灯式各个箭头选项各自的文字。 */
    public Text arrowDisplayName() {
        String key;
        switch (this) {
            case FOUR_LIGHT_STRAIGHT_RIGHT:
                key = "sr";
                break;
            case FOUR_LIGHT_UTURN_LEFT:
                key = "ul";
                break;
            case FOUR_LIGHT_UTURN_STRAIGHT:
                key = "us";
                break;
            case FOUR_LIGHT_STRAIGHT_LEFT:
                key = "sl";
                break;
            case DUAL_COMBO_LEFT_RIGHT:
                key = "dual_lr";
                break;
            case DUAL_COMBO_STRAIGHT_RIGHT:
                key = "dual_sr";
                break;
            case DUAL_COMBO_UTURN_LEFT:
                key = "dual_ul";
                break;
            case DUAL_COMBO_UTURN_STRAIGHT:
                key = "dual_us";
                break;
            case DUAL_COMBO_STRAIGHT_STRAIGHT:
                key = "dual_ss";
                break;
            case DUAL_COMBO_LEFT_STRAIGHT:
                key = "dual_ls";
                break;
            case FIVE_LIGHT_UTURN_LEFT_STRAIGHT:
                key = "five_uls";
                break;
            case FIVE_LIGHT_LEFT_STRAIGHT_RIGHT:
                key = "five_lsr";
                break;
            default:
                key = "sl";
                break;
        }
        return Text.translatable("text." + TrafficLightMod.MOD_ID + ".arrow." + key);
    }

    /** 保存以后聊天栏里的完整名字：四灯式 / 双组合 / 五灯式带上箭头组合。 */
    public Text displayName() {
        if (hasArrowVariants()) {
            return Text.translatable("text." + TrafficLightMod.MOD_ID + ".pattern.four_light.with",
                Text.translatable(translationKey()), arrowDisplayName());
        }
        return Text.translatable(translationKey());
    }

    /** 图案列表里那一行用的短名字：四灯式 / 双组合 / 五灯式只写图案名。 */
    public Text listName() {
        if (hasArrowVariants()) {
            return Text.translatable(translationKey());
        }
        return displayName();
    }

    public static PlatePattern byOrdinal(int ordinal) {
        PlatePattern[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return CIRCLE;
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

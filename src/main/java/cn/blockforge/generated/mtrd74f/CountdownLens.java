package cn.blockforge.generated.mtrd74f;

import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;

/**
 * 相位设置里的「倒计时灯位」：黄灯灯位（人行道是空着的那一格）里画几位数字。
 *
 *   SINGLE —— 单位：最后 9 秒画一位数（上一版的单数读秒）；
 *   DOUBLE —— 双位：上海那种两位数字，显示范围另外选（全部 / 15s / 9s）；
 *   MIXED  —— 混合：车行灯（竖型 / 横型）一律单位、第 9 秒开始倒数，
 *             所有人行道系列一律双位；读秒灯位和提示语不受影响。
 *
 * 顺序不能乱动：存档里存的是序号，只能在末尾追加。
 */
public enum CountdownLens implements StringIdentifiable {
    SINGLE("single"),
    DOUBLE("double"),
    MIXED("mixed");

    private final String id;

    CountdownLens(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public Text displayName() {
        return Text.translatable("text." + TrafficLightMod.MOD_ID + ".lens." + id);
    }

    public static CountdownLens byOrdinal(int ordinal) {
        CountdownLens[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return SINGLE;
        }
        return values[ordinal];
    }

    @Override
    public String asString() {
        return id;
    }
}

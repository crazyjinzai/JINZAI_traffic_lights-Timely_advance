package cn.blockforge.generated.mtrd74f;

import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;

/**
 * 灯面颜色。
 * FLASH 是黄闪、GREEN_FLASH 是绿闪（都是动画贴图）。
 * 顺序不能乱动：老存档里存的是序号，只能在末尾追加。
 *
 * lightLevel 就是灯位的内置发光：亮着的灯位本身发 15 级光，
 * 灯面朝着的那面空气被自己照亮，所以夜里灯面也是亮的（不用光影也有发光的感觉），
 * 地面和墙上还会落下一圈光，跟真灯一样。
 */
public enum PlateColour implements StringIdentifiable {
    RED("red", 15),
    YELLOW("yellow", 15),
    GREEN("green", 15),
    FLASH("flash", 15),
    GREEN_FLASH("green_flash", 15),
    /** 红闪：只在相位里「红灯最后 5 秒闪烁」时出现，装饰模式不列出来。 */
    RED_FLASH("red_flash", 15),
    /**
     * 红黄同亮：只在相位里「红灯最后 5 秒亮黄灯」时出现（类似英国的红灯 + 黄灯一起亮），
     * 模型里红灯格和黄灯格同时画出来，装饰模式不列出来。
     */
    RED_YELLOW("red_yellow", 15);

    private final String id;
    private final int lightLevel;

    PlateColour(String id, int lightLevel) {
        this.id = id;
        this.lightLevel = lightLevel;
    }

    public String id() {
        return id;
    }

    public int lightLevel() {
        return lightLevel;
    }

    /**
     * 装饰模式能选哪些颜色（界面上这一行叫「灯位」）：
     *   车行灯 —— 红、黄、绿、黄闪、绿闪；
     *   人行道 / 人行道（纽约）—— 只有红、绿、绿闪（真人像灯没有黄灯）；
     *   读秒 —— 红、黄、绿；
     *   提示语 —— 红、黄、绿、绿闪（四张字牌）。
     */
    public boolean allowedFor(PlatePattern pattern) {
        // 红闪 / 红黄同亮只由相位设置触发，装饰模式不提供
        if (this == RED_FLASH || this == RED_YELLOW) {
            return false;
        }
        // 提示语：红（禁止通行）、黄（注意安全）、绿（安全通行）、绿闪，四张牌子各一张贴图
        if (pattern.isPrompt()) {
            return this == RED || this == YELLOW || this == GREEN || this == GREEN_FLASH;
        }
        // 读秒灯位：红、黄、绿三种数字颜色，没有闪烁
        if (pattern.isCountdown()) {
            return this == RED || this == YELLOW || this == GREEN;
        }
        if (pattern.isVehicle()) {
            return true;
        }
        return this == RED || this == GREEN || this == GREEN_FLASH;
    }

    /**
     * 界面上真正列出来的灯位（图案 + 形态一起看）：
     * 选了「竖型（计时）」「横型（计时）」以后，黄灯那一格要拿去画倒计时数字，
     * 所以黄灯、黄闪、绿闪三个选项都藏起来，只留红灯和绿灯。
     */
    public boolean allowedFor(PlatePattern pattern, PlateForm form) {
        if (!allowedFor(pattern)) {
            return false;
        }
        if (form.isTimed() && (this == YELLOW || this == FLASH || this == GREEN_FLASH)) {
            return false;
        }
        return true;
    }

    public static PlateColour[] selectableFor(PlatePattern pattern) {
        java.util.List<PlateColour> list = new java.util.ArrayList<>();
        for (PlateColour colour : values()) {
            if (colour.allowedFor(pattern)) {
                list.add(colour);
            }
        }
        return list.toArray(new PlateColour[0]);
    }

    public static PlateColour[] selectableFor(PlatePattern pattern, PlateForm form) {
        java.util.List<PlateColour> list = new java.util.ArrayList<>();
        for (PlateColour colour : values()) {
            if (colour.allowedFor(pattern, form)) {
                list.add(colour);
            }
        }
        return list.toArray(new PlateColour[0]);
    }

    /**
     * 形态换成「（计时）」时，原来选着黄灯 / 黄闪 / 绿闪的那几个选项已经藏起来了，
     * 这里把它们挪到一个还看得见的灯位上（黄类 → 红，绿闪 → 绿），
     * 免得界面上一个都没选中、保存下去却是个看不见的灯位。
     */
    public PlateColour fallbackWithoutYellow() {
        if (this == GREEN_FLASH) {
            return GREEN;
        }
        return RED;
    }

    public Text displayName() {
        return Text.translatable("text." + TrafficLightMod.MOD_ID + ".colour." + id);
    }

    public static PlateColour byOrdinal(int ordinal) {
        PlateColour[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return RED;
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

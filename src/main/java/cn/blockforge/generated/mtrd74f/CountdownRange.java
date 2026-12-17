package cn.blockforge.generated.mtrd74f;

import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;

/**
 * 相位设置里「双位」倒计时的显示范围：
 *
 *   ALL     —— 全部：从绿灯开始（红灯从上一相位结束）就一直倒数；
 *   FIFTEEN —— 15s：最后 15 秒才开始显示；
 *   NINE    —— 9s：最后 9 秒才开始显示。
 *
 * 只有双位倒计时才用得上这个范围；单位倒计时固定最后 9 秒。
 * 顺序不能乱动：存档里存的是序号，只能在末尾追加。
 */
public enum CountdownRange implements StringIdentifiable {
    ALL("all", 0),
    FIFTEEN("15s", 15),
    NINE("9s", 9);

    private final String id;
    private final int seconds;

    CountdownRange(String id, int seconds) {
        this.id = id;
        this.seconds = seconds;
    }

    public String id() {
        return id;
    }

    /** 还剩多少秒以内才显示；0 = 全部时间都显示。 */
    public int seconds() {
        return seconds;
    }

    public boolean showsAt(long remainingSeconds) {
        return seconds <= 0 || remainingSeconds <= seconds;
    }

    public Text displayName() {
        return Text.translatable("text." + TrafficLightMod.MOD_ID + ".range." + id);
    }

    public static CountdownRange byOrdinal(int ordinal) {
        CountdownRange[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return ALL;
        }
        return values[ordinal];
    }

    @Override
    public String asString() {
        return id;
    }
}

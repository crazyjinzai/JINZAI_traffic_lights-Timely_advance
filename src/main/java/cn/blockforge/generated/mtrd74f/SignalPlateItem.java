package cn.blockforge.generated.mtrd74f;

import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;

/**
 * 自定义指示灯物品：放下时用这个物品对应的图案（默认就是圆盘）。
 *
 * 现在物品栏里只摆出一个「自定义指示灯」，图案在灯位上拿扳手打开设置界面换；
 * 其余图案的物品还注册着（老存档里可能还有），但不再摆出来，名字也统一叫自定义指示灯。
 * 按要求不再往物品上写提示文字。
 */
public class SignalPlateItem extends BlockItem {
    private final PlatePattern pattern;

    public SignalPlateItem(Block block, Settings settings, PlatePattern pattern) {
        super(block, settings);
        this.pattern = pattern;
    }

    public PlatePattern getPattern() {
        return pattern;
    }
}

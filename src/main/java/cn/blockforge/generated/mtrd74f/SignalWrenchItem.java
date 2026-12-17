package cn.blockforge.generated.mtrd74f;

import java.util.List;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

/**
 * 扳手：用来调灯位本身显示什么。
 *
 * 已经绑了控制盒的灯位：右键一下换下一个相位（第 1 个 → 第 2 个 → … → 回到第 1 个）。
 * 没绑控制盒的灯位（装饰模式）：右键一下换颜色（红 → 黄 → 绿 → 黄闪）。
 * 潜行右键打开自定义指示灯设置界面，换图案和形态。
 */
public class SignalWrenchItem extends Item {
    public SignalWrenchItem(Settings settings) {
        super(settings);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.translatable("item." + TrafficLightMod.MOD_ID + "." + TrafficLightMod.WRENCH_ITEM_ID + ".tip.1").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("item." + TrafficLightMod.MOD_ID + "." + TrafficLightMod.WRENCH_ITEM_ID + ".tip.2").formatted(Formatting.DARK_GRAY));
    }
}

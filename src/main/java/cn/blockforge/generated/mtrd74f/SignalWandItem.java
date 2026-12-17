package cn.blockforge.generated.mtrd74f;

import java.util.List;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 调试棒：只干一件事 —— 把灯位绑到控制盒上。
 *
 * 用法：右键控制盒开始绑定（这根棒子就记住了那个控制盒），
 * 然后拿它右键要控制的灯位，灯位就归那个控制盒管；再点一次控制盒结束绑定。
 * 一根调试棒同时只能绑一个控制盒，换第二个会提示先解绑上一个。
 *
 * 控制盒被拆掉时，所有记着它的调试棒会自动恢复成未绑定（见 unbindEverywhere）。
 */
public class SignalWandItem extends Item {
    private static final String BOUND = "BoundController";

    public SignalWandItem(Settings settings) {
        super(settings);
    }

    /** 这根调试棒现在绑在哪个控制盒上，没绑就是 null。 */
    public static BlockPos boundController(ItemStack stack) {
        NbtCompound nbt = stack.getOrCreateNbt();
        return nbt.contains(BOUND) ? BlockPos.fromLong(nbt.getLong(BOUND)) : null;
    }

    public static void bindTo(ItemStack stack, BlockPos controllerPos) {
        stack.getOrCreateNbt().putLong(BOUND, controllerPos.asLong());
    }

    public static void unbind(ItemStack stack) {
        stack.getOrCreateNbt().remove(BOUND);
    }

    /**
     * 控制盒被拆掉时用：把所有玩家身上（背包 + 副手）记着这个控制盒的调试棒
     * 全部恢复成未绑定，界面上的提示也跟着消失。
     */
    public static void unbindEverywhere(World world, BlockPos controllerPos) {
        if (!(world instanceof ServerWorld serverWorld)) {
            return;
        }
        for (ServerPlayerEntity player : serverWorld.getPlayers()) {
            boolean changed = false;
            for (ItemStack stack : player.getInventory().main) {
                changed |= unbindIfBound(stack, controllerPos);
            }
            for (ItemStack stack : player.getInventory().offHand) {
                changed |= unbindIfBound(stack, controllerPos);
            }
            if (changed) {
                // 把改过的物品 NBT 推回给客户端，工具提示才会马上变
                player.playerScreenHandler.updateToClient();
            }
        }
    }

    private static boolean unbindIfBound(ItemStack stack, BlockPos controllerPos) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SignalWandItem)) {
            return false;
        }
        BlockPos bound = boundController(stack);
        if (bound == null || !bound.equals(controllerPos)) {
            return false;
        }
        unbind(stack);
        return true;
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        // 按用户这一轮的要求：删掉潜行右键那行说明，只留绑定 / 解绑两句
        tooltip.add(Text.translatable("item." + TrafficLightMod.MOD_ID + "." + TrafficLightMod.BATON_ITEM_ID + ".tip.1").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("item." + TrafficLightMod.MOD_ID + "." + TrafficLightMod.BATON_ITEM_ID + ".tip.2").formatted(Formatting.DARK_GRAY));
        BlockPos bound = boundController(stack);
        if (bound != null) {
            tooltip.add(Text.translatable("item." + TrafficLightMod.MOD_ID + "." + TrafficLightMod.BATON_ITEM_ID + ".bound",
                    String.valueOf(bound.getX()), String.valueOf(bound.getY()), String.valueOf(bound.getZ()))
                .formatted(Formatting.GREEN));
        }
    }
}

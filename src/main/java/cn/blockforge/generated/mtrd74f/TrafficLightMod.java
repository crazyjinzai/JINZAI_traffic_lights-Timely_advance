package cn.blockforge.generated.mtrd74f;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.List;

/**
 * JINZAI_timely_advance —— 灯片方块 + 相位控制盒 + 调试棒 + 扳手。
 *
 * 灯片是贴在红绿灯灯壳前面的那块灯面（不带灯壳），灯位排列照用户的 c1/h8/r6/r7 灯壳。
 *
 * 用法：
 *   1. 先放红绿灯灯壳（别的模组/原版的方块都行）；
 *   2. 把灯片贴在灯壳前面；
 *   3. 放一个控制盒（每个控制盒各管各的，互不干扰）；
 *   4. 拿调试棒右键控制盒开始绑定，再拿它右键要控制的灯位，最后再点一次控制盒结束绑定；
 *   5. 拿扳手右键灯位切相位（第 1/2/3/4 个），灯位就按那个相位走；
 *   6. 潜行 + 调试棒右键控制盒，设相位数量（2/3/4）和每个相位的周期/绿灯/黄灯秒数；
 *   7. 没绑控制盒的灯位是装饰模式，拿扳手右键换红/黄/绿/黄闪。
 */
public final class TrafficLightMod implements ModInitializer {
    public static final String MOD_ID = "jinzai_timely_advance";
    /** 灯位方块（所有图案共用这一个方块，图案/形态是它的方块状态）。 */
    public static final String PLATE_BLOCK_ID = MOD_ID + "_plate";
    /** 控制盒方块和它的物品。 */
    public static final String CONTROLLER_BLOCK_ID = MOD_ID + "_controller";
    /** 过街按钮方块和它的物品（3 种外观，对应「津仔的交通灯」里 3 个过街按钮）。 */
    public static final String CROSSING_BUTTON_BLOCK_ID = MOD_ID + "_crossing_button";
    public static final String CROSSING_BUTTON_2_BLOCK_ID = MOD_ID + "_crossing_button_2";
    public static final String CROSSING_BUTTON_3_BLOCK_ID = MOD_ID + "_crossing_button_3";
    /** 「津仔的交通灯」里 3 个装饰过街按钮的方块 ID，在它的「交通灯附属」页里会被我们的可绑定按钮顶替。 */
    private static final String[] SOURCE_CROSSING_BUTTON_IDS = {
        "jinzai_traffic_annex_9", "jinzai_traffic_annex_9a", "jinzai_traffic_annex_9b"
    };
    /** 调试棒 / 扳手的物品 ID。 */
    public static final String BATON_ITEM_ID = "jinzai_traffic_baton";
    public static final String WRENCH_ITEM_ID = "jinzai_traffic_wrench";

    public static final SignalPlateBlock SIGNAL_PLATE = new SignalPlateBlock(AbstractBlock.Settings.create()
        .mapColor(MapColor.BLACK)
        .strength(0.6f)
        .noCollision()
        .nonOpaque()
        .sounds(BlockSoundGroup.GLASS)
        .luminance(state -> state.get(SignalPlateBlock.COLOUR).lightLevel()));

    public static final SignalControllerBlock SIGNAL_CONTROLLER = new SignalControllerBlock(AbstractBlock.Settings.create()
        .mapColor(MapColor.GRAY)
        .strength(1.2f, 6.0f)
        .nonOpaque()
        .sounds(BlockSoundGroup.METAL));

    public static final SignalPlateItem[] PLATE_ITEMS = createPlateItems();
    public static final Item SIGNAL_CONTROLLER_ITEM = new BlockItem(SIGNAL_CONTROLLER, new Item.Settings());
    public static final CrossingButtonBlock CROSSING_BUTTON = createCrossingButton();
    public static final CrossingButtonBlock CROSSING_BUTTON_2 = createCrossingButton();
    public static final CrossingButtonBlock CROSSING_BUTTON_3 = createCrossingButton();
    public static final CrossingButtonBlock[] CROSSING_BUTTONS = {
        CROSSING_BUTTON, CROSSING_BUTTON_2, CROSSING_BUTTON_3
    };
    public static final Item CROSSING_BUTTON_ITEM = new BlockItem(CROSSING_BUTTON, new Item.Settings());
    public static final Item CROSSING_BUTTON_ITEM_2 = new BlockItem(CROSSING_BUTTON_2, new Item.Settings());
    public static final Item CROSSING_BUTTON_ITEM_3 = new BlockItem(CROSSING_BUTTON_3, new Item.Settings());
    public static final Item[] CROSSING_BUTTON_ITEMS = {
        CROSSING_BUTTON_ITEM, CROSSING_BUTTON_ITEM_2, CROSSING_BUTTON_ITEM_3
    };
    public static final Item SIGNAL_WAND = new SignalWandItem(new Item.Settings().maxCount(1));
    public static final Item SIGNAL_WRENCH = new SignalWrenchItem(new Item.Settings().maxCount(1));

    public static BlockEntityType<SignalPlateBlockEntity> PLATE_ENTITY;
    public static BlockEntityType<SignalControllerBlockEntity> CONTROLLER_ENTITY;
    public static BlockEntityType<CrossingButtonBlockEntity> CROSSING_BUTTON_ENTITY;

    private static CrossingButtonBlock createCrossingButton() {
        return new CrossingButtonBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.GRAY)
            .strength(1.0f, 4.0f)
            .noCollision()
            .nonOpaque()
            .sounds(BlockSoundGroup.METAL));
    }

    private static SignalPlateItem[] createPlateItems() {
        PlatePattern[] patterns = PlatePattern.values();
        SignalPlateItem[] items = new SignalPlateItem[patterns.length];
        for (PlatePattern pattern : patterns) {
            items[pattern.ordinal()] = new SignalPlateItem(SIGNAL_PLATE, new Item.Settings(), pattern);
        }
        return items;
    }

    /** 物品 ID：jinzai_timely_advances_ + 图案名（circle / left / straight ...）。 */
    private static String itemName(PlatePattern pattern) {
        return MOD_ID + "s_" + pattern.id();
    }

    @Override
    public void onInitialize() {
        Registry.register(Registries.BLOCK, id(PLATE_BLOCK_ID), SIGNAL_PLATE);
        Registry.register(Registries.BLOCK, id(CONTROLLER_BLOCK_ID), SIGNAL_CONTROLLER);
        Registry.register(Registries.BLOCK, id(CROSSING_BUTTON_BLOCK_ID), CROSSING_BUTTON);
        Registry.register(Registries.BLOCK, id(CROSSING_BUTTON_2_BLOCK_ID), CROSSING_BUTTON_2);
        Registry.register(Registries.BLOCK, id(CROSSING_BUTTON_3_BLOCK_ID), CROSSING_BUTTON_3);

        for (PlatePattern pattern : PlatePattern.values()) {
            Registry.register(Registries.ITEM, id(itemName(pattern)), PLATE_ITEMS[pattern.ordinal()]);
        }
        Registry.register(Registries.ITEM, id(CONTROLLER_BLOCK_ID), SIGNAL_CONTROLLER_ITEM);
        Registry.register(Registries.ITEM, id(CROSSING_BUTTON_BLOCK_ID), CROSSING_BUTTON_ITEM);
        Registry.register(Registries.ITEM, id(CROSSING_BUTTON_2_BLOCK_ID), CROSSING_BUTTON_ITEM_2);
        Registry.register(Registries.ITEM, id(CROSSING_BUTTON_3_BLOCK_ID), CROSSING_BUTTON_ITEM_3);
        Registry.register(Registries.ITEM, id(BATON_ITEM_ID), SIGNAL_WAND);
        Registry.register(Registries.ITEM, id(WRENCH_ITEM_ID), SIGNAL_WRENCH);

        PLATE_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, id(PLATE_BLOCK_ID),
            FabricBlockEntityTypeBuilder.create(SignalPlateBlockEntity::new, SIGNAL_PLATE).build());
        CONTROLLER_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, id(CONTROLLER_BLOCK_ID),
            FabricBlockEntityTypeBuilder.create(SignalControllerBlockEntity::new, SIGNAL_CONTROLLER).build());
        CROSSING_BUTTON_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, id(CROSSING_BUTTON_BLOCK_ID),
            FabricBlockEntityTypeBuilder.create(CrossingButtonBlockEntity::new, CROSSING_BUTTONS).build());

        Registry.register(Registries.ITEM_GROUP, id("traffic"), FabricItemGroup.builder()
            .displayName(Text.translatable("itemGroup." + MOD_ID + ".traffic"))
            .icon(() -> new ItemStack(SIGNAL_CONTROLLER_ITEM))
            .entries((context, entries) -> {
                // 物品栏里只摆一个「自定义指示灯」，图案在灯位上用扳手打开设置界面换；
                // 其余图案的物品还注册着（老存档用），但不再摆出来
                entries.add(PLATE_ITEMS[PlatePattern.CIRCLE.ordinal()]);
                entries.add(SIGNAL_CONTROLLER_ITEM);
                entries.add(SIGNAL_WAND);
                entries.add(SIGNAL_WRENCH);
            })
            .build());

        replaceSourceCrossingButtonsInAnnexTab();
        SignalNetworking.registerServer();
    }

    /**
     * 「津仔的交通灯」的「交通灯附属」页里有 3 个装饰用的过街按钮（jinzai_traffic_annex_9 / 9a / 9b）。
     * 我们在它填完这一页以后，把这 3 个装饰按钮换成自己的可绑定过街按钮（位置不变），
     * 装饰的原版按钮就不在这一页露出来了；不另开标签页。
     * 这是加载时在内存里改的，卸载本模组后这一页自然恢复成原来的 3 个装饰按钮。
     */
    private static void replaceSourceCrossingButtonsInAnnexTab() {
        RegistryKey<ItemGroup> annex = RegistryKey.of(RegistryKeys.ITEM_GROUP,
            new Identifier("jinzai_traffic_lights", "annex"));
        // Architectury（「津仔的交通灯」用的那套）是在默认阶段把方块塞进创造页的，
        // 所以我们把换按钮这一步排到默认阶段之后，保证看到的是已经填好的整页。
        Identifier phase = new Identifier(MOD_ID, "replace_crossing_buttons");
        Event<ItemGroupEvents.ModifyEntriesAll> event = ItemGroupEvents.MODIFY_ENTRIES_ALL;
        event.addPhaseOrdering(Event.DEFAULT_PHASE, phase);
        event.register(phase, (group, entries) -> {
            RegistryKey<ItemGroup> key = Registries.ITEM_GROUP.getKey(group).orElse(null);
            if (!annex.equals(key)) {
                return;
            }
            replaceCrossingButtons(entries.getDisplayStacks());
            replaceCrossingButtons(entries.getSearchTabStacks());
        });
    }

    private static void replaceCrossingButtons(List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            Identifier id = Registries.ITEM.getId(stack.getItem());
            if (!"jinzai_traffic_lights".equals(id.getNamespace())) {
                continue;
            }
            for (int k = 0; k < SOURCE_CROSSING_BUTTON_IDS.length; k++) {
                if (SOURCE_CROSSING_BUTTON_IDS[k].equals(id.getPath())) {
                    stacks.set(i, new ItemStack(CROSSING_BUTTON_ITEMS[k]));
                }
            }
        }
        // 万一原来这 3 个按钮没出现在这一页里，也把我们的补进去，保证玩家找得到
        for (Item item : CROSSING_BUTTON_ITEMS) {
            boolean present = false;
            for (ItemStack stack : stacks) {
                if (stack.isOf(item)) {
                    present = true;
                    break;
                }
            }
            if (!present) {
                stacks.add(new ItemStack(item));
            }
        }
    }

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }
}

package cn.blockforge.generated.mtrd74f;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * 服务端这边的网络逻辑：接收客户端保存的设置、给玩家发“打开界面”的包。
 * 这里只放两端都能加载的类；客户端专用的部分在 SignalClientNetworking。
 */
public final class SignalNetworking {
    public static final Identifier OPEN_CONTROLLER = id("open_controller");
    public static final Identifier SAVE_CONTROLLER = id("save_controller");
    public static final Identifier OPEN_PLATE = id("open_plate");
    public static final Identifier SAVE_PLATE = id("save_plate");
    /** 服务端算好的读秒数字发给客户端（客户端只负责画，不自己算）。 */
    public static final Identifier COUNT_SYNC = id("count_sync");

    private SignalNetworking() {
    }

    private static Identifier id(String path) {
        return new Identifier(TrafficLightMod.MOD_ID, path);
    }

    public static void registerServer() {
        ServerPlayNetworking.registerGlobalReceiver(SAVE_CONTROLLER, (server, player, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            int count = buf.readVarInt();
            int[] green = new int[SignalControllerBlockEntity.MAX_PHASES];
            int[] yellow = new int[SignalControllerBlockEntity.MAX_PHASES];
            for (int i = 0; i < SignalControllerBlockEntity.MAX_PHASES; i++) {
                green[i] = buf.readVarInt();
                yellow[i] = buf.readVarInt();
            }
            boolean builtInCountdown = buf.readBoolean();
            CountdownLens lens = CountdownLens.byOrdinal(buf.readVarInt());
            CountdownRange range = CountdownRange.byOrdinal(buf.readVarInt());
            boolean yellowFlash = buf.readBoolean();
            boolean crossingMode = buf.readBoolean();
            boolean yellowFlashMode = buf.readBoolean();
            boolean redFlash5s = buf.readBoolean();
            boolean redYellow5s = buf.readBoolean();
            boolean greenNoFlash5s = buf.readBoolean();
            server.execute(() -> {
                World world = player.getWorld();
                if (world.getBlockEntity(pos) instanceof SignalControllerBlockEntity controller) {
                    controller.setConfig(count, green, yellow, builtInCountdown, lens, range, yellowFlash,
                        crossingMode, redFlash5s, redYellow5s, greenNoFlash5s, yellowFlashMode);
                    if (controller.yellowFlashMode()) {
                        player.sendMessage(Text.translatable(
                            "message." + TrafficLightMod.MOD_ID + ".saved_yellow_flash"), true);
                    } else {
                        player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".saved",
                            String.valueOf(controller.getPhaseCount()),
                            String.valueOf(controller.totalCycle())), true);
                    }
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(SAVE_PLATE, (server, player, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            int patternOrdinal = buf.readVarInt();
            int formOrdinal = buf.readVarInt();
            int phase = buf.readVarInt();
            int colourOrdinal = buf.readVarInt();
            int countSeconds = buf.readVarInt();
            boolean commit = buf.readBoolean();
            server.execute(() -> {
                World world = player.getWorld();
                if (!(world.getBlockEntity(pos) instanceof SignalPlateBlockEntity plate)) {
                    return;
                }
                BlockState state = world.getBlockState(pos);
                if (!(state.getBlock() instanceof SignalPlateBlock)) {
                    return;
                }
                PlatePattern pattern = PlatePattern.byOrdinal(patternOrdinal);
                PlateForm requested = PlateForm.byOrdinal(formOrdinal);
                // 「（计时）」形态：方块状态里只写普通形态，计时标记单独记在方块实体上
                boolean timed = requested.isTimed();
                PlateForm form = requested.baseForm();
                if (!form.allowedFor(pattern)) {
                    form = PlateForm.defaultFor(pattern);
                    timed = false;
                }
                // 本来不是计时形态、这次换成计时形态：控制盒的「内置倒计时」也自动打开（双位 / 全部）
                boolean wasTimed = plate.isTimed();
                plate.setTimed(timed);
                SignalControllerBlockEntity boundController = plate.resolveController();
                if (timed && !wasTimed && boundController != null) {
                    boundController.setBuiltInCountdown(true);
                    boundController.setCountdownLens(CountdownLens.DOUBLE);
                    boundController.setCountdownRange(CountdownRange.ALL);
                }
                // 读秒灯位 / 计时形态：装饰模式下显示界面上填的那个秒数
                plate.setCountSeconds(countSeconds);
                // 已绑定控制盒的灯位只认相位，颜色由相位决定；
                // 装饰模式只认颜色，相位留着等以后绑定用。
                if (plate.hasController()) {
                    int count = Math.max(1, plate.getControllerPhaseCount());
                    plate.setPhase(Math.max(0, Math.min(phase, count - 1)));
                } else {
                    PlateColour colour = PlateColour.byOrdinal(colourOrdinal);
                    // 人行道类图案没有黄灯/黄闪；「（计时）」形态的黄灯那格要画倒计时数字，
                    // 收到黄灯 / 黄闪 / 绿闪就退回能用的颜色（黄类 → 红，绿闪 → 绿）
                    PlateForm colourForm = timed ? requested : form;
                    plate.setManualColour(colour.allowedFor(pattern, colourForm)
                        ? colour : colour.fallbackWithoutYellow());
                }
                // 纽约（美式）灯、读秒灯、提示语牌只装在前後左右四个面上：原来朝上/朝下的转成水平朝向
                Direction facing = state.get(SignalPlateBlock.FACING);
                if ((pattern.isAmerican() || pattern.isCountdown() || pattern.isPrompt())
                    && facing.getAxis().isVertical()) {
                    facing = player.getHorizontalFacing();
                }
                world.setBlockState(pos, state
                    .with(SignalPlateBlock.PATTERN, pattern)
                    .with(SignalPlateBlock.FORM, form)
                    .with(SignalPlateBlock.FACING, facing), Block.NOTIFY_ALL);
                plate.applyColour();
                // 形态一换，倒计时要不要画 / 画几位也跟着变，马上同步给客户端
                plate.flushCountdown();
                if (commit) {
                    // 点「保存」那一刻：说清楚现在是什么图案 / 形状 / 灯位，界面那边已经关掉了
                    Text lamp = plate.hasController()
                        ? Text.translatable("gui." + TrafficLightMod.MOD_ID + ".phase_short",
                            String.valueOf(plate.getPhase() + 1))
                        : plate.getManualColour().displayName();
                    player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".changed",
                        pattern.displayName(), timed ? requested.displayName() : form.displayName(), lamp), false);
                } else {
                    player.sendMessage(Text.translatable("message." + TrafficLightMod.MOD_ID + ".applied",
                        pattern.displayName(), timed ? requested.displayName() : form.displayName(),
                        String.valueOf(plate.getPhase() + 1)), true);
                }
            });
        });
    }

    public static void sendOpenController(ServerPlayerEntity player, BlockPos pos, SignalControllerBlockEntity controller) {
        if (!ServerPlayNetworking.canSend(player, OPEN_CONTROLLER)) {
            return;
        }
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(pos);
        buf.writeVarInt(controller.getPhaseCount());
        // 界面上方要显示「已绑定：X 个灯位」，没绑就是「未绑定灯位」
        buf.writeVarInt(controller.plateCount());
        for (int i = 0; i < SignalControllerBlockEntity.MAX_PHASES; i++) {
            buf.writeVarInt(controller.getGreen(i));
            buf.writeVarInt(controller.getYellow(i));
        }
        buf.writeBoolean(controller.builtInCountdown());
        buf.writeVarInt(controller.countdownLens().ordinal());
        buf.writeVarInt(controller.countdownRange().ordinal());
        buf.writeBoolean(controller.yellowFlash());
        buf.writeBoolean(controller.crossingMode());
        buf.writeBoolean(controller.yellowFlashMode());
        buf.writeBoolean(controller.redFlash5s());
        buf.writeBoolean(controller.redYellow5s());
        buf.writeBoolean(controller.greenNoFlash5s());
        ServerPlayNetworking.send(player, OPEN_CONTROLLER, buf);
    }

    /** 把服务端算好的倒计时（画几位 + 数字）发给看得见这块灯位的玩家；变了才发。 */
    public static void sendCountdown(SignalPlateBlockEntity plate, int mode, int value) {
        World world = plate.getWorld();
        if (!(world instanceof ServerWorld serverWorld)) {
            return;
        }
        BlockPos pos = plate.getPos();
        for (ServerPlayerEntity player : PlayerLookup.tracking(serverWorld, pos)) {
            if (!ServerPlayNetworking.canSend(player, COUNT_SYNC)) {
                continue;
            }
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeBlockPos(pos);
            buf.writeVarInt(mode);
            buf.writeVarInt(value);
            ServerPlayNetworking.send(player, COUNT_SYNC, buf);
        }
    }

    public static void sendOpenPlate(ServerPlayerEntity player, BlockPos pos, BlockState state,
                                     SignalPlateBlockEntity plate) {
        if (!ServerPlayNetworking.canSend(player, OPEN_PLATE)) {
            return;
        }
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(pos);
        buf.writeVarInt(state.get(SignalPlateBlock.PATTERN).ordinal());
        buf.writeVarInt(state.get(SignalPlateBlock.FORM).baseForm().ordinal());
        buf.writeVarInt(plate.getPhase());
        buf.writeVarInt(plate.getManualColour().ordinal());
        buf.writeBoolean(plate.hasController());
        buf.writeVarInt(plate.getControllerPhaseCount());
        buf.writeVarInt(plate.getCountSeconds());
        buf.writeBoolean(plate.isTimed());
        ServerPlayNetworking.send(player, OPEN_PLATE, buf);
    }
}

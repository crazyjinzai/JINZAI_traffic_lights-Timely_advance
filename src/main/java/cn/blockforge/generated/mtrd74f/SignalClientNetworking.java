package cn.blockforge.generated.mtrd74f;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * 客户端专用的网络逻辑：接收服务端的“打开界面”包、把界面上的设置发回服务端。
 * 单独放一个类，服务端加载本模组时就不会碰到客户端界面类。
 */
public final class SignalClientNetworking {
    private SignalClientNetworking() {
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(SignalNetworking.OPEN_CONTROLLER, (client, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            int count = buf.readVarInt();
            int plateCount = buf.readVarInt();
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
            client.execute(() -> client.setScreen(
                new ControllerConfigScreen(pos, count, plateCount, green, yellow,
                    builtInCountdown, lens, range, yellowFlash,
                    crossingMode, redFlash5s, redYellow5s, greenNoFlash5s, yellowFlashMode)));
        });

        ClientPlayNetworking.registerGlobalReceiver(SignalNetworking.OPEN_PLATE, (client, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            PlatePattern pattern = PlatePattern.byOrdinal(buf.readVarInt());
            PlateForm form = PlateForm.byOrdinal(buf.readVarInt());
            int phase = buf.readVarInt();
            PlateColour colour = PlateColour.byOrdinal(buf.readVarInt());
            boolean bound = buf.readBoolean();
            int phaseCount = buf.readVarInt();
            int countSeconds = buf.readVarInt();
            boolean timed = buf.readBoolean();
            client.execute(() -> client.setScreen(
                new PlateConfigScreen(pos, pattern, timed ? form.timedForm() : form, phase, colour,
                    bound, phaseCount, countSeconds)));
        });

        // 服务端算好的倒计时：存到灯位方块实体上，渲染的时候取出来画
        ClientPlayNetworking.registerGlobalReceiver(SignalNetworking.COUNT_SYNC, (client, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            int mode = buf.readVarInt();
            int value = buf.readVarInt();
            client.execute(() -> {
                if (client.world != null
                    && client.world.getBlockEntity(pos) instanceof SignalPlateBlockEntity plate) {
                    plate.setDisplayed(mode, value);
                }
            });
        });
    }

    public static void sendControllerConfig(BlockPos pos, int count, int[] green, int[] yellow,
                                            boolean builtInCountdown, CountdownLens lens,
                                            CountdownRange range, boolean yellowFlash,
                                            boolean crossingMode, boolean redFlash5s, boolean redYellow5s,
                                            boolean greenNoFlash5s, boolean yellowFlashMode) {
        if (!ClientPlayNetworking.canSend(SignalNetworking.SAVE_CONTROLLER)) {
            return;
        }
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(pos);
        buf.writeVarInt(count);
        for (int i = 0; i < SignalControllerBlockEntity.MAX_PHASES; i++) {
            buf.writeVarInt(green[i]);
            buf.writeVarInt(yellow[i]);
        }
        buf.writeBoolean(builtInCountdown);
        buf.writeVarInt(lens.ordinal());
        buf.writeVarInt(range.ordinal());
        buf.writeBoolean(yellowFlash);
        buf.writeBoolean(crossingMode);
        buf.writeBoolean(yellowFlashMode);
        buf.writeBoolean(redFlash5s);
        buf.writeBoolean(redYellow5s);
        buf.writeBoolean(greenNoFlash5s);
        ClientPlayNetworking.send(SignalNetworking.SAVE_CONTROLLER, buf);
    }

    public static void sendPlateConfig(BlockPos pos, PlatePattern pattern, PlateForm form, int phase,
                                       PlateColour colour, int countSeconds, boolean commit) {
        if (!ClientPlayNetworking.canSend(SignalNetworking.SAVE_PLATE)) {
            return;
        }
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(pos);
        buf.writeVarInt(pattern.ordinal());
        buf.writeVarInt(form.ordinal());
        buf.writeVarInt(phase);
        buf.writeVarInt(colour.ordinal());
        buf.writeVarInt(countSeconds);
        // commit = 点的是「保存」：服务端改完就回一句「已修改指示灯为……」，界面那边随即关掉
        buf.writeBoolean(commit);
        ClientPlayNetworking.send(SignalNetworking.SAVE_PLATE, buf);
    }
}

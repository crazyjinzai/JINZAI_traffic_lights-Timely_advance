package cn.blockforge.generated.mtrd74f;

import org.joml.Matrix4f;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

/**
 * 屏幕上的数字有三种画法：
 *   1. 读秒灯位（整块两位数字，灯罩已去掉）；
 *   2. 普通形态的「单位」倒计时（最后 9 秒那个一位数）；
 *   3. 上海那种「双位」倒计时（两位数字挤在一格里）。
 *
 * 数字画在空着的那格灯位上：
 *   车行灯（竖型 / 横型）      —— 黄灯灯位（x 5~11、y 5~11）；
 *   双组合                    —— 左右两列各自的黄灯灯位（x 11~17、x -1~5，y 5~11），两列都画；
 *   人行道（竖型 / 左右钛）    —— 绿灯时画在红灯灯位（y 9~15），红灯时画在绿灯灯位（y 1~7）。
 * 黄灯亮着的几秒不画数字（那格要亮黄灯）；红灯最后 5 秒「红黄同亮」时也一样，
 * 那格留给黄灯，不压数字。
 *
 * 数字图集（countdown_digits.png）是 0~9 的白字，按灯现在亮什么颜色（红/黄/绿）染色，
 * 用的是用户那几张「88」贴图里的原色（hdc 红 255,0,0 / hde 绿 0,162,7）。
 * 画在显示面上（Z 轴 28.95 再往前一点点），朝向跟方块模型用同一套换算。
 *
 * 数字从哪来：服务端每 0.1 秒算一次，变了才发过来（见 SignalPlateBlockEntity.serverTick），
 * 客户端不自己算，免得跟服务端的相位时间对不上。
 */
public class CountdownPlateRenderer implements BlockEntityRenderer<SignalPlateBlockEntity> {
    private static final Identifier DIGITS =
        new Identifier(TrafficLightMod.MOD_ID, "textures/block/countdown_digits.png");

    /**
     * 显示面在 Z 轴 28.95（左右钛 / 美式是 20.95），数字再往前一点点，免得和盒子面打架。
     */
    private static final double FACE_Z = 28.93;
    private static final double FACE_Z_FRONT = 20.93;
    /** 整块读秒灯位：窗框里 x 3.2~13、y 4~11.9，两个数字加中间空档正好放进去。 */
    private static final double DIGIT_W = 4.0;
    private static final double DIGIT_H = 6.5;
    private static final double GAP = 0.6;
    private static final double CENTER_X = 8.1;
    private static final double CENTER_Y = 7.95;
    /** 单位倒计时：一格 6x6 的灯位里放一个数字。 */
    private static final double UNIT_W = 3.7;
    private static final double UNIT_H = 6.0;
    /** 双位倒计时：同一格里挤两个数字，小一号。 */
    private static final double PAIR_W = 2.25;
    private static final double PAIR_H = 3.65;
    private static final double PAIR_GAP = 0.45;
    /** 灯位格子的中线：车行灯黄灯格、人行道红灯格 / 绿灯格都是 x 5~11 这条竖条。 */
    private static final double SLOT_CENTER_X = 8.0;
    private static final double YELLOW_SLOT_Y = 8.0;
    /** 四灯式横排四格：黄灯（第二格）在 x 10~16，中线 13。 */
    private static final double FOUR_LIGHT_YELLOW_X = 13.0;
    /** 五灯式横排五格：黄灯（第二格，参考 h38）在 x 14~20，中线 17。 */
    private static final double FIVE_LIGHT_YELLOW_X = 17.0;
    /** 双组合两列各自的黄灯灯位中线：左列 x 11~17（中线 14）、右列 x -1~5（中线 2）。 */
    private static final double[] DUAL_YELLOW_SLOT_X = {14.0, 2.0};
    private static final double PED_RED_SLOT_Y = 12.0;
    private static final double PED_GREEN_SLOT_Y = 4.0;
    /** 人行道（三灯式）：第三格（最下面）专门画双位倒计时，中线 y 4。 */
    private static final double PED_THREE_COUNT_SLOT_Y = 4.0;
    /** 图集：一格 16 像素（共 10 格），字占 8x13，左边 4 像素、上面 1 像素边距。 */
    private static final float ATLAS_WIDTH = 160f;
    private static final float ATLAS_HEIGHT = 16f;
    private static final float U_MARGIN = 4f;
    private static final float V_TOP = 1f;
    private static final float V_BOTTOM = 14f;
    private static final int DIGIT_CELL = 16;
    private static final int DIGIT_PIXELS = 8;

    public CountdownPlateRenderer(BlockEntityRendererFactory.Context context) {
    }

    @Override
    public void render(SignalPlateBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        BlockState state = entity.getCachedState();
        if (!(state.getBlock() instanceof SignalPlateBlock)) {
            return;
        }
        int mode = entity.displayedMode();
        int value = entity.displayedCount();
        if (mode == 0 || value < 0) {
            return;
        }
        PlatePattern pattern = state.get(SignalPlateBlock.PATTERN);
        PlateColour colour = state.get(SignalPlateBlock.COLOUR);
        Direction facing = state.get(SignalPlateBlock.FACING);
        // 左右钛（还有老存档的左右人行道）那套模型在 Z 轴 20.95，数字要跟着它走，不然会飘在灯面前面
        PlateForm form = state.get(SignalPlateBlock.FORM);
        double faceZ;
        if (pattern.isFourLight() || pattern.isDualCombo() || pattern.isFiveLight()) {
            // 四灯式 / 双组合 / 五灯式都按 Z 轴 28.95 对齐
            faceZ = FACE_Z;
        } else if (pattern.isPedestrianThree()) {
            // 人行道（三灯式）按 Z 轴 20.95 对齐
            faceZ = FACE_Z_FRONT;
        } else {
            faceZ = form == PlateForm.LEFT_RIGHT || form == PlateForm.PEDESTRIAN_SIDE
                || form == PlateForm.AMERICAN ? FACE_Z_FRONT : FACE_Z;
        }
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(DIGITS));

        if (pattern.isCountdown()) {
            if (value > 99) {
                return;
            }
            drawTwoDigits(consumer, matrix, facing, value, digitColour(colour), faceZ,
                CENTER_X, CENTER_Y, DIGIT_W, DIGIT_H, GAP);
            return;
        }
        // 计时形态：黄灯段 / 人行道没空位的时候不画
        double slotX = SLOT_CENTER_X;
        double slotY;
        boolean forceDouble = false;
        if (pattern.isFourLight()) {
            // 四灯式：单位、双位都画在黄灯灯位（第二格）
            if (colour == PlateColour.YELLOW || colour == PlateColour.FLASH
                || colour == PlateColour.RED_YELLOW) {
                return;
            }
            slotX = FOUR_LIGHT_YELLOW_X;
            slotY = YELLOW_SLOT_Y;
        } else if (pattern.isFiveLight()) {
            // 五灯式：单位、双位都画在黄灯灯位（第二格，参考 h38）
            if (colour == PlateColour.YELLOW || colour == PlateColour.FLASH
                || colour == PlateColour.RED_YELLOW) {
                return;
            }
            slotX = FIVE_LIGHT_YELLOW_X;
            slotY = YELLOW_SLOT_Y;
        } else if (pattern.isDualCombo()) {
            // 双组合：左右两列各自的黄灯灯位都画倒计时（用户照手绘图指定，单数 / 双数都画在这两格里）
            if (colour == PlateColour.YELLOW || colour == PlateColour.FLASH
                || colour == PlateColour.RED_YELLOW) {
                return;
            }
            int rgb = isRedLike(colour) ? 0xFF0000 : 0x00A207;
            for (double x : DUAL_YELLOW_SLOT_X) {
                drawSlotCountdown(consumer, matrix, facing, value, mode, false, rgb, faceZ,
                    x, YELLOW_SLOT_Y);
            }
            return;
        } else if (pattern.isPedestrianThree()) {
            // 人行道（三灯式）：第三灯位固定双位倒计时
            slotX = SLOT_CENTER_X;
            slotY = PED_THREE_COUNT_SLOT_Y;
            forceDouble = true;
        } else if (pattern.isVehicle()) {
            if (colour == PlateColour.YELLOW || colour == PlateColour.FLASH
                || colour == PlateColour.RED_YELLOW) {
                return;
            }
            slotY = YELLOW_SLOT_Y;
        } else if (colour == PlateColour.RED || colour == PlateColour.RED_FLASH) {
            // 红灯 / 红闪：数字画在绿灯灯位（空着的那格）
            slotY = PED_GREEN_SLOT_Y;
        } else if (colour == PlateColour.GREEN || colour == PlateColour.GREEN_FLASH) {
            // 绿灯：数字画在红灯灯位
            slotY = PED_RED_SLOT_Y;
        } else {
            return;
        }
        int rgb = isRedLike(colour) ? 0xFF0000 : 0x00A207;
        drawSlotCountdown(consumer, matrix, facing, value, mode, forceDouble, rgb, faceZ,
            slotX, slotY);
    }

    /** 在一格灯位里画倒计时：单位画一个大数字，双位（或强制双位）挤两个小数字。 */
    private void drawSlotCountdown(VertexConsumer consumer, Matrix4f matrix, Direction facing,
                                   int value, int mode, boolean forceDouble, int rgb,
                                   double faceZ, double slotX, double slotY) {
        if (forceDouble || mode >= 2) {
            drawTwoDigits(consumer, matrix, facing, Math.min(99, value), rgb, faceZ,
                slotX, slotY, PAIR_W, PAIR_H, PAIR_GAP);
        } else if (value >= 1 && value <= 9) {
            drawDigit(consumer, matrix, facing, value % 10, faceZ,
                slotX - UNIT_W / 2, slotX + UNIT_W / 2,
                slotY - UNIT_H / 2, slotY + UNIT_H / 2, rgb);
        }
    }

    /** 两位数字左右排开（整块读秒灯位和双位倒计时共用）。 */
    private void drawTwoDigits(VertexConsumer consumer, Matrix4f matrix, Direction facing, int value,
                               int rgb, double faceZ, double centerX, double centerY,
                               double width, double height, double gap) {
        boolean tens = value >= 10;
        double yLow = centerY - height / 2;
        double yHigh = centerY + height / 2;
        if (tens) {
            // 看灯的人在北边往南看，x 大的一侧在他左手边 —— 十位放左边
            drawDigit(consumer, matrix, facing, value / 10, faceZ,
                centerX + gap / 2, centerX + gap / 2 + width, yLow, yHigh, rgb);
        }
        drawDigit(consumer, matrix, facing, value % 10, faceZ,
            centerX - gap / 2 - width, centerX - gap / 2, yLow, yHigh, rgb);
    }

    /** 红灯类（红 / 红闪 / 红黄同亮）的倒计时数字用红色，其它用绿色。 */
    private static boolean isRedLike(PlateColour colour) {
        return colour == PlateColour.RED || colour == PlateColour.RED_FLASH
            || colour == PlateColour.RED_YELLOW;
    }

    /** 红/黄/绿的 RGB，直接用用户那几张「88」贴图里的颜色。 */
    private static int digitColour(PlateColour colour) {
        switch (colour) {
            case RED:
            case RED_FLASH:
            case RED_YELLOW:
                return 0xFF0000;
            case YELLOW:
                return 0xFFF500;
            case GREEN:
            case GREEN_FLASH:
            default:
                return 0x00A207;
        }
    }

    /**
     * 画一个数字：先按「朝北」算出四个角，再按朝向转过去，跟方块模型的转法一致。
     * u 往 -x 方向增长（朝北那一面看过去，贴图右边在 -x 那边），所以左边那个角用 u1。
     */
    private void drawDigit(VertexConsumer consumer, Matrix4f matrix, Direction facing, int digit,
                           double faceZ, double xLow, double xHigh, double yLow, double yHigh,
                           int rgb) {
        int red = (rgb >> 16) & 0xFF;
        int green = (rgb >> 8) & 0xFF;
        int blue = rgb & 0xFF;
        float u0 = (digit * DIGIT_CELL + U_MARGIN) / ATLAS_WIDTH;
        float u1 = (digit * DIGIT_CELL + U_MARGIN + DIGIT_PIXELS) / ATLAS_WIDTH;
        float v0 = V_TOP / ATLAS_HEIGHT;
        float v1 = V_BOTTOM / ATLAS_HEIGHT;

        // 从上往下、从 -x 往 +x 排，跟原版方块模型 north 面的贴图方向一致
        corner(consumer, matrix, facing, faceZ, xHigh, yHigh, u0, v0, red, green, blue);
        corner(consumer, matrix, facing, faceZ, xLow, yHigh, u1, v0, red, green, blue);
        corner(consumer, matrix, facing, faceZ, xLow, yLow, u1, v1, red, green, blue);
        corner(consumer, matrix, facing, faceZ, xHigh, yLow, u0, v1, red, green, blue);
    }

    private void corner(VertexConsumer consumer, Matrix4f matrix, Direction facing, double faceZ,
                        double x, double y, float u, float v, int red, int green, int blue) {
        double[] p = SignalShapes.rotated(new double[]{x, y, faceZ, x, y, faceZ}, facing);
        consumer.vertex(matrix, (float) (p[0] / 16.0), (float) (p[1] / 16.0), (float) (p[2] / 16.0))
            .color(red, green, blue, 255)
            .texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
            .normal(0.0f, 0.0f, -1.0f)
            .next();
    }
}

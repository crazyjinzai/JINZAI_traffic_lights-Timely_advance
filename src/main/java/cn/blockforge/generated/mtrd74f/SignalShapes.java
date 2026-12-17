package cn.blockforge.generated.mtrd74f;

import net.minecraft.block.Block;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;

/**
 * 把「朝北」的方块盒子按朝向转过去，跟 blockstate 里的 x / y 旋转保持一致，
 * 这样点到的范围和看到的模型不会错位。
 */
final class SignalShapes {
    private SignalShapes() {
    }

    static VoxelShape rotate(double[] box, Direction facing) {
        double[] r = rotated(box, facing);
        return Block.createCuboidShape(r[0], r[1], r[2], r[3], r[4], r[5]);
    }

    static double[] rotated(double[] box, Direction facing) {
        double x1 = box[0], y1 = box[1], z1 = box[2], x2 = box[3], y2 = box[4], z2 = box[5];
        switch (facing) {
            case EAST:
                return new double[]{16 - z2, y1, x1, 16 - z1, y2, x2};
            case SOUTH:
                return new double[]{16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1};
            case WEST:
                return new double[]{z1, y1, 16 - x2, z2, y2, 16 - x1};
            case UP:
                return new double[]{x1, 16 - z2, y1, x2, 16 - z1, y2};
            case DOWN:
                return new double[]{x1, z1, 16 - y2, x2, z2, 16 - y1};
            case NORTH:
            default:
                return new double[]{x1, y1, z1, x2, y2, z2};
        }
    }
}

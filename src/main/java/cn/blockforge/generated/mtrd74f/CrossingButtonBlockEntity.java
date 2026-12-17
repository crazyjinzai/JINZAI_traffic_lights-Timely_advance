package cn.blockforge.generated.mtrd74f;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 过街按钮方块实体：只记一件事 —— 它绑在哪个控制盒上。
 * 绑了以后按按钮就会让那个控制盒的相位 1 开始 20 秒过街倒计时。
 */
public class CrossingButtonBlockEntity extends BlockEntity {
    private BlockPos controllerPos;

    public CrossingButtonBlockEntity(BlockPos pos, BlockState state) {
        super(TrafficLightMod.CROSSING_BUTTON_ENTITY, pos, state);
    }

    public BlockPos getControllerPos() {
        return controllerPos;
    }

    public void setControllerPos(BlockPos pos) {
        this.controllerPos = pos;
        markDirty();
    }

    public void bindTo(BlockPos controllerPos) {
        this.controllerPos = controllerPos;
        markDirty();
    }

    public void unbind() {
        this.controllerPos = null;
        markDirty();
    }

    public boolean hasController() {
        return resolveController() != null;
    }

    public SignalControllerBlockEntity resolveController() {
        World world = getWorld();
        if (world == null || controllerPos == null) {
            return null;
        }
        if (!world.isChunkLoaded(controllerPos)) {
            return null;
        }
        if (world.getBlockEntity(controllerPos) instanceof SignalControllerBlockEntity controller) {
            return controller;
        }
        controllerPos = null;
        return null;
    }

    @Override
    public void readNbt(NbtCompound nbt) {
        super.readNbt(nbt);
        controllerPos = nbt.contains("Controller") ? BlockPos.fromLong(nbt.getLong("Controller")) : null;
    }

    @Override
    protected void writeNbt(NbtCompound nbt) {
        super.writeNbt(nbt);
        if (controllerPos != null) {
            nbt.putLong("Controller", controllerPos.asLong());
        }
    }
}

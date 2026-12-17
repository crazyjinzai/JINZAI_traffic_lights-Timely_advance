package cn.blockforge.generated.mtrd74f;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.render.RenderLayer;

/**
 * 客户端：
 *   1. 灯面贴图有透明边，用 cutout 方式渲染；
 *   2. 不亮的灯位现在直接不画（等于全透明），所以不用再染色压暗了；
 *   3. 注册两个设置界面的接收器；
 *   4. 注册读秒灯位的数字渲染器（数字是现画的，不在方块模型里）。
 */
public class TrafficLightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlock(TrafficLightMod.SIGNAL_PLATE, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(TrafficLightMod.SIGNAL_CONTROLLER, RenderLayer.getCutout());
        for (CrossingButtonBlock button : TrafficLightMod.CROSSING_BUTTONS) {
            BlockRenderLayerMap.INSTANCE.putBlock(button, RenderLayer.getCutout());
        }

        BlockEntityRendererRegistry.register(TrafficLightMod.PLATE_ENTITY, CountdownPlateRenderer::new);

        SignalClientNetworking.registerClient();
    }
}

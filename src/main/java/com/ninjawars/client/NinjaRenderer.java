package com.ninjawars.client;

import com.ninjawars.NinjaWarsMod;
import com.ninjawars.Village;
import com.ninjawars.ModRegistry;
import com.ninjawars.entity.NinjaEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class NinjaRenderer extends HumanoidMobRenderer<NinjaEntity, PlayerModel<NinjaEntity>> {
    private static final ResourceLocation[] TEX = new ResourceLocation[Village.values().length];
    static {
        for (Village v : Village.values()) TEX[v.ordinal()] = new ResourceLocation(NinjaWarsMod.MODID, "textures/entity/ninja_" + v.id + ".png");
    }

    public NinjaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                ctx.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(NinjaEntity e) { return TEX[e.getVillage().ordinal()]; }

    @Mod.EventBusSubscriber(modid = NinjaWarsMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ModRegistry.NINJA.get(), NinjaRenderer::new);
        }
    }
}

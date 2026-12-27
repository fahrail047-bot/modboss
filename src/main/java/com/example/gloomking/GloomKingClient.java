package com.example.gloomking;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

public class GloomKingClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        register(GloomKingMod.ORACLE, ModelLayers.STRAY, Identifier.withDefaultNamespace("textures/entity/skeleton/stray.png"));
        register(GloomKingMod.TYRANT, ModelLayers.HUSK, Identifier.withDefaultNamespace("textures/entity/zombie/husk.png"));
        register(GloomKingMod.ADAPTER, ModelLayers.ENDERMAN, Identifier.withDefaultNamespace("textures/entity/enderman/enderman.png"));
        register(GloomKingMod.SOVEREIGN, ModelLayers.SKELETON, Identifier.withDefaultNamespace("textures/entity/skeleton/skeleton.png"));
        register(GloomKingMod.OVERLORD, ModelLayers.PIGLIN, Identifier.withDefaultNamespace("textures/entity/piglin/piglin.png"));
        register(GloomKingMod.GLOOM_KING, ModelLayers.WITHER_SKELETON, Identifier.withDefaultNamespace("textures/entity/skeleton/wither_skeleton.png"));
        register(GloomKingMod.PUPPETEER, ModelLayers.ZOMBIFIED_PIGLIN, Identifier.withDefaultNamespace("textures/entity/piglin/zombified_piglin.png"));
        register(GloomKingMod.REAVER, ModelLayers.PIGLIN_BRUTE, Identifier.withDefaultNamespace("textures/entity/piglin/piglin_brute.png"));
        register(GloomKingMod.WARDEN, ModelLayers.ZOMBIE, Identifier.fromNamespaceAndPath("gloomking", "textures/entity/gloom_king.png"));
    }

    private static void register(EntityType<Caster> type, ModelLayerLocation layer, Identifier texture) {
        EntityRenderers.register(type, context -> new HumanoidMobRenderer<Caster, HumanoidRenderState,
                HumanoidModel<HumanoidRenderState>>(context, new HumanoidModel<>(context.bakeLayer(layer)), 0.8F) {
            @Override
            public HumanoidRenderState createRenderState() {
                return new HumanoidRenderState();
            }

            @Override
            public Identifier getTextureLocation(HumanoidRenderState state) {
                return texture;
            }
        });
    }
}

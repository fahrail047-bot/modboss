package com.example.gloomking;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

public class GloomKingClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        register(GloomKingMod.ORACLE, "tempest_oracle");
        register(GloomKingMod.TYRANT, "ember_tyrant");
        register(GloomKingMod.ADAPTER, "adapter");
        register(GloomKingMod.SOVEREIGN, "element_sovereign");
        register(GloomKingMod.OVERLORD, "command_overlord");
        register(GloomKingMod.GLOOM_KING, "gloom_king");
    }

    private static void register(EntityType<Caster> type, String name) {
        Identifier texture = Identifier.fromNamespaceAndPath("gloomking", "textures/entity/" + name + ".png");
        EntityRenderers.register(type, context -> new ZombieRenderer(context) {
            @Override
            public Identifier getTextureLocation(ZombieRenderState state) {
                return texture;
            }
        });
    }
}

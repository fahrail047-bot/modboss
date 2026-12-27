package com.example.gloomking;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ZombieRenderer;

public class GloomKingClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(GloomKingMod.GLOOM_KING, ZombieRenderer::new);
        EntityRenderers.register(GloomKingMod.ORACLE, ZombieRenderer::new);
        EntityRenderers.register(GloomKingMod.TYRANT, ZombieRenderer::new);
    }
}

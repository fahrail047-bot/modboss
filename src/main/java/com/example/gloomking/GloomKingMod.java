package com.example.gloomking;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class GloomKingMod implements ModInitializer {
    public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(
            Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("gloomking", "gloom_king"));

    public static final EntityType<GloomKing> GLOOM_KING = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.of(GloomKing::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(KEY));

    public static final EntityType<Caster> ORACLE = caster("tempest_oracle", true);
    public static final EntityType<Caster> TYRANT = caster("ember_tyrant", false);

    private static EntityType<Caster> caster(String name, boolean storm) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(
                Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("gloomking", name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<Caster>of((t, l) -> new Caster(t, l, storm), MobCategory.MONSTER)
                        .sized(0.6F, 1.95F).clientTrackingRange(10).build(key));
    }

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(ORACLE, Caster.attributes());
        FabricDefaultAttributeRegistry.register(TYRANT, Caster.attributes());
        FabricDefaultAttributeRegistry.register(GLOOM_KING, GloomKing.createBossAttributes());
    }
}

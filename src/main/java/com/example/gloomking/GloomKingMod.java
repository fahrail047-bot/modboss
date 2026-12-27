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
    public static final EntityType<Caster> ORACLE = caster("tempest_oracle", 0);
    public static final EntityType<Caster> TYRANT = caster("ember_tyrant", 1);
    public static final EntityType<Caster> ADAPTER = caster("adapter", 2);
    public static final EntityType<Caster> SOVEREIGN = caster("element_sovereign", 3);
    public static final EntityType<Caster> OVERLORD = caster("command_overlord", 4);
    public static final EntityType<Caster> GLOOM_KING = caster("gloom_king", 5);

    private static EntityType<Caster> caster(String name, int kind) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(
                Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("gloomking", name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<Caster>of((t, l) -> new Caster(t, l, kind), MobCategory.MONSTER)
                        .sized(0.6F, 1.95F).clientTrackingRange(10).build(key));
    }

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(ORACLE, Caster.attributes(1.5));
        FabricDefaultAttributeRegistry.register(TYRANT, Caster.attributes(2.0));
        FabricDefaultAttributeRegistry.register(ADAPTER, Caster.attributes(1.7));
        FabricDefaultAttributeRegistry.register(SOVEREIGN, Caster.attributes(1.8));
        FabricDefaultAttributeRegistry.register(OVERLORD, Caster.attributes(1.6));
        FabricDefaultAttributeRegistry.register(GLOOM_KING, Caster.attributes(2.4));
    }
}

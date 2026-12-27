package com.example.gloomking;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.item.Item;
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
    public static final EntityType<Caster> PUPPETEER = caster("mind_puppeteer", 6);
    public static final EntityType<Caster> REAVER = caster("blade_reaver", 7);
    public static final EntityType<Caster> WARDEN = caster("gravity_warden", 8);

    private static final ResourceKey<Item> SCEPTER_KEY = ResourceKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath("gloomking", "astral_scepter"));
    public static final Item SCEPTER = Registry.register(BuiltInRegistries.ITEM, SCEPTER_KEY,
            new AstralScepter(new Item.Properties().setId(SCEPTER_KEY).stacksTo(1)));

    private static EntityType<Caster> caster(String name, int kind) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(
                Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("gloomking", name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<Caster>of((t, l) -> new Caster(t, l, kind), MobCategory.MONSTER)
                        .sized(0.6F, 1.95F).clientTrackingRange(10).build(key));
    }

    @Override
    public void onInitialize() {
        ServerTickEvents.END_LEVEL_TICK.register(AstralScepter::tick);
        FabricDefaultAttributeRegistry.register(ORACLE, Caster.attributes(1.5));
        FabricDefaultAttributeRegistry.register(TYRANT, Caster.attributes(2.0));
        FabricDefaultAttributeRegistry.register(ADAPTER, Caster.attributes(1.7));
        FabricDefaultAttributeRegistry.register(SOVEREIGN, Caster.attributes(1.8));
        FabricDefaultAttributeRegistry.register(OVERLORD, Caster.attributes(1.6));
        FabricDefaultAttributeRegistry.register(GLOOM_KING, Caster.attributes(2.4));
        FabricDefaultAttributeRegistry.register(PUPPETEER, Caster.attributes(1.6));
        FabricDefaultAttributeRegistry.register(REAVER, Caster.attributes(1.7));
        FabricDefaultAttributeRegistry.register(WARDEN, Caster.attributes(1.9));
    }
}

package com.example.gloomking;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public class Caster extends Zombie {
    public static final int STORM = 0, EMBER = 1, ADAPT = 2, ELEMENT = 3, COMMAND = 4, GLOOM = 5;
    public static final String[] NAMES = {"Tempest Oracle", "Ember Tyrant",
            "The Adapter", "Element Sovereign", "Command Overlord", "Gloom King"};
    private static final double RADIUS = 30;
    // Domain length in ticks (20 = 1 second), in the same order as NAMES
    private static final int[] DURATION = {160, 240, 300, 220, 140, 200};
    private final Set<UUID> trapped = new HashSet<>();
    private double cx, cz;

    private final int kind;
    private final ServerBossEvent bar;
    private final Map<String, Integer> learned = new HashMap<>();
    private int next, domainTicks, domainCooldown = 100;

    public Caster(EntityType<? extends Caster> type, Level level, int kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = 500;
        this.bar = new ServerBossEvent(getUUID(), Component.literal(NAMES[kind]),
                BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    }

    public static AttributeSupplier.Builder attributes(double scale) {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 1024.0)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 12.0)
                .add(Attributes.ATTACK_DAMAGE, 18.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.SCALE, scale);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        bar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 3 == 0) aura(level);
        if (getMainHandItem().isEmpty()) equip();
        boolean enraged = getHealth() < getMaxHealth() / 2;
        if (tickCount % 20 == 0) heal(enraged ? 4 : 2);
        LivingEntity t = getTarget();

        if (domainTicks > 0) {
            tickDomain(level);
        } else if (domainCooldown > 0) {
            domainCooldown--;
        } else if (t != null) {
            domainTicks = DURATION[kind];
            trapped.clear();
            cx = getX();
            cz = getZ();
            setHealth(getHealth() * 0.9F); // price: 10% of current health
            domainCooldown = enraged ? 300 : 500;
            say(level, "Domain Expansion: " + NAMES[kind]);
        }

        if (t == null || tickCount % (enraged ? 25 : 40) != 0) return;
        int skill = next++;
        switch (kind) {
            case STORM -> element(level, t, 3);
            case EMBER -> element(level, t, 0);
            case COMMAND -> command(level, t, skill % 5);
            case GLOOM -> {
                t.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 2));
                level.sendParticles(ParticleTypes.SQUID_INK, t.getX(), t.getY() + 1, t.getZ(), 120, 0.7, 1, 0.7, 0.1);
                hit(level, t, 16);
            }
            default -> element(level, t, skill % 4);
        }
    }

    /** 0 fire, 1 ice, 2 earth, 3 lightning. Always locks on to the target. */
    private void element(ServerLevel level, LivingEntity t, int e) {
        double x = t.getX(), y = t.getY(), z = t.getZ();
        var particle = e == 0 ? ParticleTypes.FLAME : e == 1 ? ParticleTypes.SNOWFLAKE
                : e == 2 ? ParticleTypes.EXPLOSION : ParticleTypes.END_ROD;
        level.sendParticles(particle, x, y + 1, z, e == 2 ? 10 : 150, 0.8, 1.2, 0.8, 0.05);
        if (e == 0) t.igniteForSeconds(8);
        if (e == 1) {
            t.setTicksFrozen(300);
            t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 4));
        }
        if (e == 2) {
            t.push(0, 1.3, 0);
            t.hurtMarked = true;
        }
        if (e == 3) {
            var bolt = EntityType.LIGHTNING_BOLT.spawn(level, t.blockPosition(), EntitySpawnReason.TRIGGERED);
            if (bolt != null) bolt.setVisualOnly(true);
        }
        hit(level, t, 14);
    }

    private void command(ServerLevel level, LivingEntity t, int c) {
        switch (c) {
            case 0 -> {
                say(level, "> /tp @target @s");
                t.teleportTo(getX() + 1, getY(), getZ());
                hit(level, t, 10);
            }
            case 1 -> {
                say(level, "> /setblock cobweb");
                if (level.getBlockState(t.blockPosition()).isAir()) {
                    level.setBlockAndUpdate(t.blockPosition(), Blocks.COBWEB.defaultBlockState());
                }
                hit(level, t, 8);
            }
            case 2 -> {
                say(level, "> /summon zombie");
                for (int i = 0; i < 4; i++) {
                    EntityType.ZOMBIE.spawn(level, blockPosition(), EntitySpawnReason.MOB_SUMMONED);
                }
            }
            case 3 -> {
                say(level, "> /effect give @target");
                t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                t.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 2));
            }
            default -> {
                say(level, "> /damage @target");
                level.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY() + 1, t.getZ(), 20, 1, 1, 1, 0);
                hit(level, t, Math.max(12, t.getHealth() * 0.5F));
            }
        }
    }

    private void tickDomain(ServerLevel level) {
        domainTicks--;
        if (domainTicks % 10 == 0) {
            for (int a = 0; a < 360; a += 4) {
                double r = Math.toRadians(a);
                level.sendParticles(ParticleTypes.END_ROD, cx + Math.cos(r) * RADIUS,
                        getY() + 2, cz + Math.sin(r) * RADIUS, 4, 0, 2, 0, 0);
            }
        }
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(RADIUS), v -> v != this
                        && !(v instanceof Caster)
                        && distanceToSqr(v) <= RADIUS * RADIUS
                        && !(v instanceof Player p && (p.isCreative() || p.isSpectator())));
        // Barrier: whoever has been inside is pulled back until the domain closes
        for (LivingEntity v : victims) trapped.add(v.getUUID());
        trapped.add(getUUID());
        for (UUID id : trapped) {
            if (level.getEntity(id) instanceof LivingEntity v && v.isAlive()
                    && !(v instanceof Player p && (p.isCreative() || p.isSpectator()))) {
                double dx = v.getX() - cx, dz = v.getZ() - cz;
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > RADIUS - 1) {
                    double f = (RADIUS - 2) / dist;
                    v.teleportTo(cx + dx * f, v.getY(), cz + dz * f);
                }
            }
        }
        for (LivingEntity v : victims) {
            // Stun: players are slowed hard, mobs are fully frozen
            v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 6));
            v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20, 2));
            v.setTicksFrozen(200);
            if (v instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setDeltaMovement(0, Math.min(0, mob.getDeltaMovement().y), 0);
            }
            if (domainTicks % 20 == 0) hit(level, v, 3);
        }
    }

    private void aura(ServerLevel level) {
        var particle = switch (kind) {
            case STORM -> ParticleTypes.END_ROD;
            case EMBER -> ParticleTypes.FLAME;
            case ADAPT -> ParticleTypes.ENCHANT;
            case ELEMENT -> ParticleTypes.SOUL_FIRE_FLAME;
            case COMMAND -> ParticleTypes.PORTAL;
            default -> ParticleTypes.SQUID_INK;
        };
        level.sendParticles(particle, getX(), getY() + getBbHeight() / 2, getZ(),
                kind == GLOOM ? 30 : 12, 0.6, getBbHeight() / 3, 0.6, 0.02);
        if (kind == GLOOM) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 12, 0.8, 1, 0.8, 0.01);
        }
    }

    private void equip() {
        var item = switch (kind) {
            case STORM -> Items.TRIDENT;
            case EMBER -> Items.BLAZE_ROD;
            case ADAPT -> Items.SHIELD;
            case ELEMENT -> Items.END_ROD;
            case COMMAND -> Items.COMMAND_BLOCK;
            default -> Items.NETHERITE_SWORD;
        };
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (kind == ADAPT && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // Every repeat of the same damage type hurts 15% less, up to 90%
            int seen = learned.getOrDefault(source.getMsgId(), 0);
            boolean hurt = super.hurtServer(level, source, amount * (1 - Math.min(0.9F, seen * 0.15F)));
            if (hurt) {
                learned.put(source.getMsgId(), seen + 1);
                if (seen == 5) say(level, "The Adapter has adapted to: " + source.getMsgId());
            }
            return hurt;
        }
        return super.hurtServer(level, source, amount);
    }

    private void say(ServerLevel level, String text) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < 4096) p.sendSystemMessage(Component.literal(text));
        }
    }

    private void hit(ServerLevel level, LivingEntity t, float damage) {
        t.hurtServer(level, damageSources().indirectMagic(this, this), damage);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

    @Override
    public boolean isBaby() { return false; }

    @Override
    protected boolean convertsInWater() { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }
}

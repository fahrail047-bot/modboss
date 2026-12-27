package com.example.gloomking;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;

/** Tempest Oracle (storm = true) and Ember Tyrant (storm = false). */
public class Caster extends Zombie {
    private final boolean storm;
    private final ServerBossEvent bar;
    private int next;
    private static final double RADIUS = 12;
    private int domainTicks;
    private int domainCooldown;
    private double cx, cy, cz;

    public Caster(EntityType<? extends Caster> type, Level level, boolean storm) {
        super(type, level);
        this.storm = storm;
        this.xpReward = 200;
        this.bar = new ServerBossEvent(getUUID(),
                Component.literal(storm ? "Tempest Oracle" : "Ember Tyrant"),
                storm ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.NOTCHED_10);
    }

    public static AttributeSupplier.Builder attributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 400.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.SCALE, 1.4);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        bar.setProgress(getHealth() / getMaxHealth());
        LivingEntity t = getTarget();

        // Domain: opens below 70% health, lasts 10 seconds, then 30 seconds cooldown
        if (domainTicks > 0) {
            tickDomain(level);
        } else if (domainCooldown > 0) {
            domainCooldown--;
        } else if (t != null && getHealth() < getMaxHealth() * 0.7F) {
            domainTicks = 200;
            domainCooldown = 600;
            cx = getX(); cy = getY(); cz = getZ();
            String name = storm ? "Domain: Eye of the Storm" : "Domain: Ashen Furnace";
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(this) < 1024) p.sendSystemMessage(Component.literal(name));
            }
        }

        if (t == null || tickCount % 60 != 0) return;

        // Skills lock straight onto the target, so they never miss
        int skill = next++ % 3;
        double x = t.getX(), y = t.getY(), z = t.getZ();
        if (storm) {
            if (skill == 0) {            // Sky Verdict: lightning
                var bolt = EntityType.LIGHTNING_BOLT.spawn(level, t.blockPosition(), EntitySpawnReason.TRIGGERED);
                if (bolt != null) bolt.setVisualOnly(true);
                hit(level, t, 10);
            } else if (skill == 1) {     // Gale Step: teleport strike
                teleportTo(x + 1, y, z);
                level.sendParticles(ParticleTypes.CLOUD, x, y + 1, z, 80, 1, 1, 1, 0.2);
                hit(level, t, 8);
            } else {                     // Updraft: launch
                level.sendParticles(ParticleTypes.END_ROD, x, y, z, 120, 0.5, 2, 0.5, 0.1);
                hit(level, t, 6);
                t.push(0, 1.2, 0);
                t.hurtMarked = true;
            }
        } else {
            if (skill == 0) {            // Cinder Brand: burn
                level.sendParticles(ParticleTypes.FLAME, x, y + 1, z, 150, 0.6, 1, 0.6, 0.05);
                t.igniteForSeconds(5);
                hit(level, t, 7);
            } else if (skill == 1) {     // Meteor Fall
                level.sendParticles(ParticleTypes.LAVA, x, y + 3, z, 60, 1, 1, 1, 0);
                level.sendParticles(ParticleTypes.EXPLOSION, x, y + 1, z, 6, 1, 0.5, 1, 0);
                hit(level, t, 12);
            } else {                     // Soul Tithe: life steal
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 1, z, 100, 0.5, 1, 0.5, 0.1);
                hit(level, t, 8);
                heal(20);
            }
        }
    }

    private void tickDomain(ServerLevel level) {
        domainTicks--;
        if (domainTicks % 5 == 0) {
            var ring = storm ? ParticleTypes.END_ROD : ParticleTypes.FLAME;
            for (int a = 0; a < 360; a += 6) {
                double r = Math.toRadians(a);
                for (int h = 0; h < 4; h++) {
                    level.sendParticles(ring, cx + Math.cos(r) * RADIUS, cy + h * 1.5,
                            cz + Math.sin(r) * RADIUS, 1, 0, 0, 0, 0);
                }
            }
        }
        if (domainTicks % 20 != 0) return;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || p.distanceToSqr(cx, cy, cz) > RADIUS * RADIUS) continue;
            hit(level, p, 3);
            if (storm) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2));
            } else {
                p.igniteForSeconds(2);
                heal(5);
            }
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

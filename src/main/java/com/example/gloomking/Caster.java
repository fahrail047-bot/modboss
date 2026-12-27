package com.example.gloomking;

import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
import net.minecraft.core.Holder;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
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
    public static final int STORM = 0, EMBER = 1, ADAPT = 2, ELEMENT = 3, COMMAND = 4, GLOOM = 5,
            TELE = 6, SLASH = 7, GRAVITY = 8;
    public static final String[] NAMES = {"Tempest Oracle", "Ember Tyrant", "The Adapter",
            "Element Sovereign", "Command Overlord", "Gloom King", "Mind Puppeteer",
            "Blade Reaver", "Gravity Warden"};
    // Damage multiplier decides the rank: 1.0 = B, 1.2 = A, 1.4 = S, 1.6 = SS
    private static final float[] POWER = {1.0F, 1.0F, 1.2F, 1.2F, 1.4F, 1.6F, 1.2F, 1.4F, 1.2F};
    private static final int[] DURATION = {160, 240, 300, 220, 200, 200, 180, 200, 240};
    private static final double[] RADII = {20, 18, 16, 22, 24, 18, 20, 18, 18};
    private static final boolean[] CLOSED = {false, true, true, false, false, true, false, false, true};
    private static final String[] DOMAINS = {"Endless Thunder", "Ashen Furnace", "Hall of Evolution",
            "Elemental World", "Root Console", "Kingdom of Night", "Puppet Theater",
            "Thousand Cuts", "Collapsing Star"};
    private static final String[][] SKILLS = {{"Thunder Spear", "Chain Spark", "Gale Step", "Static Cage"},
            {"Cinder Brand", "Magma Ring", "Ash Cloud", "Ember Feast"},
            {"Counter Lunge", "Iron Evolution", "Mimic Weakness", "Rewrite"},
            {"Scepter Ray", "Frost Lance", "Stone Uprising", "Tidal Surge"},
            {"/summon zombie", "/summon fireball", "/tp @target", "/setblock cobweb"},
            {"Night Fang", "Eclipse", "Soul Drain", "Shadow Veil"},
            {"Puppet Lift", "Mind Slam", "Far Fling", "Object Storm"},
            {"Triple Fang", "Crimson Circle", "Long Edge", "Hamstring"},
            {"Singularity", "Repulse", "Crushing Weight", "Dark Orb"}};

    private static final List<Caster> ACTIVE = new ArrayList<>();
    private static final int ARENA = 20;
    private boolean hasHome;
    private int homeX, homeY, homeZ;
    private final int kind;
    private final ServerBossEvent bar;
    private final Map<String, Integer> learned = new HashMap<>();
    private final Set<UUID> trapped = new HashSet<>();
    private final Set<UUID> minions = new HashSet<>();
    private final int[] cooldown = new int[4];
    private int next, skillDelay = 100, domainTicks, domainCooldown, noRegen;
    private double cx, cy, cz;

    public Caster(EntityType<? extends Caster> type, Level level, int kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = 500;
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5 * POWER[kind]);
        var color = POWER[kind] >= 1.6F ? BossEvent.BossBarColor.RED
                : POWER[kind] >= 1.4F ? BossEvent.BossBarColor.YELLOW
                : POWER[kind] >= 1.2F ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE;
        this.bar = new ServerBossEvent(getUUID(), title(kind), color, BossEvent.BossBarOverlay.NOTCHED_10);
    }

    /** Name with a rank badge at both ends of the bar (glyphs from font/default.json). */
    private static Component title(int kind) {
        float power = POWER[kind];
        String badge = power >= 1.6F ? "\uE003" : power >= 1.4F ? "\uE002" : power >= 1.2F ? "\uE001" : "\uE000";
        int width = 0;
        for (char c : NAMES[kind].toCharArray()) width += c == 'i' ? 2 : c == 'l' ? 3 : c == 't' || c == ' ' ? 4 : 6;
        int gap = Math.max(4, (188 - width) / 2);
        String pad = "\uE011".repeat(gap / 8) + "\uE010".repeat(gap % 8);
        return Component.literal(badge + pad + NAMES[kind] + pad + badge);
    }

    public static AttributeSupplier.Builder attributes(double scale) {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 1024.0)
                .add(Attributes.ARMOR, 16.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.SCALE, scale);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.removeAllGoals(goal -> true);
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                (target, level) -> isEnemy(target)));
    }

    /** Everything alive is an enemy, except itself and its own minions. */
    private boolean isEnemy(LivingEntity v) {
        return v != this && !(v instanceof ArmorStand) && !minions.contains(v.getUUID()) && canAffect(v);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        minions.removeIf(id -> !(level.getEntity(id) instanceof LivingEntity m && m.isAlive()));
        if (!hasHome) buildTemple(level);
        stayHome();
        bar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 10 == 0) aura(level);
        if (getMainHandItem().isEmpty()) equip();
        if (noRegen > 0) noRegen--;
        if (tickCount % 20 == 0) heal(1);
        for (int i = 0; i < 4; i++) if (cooldown[i] > 0) cooldown[i]--;
        LivingEntity t = getTarget();
        if (t != null && !isEnemy(t)) {
            setTarget(null);
            t = null;
        }

        if (domainTicks > 0) {
            tickDomain(level);
        } else if (domainCooldown > 0) {
            domainCooldown--;
        } else if (t != null && getHealth() <= getMaxHealth() / 2
                && activeDomains() < 2) {
            ACTIVE.add(this);
            domainTicks = DURATION[kind];
            domainCooldown = 1800;
            noRegen = 1200;
            trapped.clear();
            cx = getX();
            cy = getY();
            cz = getZ();
            setHealth(getHealth() * 0.9F);
            say(level, NAMES[kind] + " - Domain: " + DOMAINS[kind]);
        }

        // Between skills the boss only uses its basic attack
        if (skillDelay > 0) {
            skillDelay--;
        } else if (t != null && distanceToSqr(t) < 900) {
            for (int tries = 0; tries < 4; tries++) {
                int i = next++ % 4;
                if (cooldown[i] > 0) continue;
                cooldown[i] = 400;   // each skill: 20 seconds
                skillDelay = 120;    // at least 6 seconds between skills
                say(level, NAMES[kind] + ": " + SKILLS[kind][i]);
                cast(level, t, kind * 4 + i);
                break;
            }
        }
    }

    private void cast(ServerLevel level, LivingEntity t, int id) {
        float d = 4 * POWER[kind];
        switch (id) {
            case 0 -> { bolt(level,t); hit(level,t,d); }
            case 1 -> { for (var e : around(level,t,8)) { fx(level,ParticleTypes.ELECTRIC_SPARK,e,40); hit(level,e,d*0.7F); } }
            case 2 -> { teleportTo(t.getX()+1.5,t.getY(),t.getZ()); fx(level,ParticleTypes.CLOUD,t,60); effect(t,MobEffects.NAUSEA,5,0); }
            case 3 -> { effect(t,MobEffects.SLOWNESS,3,3); effect(t,MobEffects.GLOWING,6,0); Design.ring(level,ParticleTypes.ELECTRIC_SPARK,t.getX(),t.getY()+1,t.getZ(),2); }
            case 4 -> { t.igniteForSeconds(5); fx(level,ParticleTypes.FLAME,t,80); hit(level,t,d*0.6F); }
            case 5 -> { for (var e : around(level,this,7)) { e.igniteForSeconds(3); hit(level,e,d); } Design.ring(level,ParticleTypes.LAVA,getX(),getY()+0.5,getZ(),7); }
            case 6 -> { for (var e : around(level,t,5)) effect(e,MobEffects.BLINDNESS,3,0); fx(level,ParticleTypes.LARGE_SMOKE,t,150); }
            case 7 -> { hit(level,t,d*0.7F); heal(25); fx(level,ParticleTypes.SOUL_FIRE_FLAME,this,80); }
            case 8 -> { move(this,(t.getX()-getX())*0.2,0.5,(t.getZ()-getZ())*0.2); hit(level,t,d); }
            case 9 -> { effect(this,MobEffects.RESISTANCE,6,1); fx(level,ParticleTypes.ENCHANT,this,150); }
            case 10 -> { effect(t,MobEffects.WEAKNESS,6,1); effect(this,MobEffects.STRENGTH,6,0); fx(level,ParticleTypes.WITCH,t,60); }
            case 11 -> { learned.clear(); effect(this,MobEffects.SPEED,5,1); fx(level,ParticleTypes.ENCHANTED_HIT,this,100); }
            case 12 -> { AstralScepter.beam(level,getEyePosition(),t.getEyePosition()); AstralScepter.strike(level,this,t,AstralScepter.BEAM); }
            case 13 -> { t.setTicksFrozen(240); effect(t,MobEffects.SLOWNESS,4,2); line(level,ParticleTypes.SNOWFLAKE,t); hit(level,t,d*0.8F); }
            case 14 -> { for (var e : around(level,t,4)) { move(e,0,0.9,0); hit(level,e,d*0.8F); } fx(level,ParticleTypes.EXPLOSION,t,8); }
            case 15 -> { for (var e : around(level,this,9)) pull(e,getX(),getZ(),-1.8); Design.ring(level,ParticleTypes.BUBBLE_POP,getX(),getY()+1,getZ(),9); }
            case 16 -> { for (int i=0;i<3 && minions.size()<6;i++) { var z=EntityType.ZOMBIE.spawn(level,blockPosition(),EntitySpawnReason.MOB_SUMMONED); if (z!=null) minions.add(z.getUUID()); } }
            case 17 -> { for (int i=-2;i<=2;i++) beam(level,ParticleTypes.FLAME,t,i); t.igniteForSeconds(4); hit(level,t,d); }
            case 18 -> { t.teleportTo(getX()+1.5,getY(),getZ()); fx(level,ParticleTypes.PORTAL,t,100); }
            case 19 -> { if (level.getBlockState(t.blockPosition()).isAir()) level.setBlockAndUpdate(t.blockPosition(),Blocks.COBWEB.defaultBlockState()); }
            case 20 -> { line(level,ParticleTypes.SQUID_INK,t); effect(t,MobEffects.WITHER,3,1); hit(level,t,d); }
            case 21 -> { for (var e : around(level,this,14)) effect(e,MobEffects.DARKNESS,5,0); fx(level,ParticleTypes.SQUID_INK,this,300); }
            case 22 -> { for (var e : around(level,this,8)) { hit(level,e,d*0.5F); heal(8); fx(level,ParticleTypes.SOUL,e,20); } }
            case 23 -> { effect(this,MobEffects.INVISIBILITY,4,0); effect(this,MobEffects.SPEED,4,1); fx(level,ParticleTypes.LARGE_SMOKE,this,120); }
            case 24 -> { effect(t,MobEffects.LEVITATION,2,2); effect(t,MobEffects.SLOW_FALLING,5,0); fx(level,ParticleTypes.END_ROD,t,50); }
            case 25 -> { move(t,0,-2,0); fx(level,ParticleTypes.EXPLOSION,t,4); hit(level,t,d); }
            case 26 -> { pull(t,getX(),getZ(),-2.2); move(t,0,0.5,0); line(level,ParticleTypes.WITCH,t); }
            case 27 -> { for (var e : around(level,this,8)) { fx(level,ParticleTypes.CRIT,e,40); hit(level,e,d*0.7F); } }
            case 28 -> { for (int i=0;i<3;i++) hit(level,t,d*0.4F); fx(level,ParticleTypes.SWEEP_ATTACK,t,9); }
            case 29 -> { for (var e : around(level,this,6)) hit(level,e,d); Design.ring(level,ParticleTypes.SWEEP_ATTACK,getX(),getY()+1,getZ(),5); }
            case 30 -> { line(level,ParticleTypes.CRIT,t); hit(level,t,d*1.2F); }
            case 31 -> { effect(t,MobEffects.SLOWNESS,4,2); effect(t,MobEffects.MINING_FATIGUE,4,0); hit(level,t,d*0.5F); }
            case 32 -> { for (var e : around(level,this,16)) pull(e,getX(),getZ(),0.8); fx(level,ParticleTypes.PORTAL,this,300); }
            case 33 -> { for (var e : around(level,this,8)) { pull(e,getX(),getZ(),-2); hit(level,e,d*0.6F); } fx(level,ParticleTypes.EXPLOSION,this,10); }
            case 34 -> { effect(t,MobEffects.SLOWNESS,3,5); move(t,0,-1,0); effect(t,MobEffects.HUNGER,6,1); hit(level,t,d*0.7F); }
            case 35 -> { beam(level,ParticleTypes.PORTAL,t,0); for (var e : around(level,t,3)) hit(level,e,d*0.9F); }
            default -> { }
        }
    }

    private void tickDomain(ServerLevel level) {
        domainTicks--;
        double radius = RADII[kind];
        if (domainTicks % 20 == 0) {
            Caster r = rival();
            Design.draw(level, cx, cy, cz, radius, kind, domainTicks, CLOSED[kind],
                    r == null ? Double.NaN : r.cx, r == null ? Double.NaN : r.cz);
        }
        if (domainTicks % 10 != 0) return; // scan creatures twice a second, not every tick
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(radius), v -> isEnemy(v) && v.distanceToSqr(cx, v.getY(), cz) <= radius * radius && ownSide(v) && canAffect(v));
        if (CLOSED[kind]) {
            for (LivingEntity v : victims) trapped.add(v.getUUID());
            trapped.add(getUUID());
            for (UUID id : trapped) {
                if (level.getEntity(id) instanceof LivingEntity v && v.isAlive() && canAffect(v) && ownSide(v)) {
                    double dx = v.getX() - cx, dz = v.getZ() - cz;
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist > radius - 1) {
                        double f = (radius - 2) / dist;
                        v.teleportTo(cx + dx * f, v.getY(), cz + dz * f);
                    }
                }
            }
        }
        for (LivingEntity v : victims) {
            v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 4));
            if (v instanceof Mob mob) mob.getNavigation().stop();
            if (domainTicks % 20 != 0) continue;
            float damage = 1.5F * POWER[kind];
            switch (kind) {
                case STORM -> fx(level, ParticleTypes.ELECTRIC_SPARK, v, 4);
                case EMBER -> v.igniteForSeconds(3);
                case ADAPT -> v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 3));
                case ELEMENT -> v.setTicksFrozen(200);
                case COMMAND -> {
                    fx(level, ParticleTypes.FLAME, v, 4);
                    v.igniteForSeconds(4);
                    damage = 2 * POWER[kind];
                }
                case GLOOM -> {
                    v.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                    v.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, 1));
                }
                case TELE -> v.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 15, 2));
                case SLASH -> {
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, v.getX(), v.getY() + 1, v.getZ(), 6, 0.6, 0.6, 0.6, 0);
                    damage = 2.5F * POWER[kind];
                }
                default -> pull(v, cx, cz, 0.35);
            }
            hit(level, v, damage);
        }
    }

    private int activeDomains() {
        ACTIVE.removeIf(c -> !c.isAlive() || c.domainTicks <= 0);
        return ACTIVE.size();
    }

    /** Another live domain that overlaps this one, or null. */
    private Caster rival() {
        activeDomains();
        for (Caster c : ACTIVE) {
            double reach = RADII[kind] + RADII[c.kind];
            if (c != this && c.level() == level() && (c.cx - cx) * (c.cx - cx) + (c.cz - cz) * (c.cz - cz) < reach * reach) {
                return c;
            }
        }
        return null;
    }

    private boolean ownSide(LivingEntity v) {
        Caster r = rival();
        return r == null || Design.ownSide(v.getX(), v.getZ(), cx, cz, r.cx, r.cz);
    }

    /** Builds the boss's temple arena once, where it first appears. */
    private void buildTemple(ServerLevel level) {
        hasHome = true;
        homeX = blockPosition().getX();
        homeY = blockPosition().getY();
        homeZ = blockPosition().getZ();
        var floor = switch (kind) {
            case STORM -> Blocks.PRISMARINE_BRICKS;
            case EMBER -> Blocks.NETHER_BRICKS;
            case ADAPT -> Blocks.QUARTZ_BLOCK;
            case ELEMENT -> Blocks.PURPUR_BLOCK;
            case COMMAND -> Blocks.SANDSTONE;
            case GLOOM -> Blocks.POLISHED_BLACKSTONE_BRICKS;
            case TELE -> Blocks.END_STONE_BRICKS;
            case SLASH -> Blocks.RED_NETHER_BRICKS;
            default -> Blocks.DEEPSLATE_BRICKS;
        };
        for (int x = -ARENA; x <= ARENA; x++) {
            for (int z = -ARENA; z <= ARENA; z++) {
                int sq = x * x + z * z;
                if (sq > ARENA * ARENA) continue;
                place(level, x, -1, z, floor);
                for (int y = 0; y < 9; y++) place(level, x, y, z, Blocks.AIR);
                if (sq > (ARENA - 1) * (ARENA - 1)) place(level, x, 0, z, floor); // low rim
            }
        }
        for (int i = 0; i < 8; i++) { // pillars with lanterns
            int x = (int) Math.round(Math.cos(i * Math.PI / 4) * 16);
            int z = (int) Math.round(Math.sin(i * Math.PI / 4) * 16);
            for (int y = 0; y < 6; y++) place(level, x, y, z, floor);
            place(level, x, 6, z, Blocks.SEA_LANTERN);
        }
        // the boss's house: a shrine with a stepped roof at the north side
        for (int y = 0; y < 5; y++) {
            for (int x : new int[] {-5, 5}) {
                place(level, x, y, -14, floor);
                place(level, x, y, -8, floor);
            }
        }
        for (int step = 0; step < 4; step++) {
            for (int x = -6 + step; x <= 6 - step; x++) {
                for (int z = -15 + step; z <= -7 - step; z++) place(level, x, 5 + step, z, floor);
            }
        }
        place(level, 0, 0, -13, Blocks.SEA_LANTERN);
    }

    private void place(ServerLevel level, int x, int y, int z, net.minecraft.world.level.block.Block block) {
        level.setBlock(new BlockPos(homeX + x, homeY + y, homeZ + z), block.defaultBlockState(), 2);
    }

    /** The boss can never leave its own arena. */
    private void stayHome() {
        double dx = getX() - (homeX + 0.5), dz = getZ() - (homeZ + 0.5);
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (getY() < homeY - 4 || getY() > homeY + 25) {
            teleportTo(homeX + 0.5, homeY, homeZ + 0.5);
        } else if (dist > ARENA - 2) {
            double f = (ARENA - 3) / dist;
            teleportTo(homeX + 0.5 + dx * f, getY(), homeZ + 0.5 + dz * f);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("HasHome", hasHome);
        output.putInt("HomeX", homeX);
        output.putInt("HomeY", homeY);
        output.putInt("HomeZ", homeZ);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        hasHome = input.getBooleanOr("HasHome", false);
        homeX = input.getIntOr("HomeX", 0);
        homeY = input.getIntOr("HomeY", 0);
        homeZ = input.getIntOr("HomeZ", 0);
    }

    private boolean canAffect(LivingEntity v) {
        return !(v instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    private List<LivingEntity> around(ServerLevel level, LivingEntity center, double range) {
        return level.getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(range), this::isEnemy);
    }

    private void effect(LivingEntity e, Holder<MobEffect> type, int seconds, int amplifier) {
        e.addEffect(new MobEffectInstance(type, seconds * 20, amplifier));
    }

    private void fx(ServerLevel level, SimpleParticleType p, LivingEntity e, int count) {
        level.sendParticles(p, e.getX(), e.getY() + 1, e.getZ(), count, 0.8, 1, 0.8, 0.05);
    }

    private void line(ServerLevel level, SimpleParticleType p, LivingEntity t) {
        Design.line(level, p, getX(), getY() + 2, getZ(), t.getX(), t.getY() + 1, t.getZ());
    }

    private void move(LivingEntity e, double x, double y, double z) {
        e.push(x, y, z);
        e.hurtMarked = true;
    }

    private void bolt(ServerLevel level, LivingEntity t) {
        var bolt = EntityType.LIGHTNING_BOLT.spawn(level, t.blockPosition(), EntitySpawnReason.TRIGGERED);
        if (bolt != null) bolt.setVisualOnly(true);
    }

    private void pull(LivingEntity v, double x, double z, double strength) {
        double dx = x - v.getX(), dz = z - v.getZ();
        double d = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        v.push(dx / d * strength, 0, dz / d * strength);
        v.hurtMarked = true;
    }

    private void beam(ServerLevel level, net.minecraft.core.particles.SimpleParticleType p, LivingEntity t, int spread) {
        for (int i = 1; i <= 24; i++) {
            double f = i / 24.0;
            double bend = Math.sin(f * Math.PI) * spread;
            level.sendParticles(p, true, false, getX() + (t.getX() - getX()) * f + bend,
                    getY() + 2 + (t.getY() - getY() - 1) * f,
                    getZ() + (t.getZ() - getZ()) * f + bend, 3, 0.1, 0.1, 0.1, 0);
        }
    }

    @Override
    public void heal(float amount) {
        if (noRegen <= 0) super.heal(amount);
    }

    private void aura(ServerLevel level) {
        var particle = switch (kind) {
            case STORM -> ParticleTypes.END_ROD;
            case EMBER -> ParticleTypes.FLAME;
            case ADAPT -> ParticleTypes.ENCHANT;
            case ELEMENT -> ParticleTypes.SOUL_FIRE_FLAME;
            case COMMAND, GRAVITY -> ParticleTypes.PORTAL;
            case TELE -> ParticleTypes.END_ROD;
            case SLASH -> ParticleTypes.CRIT;
            default -> ParticleTypes.SQUID_INK;
        };
        level.sendParticles(particle, getX(), getY() + getBbHeight() / 2, getZ(),
                kind == GLOOM ? 10 : 4, 0.6, getBbHeight() / 3, 0.6, 0.02);
        if (kind == GLOOM) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 4, 0.8, 1, 0.8, 0.01);
        }
    }

    private void equip() {
        var item = switch (kind) {
            case STORM -> Items.TRIDENT;
            case EMBER -> Items.BLAZE_ROD;
            case ADAPT -> Items.SHIELD;
            case ELEMENT -> GloomKingMod.SCEPTER;
            case COMMAND -> Items.COMMAND_BLOCK;
            case TELE -> Items.BOOK;
            case SLASH -> Items.NETHERITE_AXE;
            case GRAVITY -> Items.ENDER_EYE;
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
            boolean hurt = super.hurtServer(level, source, amount * (1 - Math.min(0.5F, seen * 0.07F)));
            if (hurt) {
                learned.put(source.getMsgId(), seen + 1);
                if (seen == 7) say(level, "The Adapter has adapted to: " + source.getMsgId());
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
        t.invulnerableTime = 0;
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

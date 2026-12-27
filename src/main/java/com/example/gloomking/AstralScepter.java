package com.example.gloomking;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class AstralScepter extends Item {
    static final float BEAM = 8, DOMAIN = 2, PLAYER_BONUS = 1.25F;
    private static final List<Field> FIELDS = new ArrayList<>();

    private static class Field {
        ServerLevel level;
        Player owner;
        Vec3 center;
        int ticks = 200;
    }

    public AstralScepter(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server) {
            if (player.isShiftKeyDown()) {
                Field f = new Field();
                f.level = server;
                f.owner = player;
                f.center = player.position();
                FIELDS.add(f);
                player.getCooldowns().addCooldown(player.getItemInHand(hand), 600);
            } else {
                Vec3 start = player.getEyePosition();
                Vec3 end = start.add(player.getLookAngle().scale(40));
                for (int i = 2; i <= 40; i++) { // stop at the first creature in the way
                    Vec3 p = start.add(player.getLookAngle().scale(i));
                    var found = server.getEntitiesOfClass(LivingEntity.class,
                            new AABB(p, p).inflate(1.2), e -> e != player);
                    if (!found.isEmpty()) {
                        end = p;
                        strike(server, player, found.get(0), BEAM * PLAYER_BONUS);
                        break;
                    }
                }
                beam(server, start.add(0, -0.3, 0), end);
                player.getCooldowns().addCooldown(player.getItemInHand(hand), 20);
            }
        }
        return InteractionResult.SUCCESS;
    }

    static void beam(ServerLevel level, Vec3 a, Vec3 b) {
        var p = new net.minecraft.core.particles.DustParticleOptions(Design.COLORS[9], 3.0F);
        Design.line(level, p, a.x, a.y, a.z, b.x, b.y, b.z);
        Design.ring(level, p, b.x, b.y, b.z, 1.5);
    }

    static void strike(ServerLevel level, LivingEntity owner, LivingEntity target, float damage) {
        target.invulnerableTime = 0;
        target.hurtServer(level, level.damageSources().indirectMagic(owner, owner), damage);
    }

    /** Runs the player's domains every tick. */
    static void tick(ServerLevel level) {
        FIELDS.removeIf(f -> f.level == level && (--f.ticks <= 0 || !f.owner.isAlive()));
        for (Field f : FIELDS) {
            if (f.level != level) continue;
            Vec3 c = f.center;
            if (f.ticks % 10 == 0) Design.draw(level, c.x, c.y, c.z, 14, 9, f.ticks, true, Double.NaN, Double.NaN);
            if (f.ticks % 20 != 0) continue;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(c, c).inflate(14), e -> e != f.owner && e.distanceToSqr(c) <= 196)) {
                strike(level, f.owner, e, DOMAIN * PLAYER_BONUS);
            }
        }
    }
}

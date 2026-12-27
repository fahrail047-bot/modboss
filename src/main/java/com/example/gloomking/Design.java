package com.example.gloomking;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;

/** Rotating magic circle, star sigil, pillar and dome. */
public final class Design {
    // Same order as Caster.NAMES, the last entry is the player's scepter
    static final int[] COLORS = {0x66CCFF, 0xFF5511, 0xFFD966, 0xAA55FF, 0xFF9900,
            0xCC0022, 0xFF66CC, 0xEEEEEE, 0x5522FF, 0x33FFDD};
    static final int[] POINTS = {5, 7, 8, 9, 12, 6, 10, 11, 4, 8};

    static void draw(ServerLevel level, double x, double y, double z, double r, int kind, long time, boolean dome) {
        var main = new DustParticleOptions(COLORS[kind], 4.0F);
        var accent = new DustParticleOptions(0xFFFFFF, 2.5F);
        double spin = time * 0.01;
        ring(level, main, x, y + 0.3, z, r);
        ring(level, accent, x, y + 0.3, z, r * 0.92);
        ring(level, main, x, y + 0.3, z, r * 0.4);
        int n = POINTS[kind];
        int skip = Math.max(2, n / 2 - 1);
        for (int i = 0; i < n; i++) {
            double a = spin + Math.PI * 2 * i / n;
            double b = spin + Math.PI * 2 * (i + skip) / n;
            line(level, main, x + Math.cos(a) * r * 0.92, y + 0.3, z + Math.sin(a) * r * 0.92,
                    x + Math.cos(b) * r * 0.92, y + 0.3, z + Math.sin(b) * r * 0.92);
            // glowing obelisk on every point of the star
            line(level, accent, x + Math.cos(a) * r * 0.92, y, z + Math.sin(a) * r * 0.92,
                    x + Math.cos(a) * r * 0.92, y + 10, z + Math.sin(a) * r * 0.92);
        }
        line(level, accent, x, y + 14, z, x, y + 30, z);
        ring(level, main, x, y + 20, z, r * 0.2);
        ring(level, accent, x, y + 24, z, r * 0.12);
        if (dome) {
            for (int m = 0; m < 12; m++) {
                double a = Math.PI * 2 * m / 12 - spin;
                for (double t = 0; t <= Math.PI / 2; t += 2.0 / r) {
                    put(level, main, x + Math.cos(a) * Math.cos(t) * r, y + Math.sin(t) * r * 0.6,
                            z + Math.sin(a) * Math.cos(t) * r);
                }
            }
        }
    }

    static void ring(ServerLevel level, ParticleOptions p, double x, double y, double z, double r) {
        for (double a = 0; a < Math.PI * 2; a += 1.5 / r) {
            put(level, p, x + Math.cos(a) * r, y, z + Math.sin(a) * r);
        }
    }

    static void line(ServerLevel level, ParticleOptions p, double x1, double y1, double z1,
                     double x2, double y2, double z2) {
        double len = Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1) + (z2 - z1) * (z2 - z1));
        int steps = (int) (len / 1.2) + 1;
        for (int i = 0; i <= steps; i++) {
            double f = (double) i / steps;
            put(level, p, x1 + (x2 - x1) * f, y1 + (y2 - y1) * f, z1 + (z2 - z1) * f);
        }
    }

    private static void put(ServerLevel level, ParticleOptions p, double x, double y, double z) {
        level.sendParticles(p, true, false, x, y, z, 1, 0, 0, 0, 0);
    }
}

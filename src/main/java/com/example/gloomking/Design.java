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

    /** Light version: at most about 200 particles, drawn once per second. */
    static void draw(ServerLevel level, double x, double y, double z, double r, int kind, long time, boolean dome, double ox, double oz) {
        // ox/oz = centre of a rival domain (NaN = none): only draw our own half
        cx = x; cz = z; rx = ox; rz = oz;
        var main = new DustParticleOptions(COLORS[kind], 4.0F);
        double spin = time * 0.01;
        for (int i = 0; i < 72; i++) { // outer circle
            double a = Math.PI * 2 * i / 72;
            put(level, main, x + Math.cos(a) * r, y + 0.5, z + Math.sin(a) * r);
        }
        int n = POINTS[kind];
        for (int i = 0; i < n; i++) { // star sigil and pillars
            double a = spin + Math.PI * 2 * i / n;
            double c = spin + Math.PI * 2 * (i + Math.max(2, n / 2 - 1)) / n;
            for (int k = 0; k < 8; k++) {
                double f = k / 8.0;
                put(level, main, x + (Math.cos(a) * (1 - f) + Math.cos(c) * f) * r * 0.6, y + 0.5,
                        z + (Math.sin(a) * (1 - f) + Math.sin(c) * f) * r * 0.6);
            }
            for (int h = 1; h <= (dome ? 4 : 2); h++) {
                put(level, main, x + Math.cos(a) * r, y + h * 2.5, z + Math.sin(a) * r);
            }
        }
        rx = Double.NaN;
        rz = Double.NaN;
    }

    private static double cx, cz, rx = Double.NaN, rz = Double.NaN;

    /** True if the point is nearer to (ax, az) than to the rival centre. */
    static boolean ownSide(double x, double z, double ax, double az, double bx, double bz) {
        return Double.isNaN(bx) || (x - ax) * (x - ax) + (z - az) * (z - az)
                <= (x - bx) * (x - bx) + (z - bz) * (z - bz);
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
        if (!ownSide(x, z, cx, cz, rx, rz)) return;
        level.sendParticles(p, true, false, x, y, z, 1, 0, 0, 0, 0);
    }
}

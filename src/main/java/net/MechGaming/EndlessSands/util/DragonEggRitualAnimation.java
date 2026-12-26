package net.MechGaming.EndlessSands.util;

import net.minecraft.util.Mth;

public final class DragonEggRitualAnimation {
    public static final int WAIT_TICKS = 20;
    public static final int SPLIT_END = WAIT_TICKS + 60;
    public static final int LAND_TICK = SPLIT_END + 24;
    public static final int END_TICK = LAND_TICK + 32;

    // Rotation keys from dragon_egg_animated.bbmodel's ripped_in_half animation, five ticks apart.
    private static final float[] EGG_X = {0, 0, 15, 0, -15, 0, 15, 0, -15, 0};
    private static final float[] EGG_Z = {0, -15, 0, 15, 0, -15, 0, 15, 0, 0};
    private static final float[] HALF_X = {0, 15, -15, 0};

    private DragonEggRitualAnimation() { }

    public static Pose sample(float elapsed, int side, double landingDistance) {
        float animation = elapsed - WAIT_TICKS;
        if (elapsed < SPLIT_END) {
            float split = Mth.clamp((animation - 45) / 15, 0, 1);
            return new Pose(interpolate(EGG_X, animation / 5), interpolate(EGG_Z, animation / 5),
                    side * interpolate(HALF_X, (animation - 45) / 5), side * split * 0.5D);
        }
        double slide = Mth.clamp((elapsed - SPLIT_END) / (LAND_TICK - SPLIT_END), 0, 1);
        double eased = slide * slide * (3 - 2 * slide);
        return new Pose(0, 0, 0, side * Mth.lerp(eased, 0.5D, landingDistance));
    }

    private static float interpolate(float[] values, float key) {
        if (key <= 0) return values[0];
        int from = Mth.floor(key);
        if (from >= values.length - 1) return values[values.length - 1];
        return Mth.lerp(key - from, values[from], values[from + 1]);
    }

    public record Pose(float wholeX, float wholeZ, float halfX, double offset) { }
}

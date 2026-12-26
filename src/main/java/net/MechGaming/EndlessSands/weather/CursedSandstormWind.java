package net.MechGaming.EndlessSands.weather;

import net.minecraft.world.phys.Vec3;

public record CursedSandstormWind(Vec3 direction, double gust) {
    public static CursedSandstormWind at(long tick) {
        double cycle = (tick % 720) * (2 * Math.PI / 720);
        double heading = cycle + Math.sin(cycle * 3) * 0.65;
        double gust = 0.5 + 0.5 * Math.sin(cycle * 9 + Math.sin(cycle * 4));
        return new CursedSandstormWind(new Vec3(Math.cos(heading), 0, Math.sin(heading)), gust);
    }
}

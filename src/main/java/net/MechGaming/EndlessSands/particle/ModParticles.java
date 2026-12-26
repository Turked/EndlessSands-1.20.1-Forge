package net.MechGaming.EndlessSands.particle;

import net.MechGaming.EndlessSands.EndlessSands;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, EndlessSands.MOD_ID);
    public static final RegistryObject<SimpleParticleType> BATTLEGROUND_EVAPORATION =
            PARTICLES.register("battleground_evaporation", () -> new SimpleParticleType(false));

    private ModParticles() { }
}

package com.example.crimsonking;

import mod.chloeprime.aaaparticles.api.common.AAALevel;
import mod.chloeprime.aaaparticles.api.common.ParticleEmitterInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** เล่นไฟล์ assets/crimsonking/effeks/<name>.efkefc */
public class Effek {
    public static void play(ServerLevel level, String name, Vec3 at, float scale) {
        ParticleEmitterInfo info = new ParticleEmitterInfo(new ResourceLocation(CrimsonKing.ID, name));
        AAALevel.addParticle(level, true, info.position(at.x, at.y, at.z).scale(scale));
    }
}

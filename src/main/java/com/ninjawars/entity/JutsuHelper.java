package com.ninjawars.entity;

import com.ninjawars.Village;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class JutsuHelper {
    private JutsuHelper() {}

    public static void cast(Mob caster, Village v, float dmg, LivingEntity target) {
        if (!(caster.level() instanceof ServerLevel sl)) return;
        ParticleOptions trail;
        switch (v.element) {
            case FIRE -> trail = ParticleTypes.FLAME;
            case WIND -> trail = ParticleTypes.CLOUD;
            case WATER -> trail = ParticleTypes.SPLASH;
            case LIGHTNING -> trail = ParticleTypes.ELECTRIC_SPARK;
            default -> trail = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
        }
        Vec3 from = caster.getEyePosition(), to = target.getEyePosition();
        Vec3 dir = to.subtract(from);
        int steps = (int) Math.max(4, dir.length() * 2);
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.add(dir.scale(i / (double) steps));
            sl.sendParticles(trail, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.01);
        }
        switch (v.element) {
            case FIRE -> { target.hurt(sl.damageSources().mobAttack(caster), dmg); target.setSecondsOnFire(4);
                sl.playSound(null, caster.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1f, 1f); }
            case WIND -> { target.hurt(sl.damageSources().mobAttack(caster), dmg);
                target.knockback(1.2, caster.getX() - target.getX(), caster.getZ() - target.getZ());
                sl.playSound(null, caster.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1f, 1.4f); }
            case WATER -> { target.hurt(sl.damageSources().mobAttack(caster), dmg);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                sl.playSound(null, caster.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.HOSTILE, 1f, 1f); }
            case LIGHTNING -> {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                if (bolt != null) { bolt.moveTo(target.position()); bolt.setVisualOnly(true); sl.addFreshEntity(bolt); }
                target.hurt(sl.damageSources().mobAttack(caster), dmg * 1.3f);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0)); }
            default -> { target.hurt(sl.damageSources().mobAttack(caster), dmg);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                target.setDeltaMovement(target.getDeltaMovement().add(0, 0.4, 0)); target.hurtMarked = true;
                sl.playSound(null, caster.blockPosition(), SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1f, 0.7f); }
        }
    }
}

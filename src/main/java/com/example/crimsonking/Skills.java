package com.example.crimsonking;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import java.util.*;

@Mod.EventBusSubscriber(modid = CrimsonKing.ID)
public class Skills {
    // คูลดาวน์ (tick) ของ Z, X, C : 20 tick = 1 วินาที
    private static final int[] COOLDOWN = {300, 160, 1200};
    private static final Map<String, Long> READY = new HashMap<>();
    private static final Map<UUID, Integer> ULTIMATE = new HashMap<>(); // อายุท่าอันติ

    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1F, 0F, 0.12F), 1.8F);
    private static final DustParticleOptions BLACK = new DustParticleOptions(new Vector3f(0.05F, 0F, 0F), 2.2F);
    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(1F, 0.85F, 0.88F), 0.8F);

    public static void use(ServerPlayer p, int skill) {
        if (skill < 0 || skill > 2 || !p.isAlive() || p.isSpectator()
                || !p.getMainHandItem().is(CrimsonKing.SWORD.get())) return;
        long now = p.server.getTickCount();
        String key = p.getUUID() + ":" + skill;
        long left = READY.getOrDefault(key, 0L) - now;
        if (left > 0 && left <= COOLDOWN[skill]) {
            p.displayClientMessage(Component.translatable("msg.crimsonking.cooldown", (left + 19) / 20), true);
            return;
        }
        READY.put(key, now + COOLDOWN[skill]);
        p.displayClientMessage(Component.translatable("skill.crimsonking." + skill), true);
        if (skill == 0) roar(p);
        else if (skill == 1) slash(p);
        else {
            ULTIMATE.put(p.getUUID(), 0);
            buff(p, MobEffects.DAMAGE_RESISTANCE, 80, 3);
            sound(p, SoundEvents.WARDEN_SONIC_CHARGE, 0.8F);
        }
    }

    // Z: คลื่นกดดัน ดีบัฟรอบตัว 12 บล็อก
    private static void roar(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int r = 2; r <= 12; r += 2)
            for (int a = 0; a < 360; a += 10) {
                double x = p.getX() + Math.cos(Math.toRadians(a)) * r;
                double z = p.getZ() + Math.sin(Math.toRadians(a)) * r;
                dust(level, r % 4 == 0 ? BLACK : RED, new Vec3(x, p.getY() + 0.3, z), 2, 0.15);
            }
        for (int i = 0; i < 8; i++)
            bolt(level, p.position().add(0, 1, 0), around(p.position(), level.random, 7, 3));
        for (LivingEntity t : targets(p, p.position(), 12)) {
            buff(t, MobEffects.MOVEMENT_SLOWDOWN, 160, 4);
            buff(t, MobEffects.WEAKNESS, 200, 2);
            buff(t, MobEffects.DIG_SLOWDOWN, 200, 2);
            buff(t, MobEffects.GLOWING, 200, 0);
            buff(t, MobEffects.DARKNESS, 100, 0);
            if (t instanceof Mob mob) mob.setTarget(null);
        }
        sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.7F);
    }

    // X: ฟันคลื่นอัสนีไปข้างหน้า 16 บล็อก พร้อมพุ่งตัว
    private static void slash(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle(), from = p.getEyePosition().add(0, -0.4, 0);
        Set<LivingEntity> hit = new HashSet<>();
        for (int i = 1; i <= 16; i++) {
            Vec3 point = from.add(look.scale(i));
            if (!level.getBlockState(net.minecraft.core.BlockPos.containing(point)).getCollisionShape(level,
                    net.minecraft.core.BlockPos.containing(point)).isEmpty()) break;
            bolt(level, from.add(look.scale(i - 1)), point);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, point.x, point.y, point.z, 1, 0.4, 0.2, 0.4, 0);
            hit.addAll(targets(p, point, 2.5));
        }
        for (LivingEntity t : hit) {
            damage(p, t, 55F);
            t.knockback(1.5, -look.x, -look.z);
            t.hurtMarked = true;
        }
        p.setDeltaMovement(look.x * 1.8, 0.2, look.z * 1.8);
        p.hurtMarked = true;
        sound(p, SoundEvents.TRIDENT_THUNDER, 1.3F);
    }

    // C: ชาร์จ 2 วินาที แล้วระเบิดอัสนี 5 ระลอก รัศมี 20 บล็อก
    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Integer age = ULTIMATE.get(p.getUUID());
        if (age == null) return;
        if (!p.isAlive() || age > 90) { ULTIMATE.remove(p.getUUID()); return; }
        ULTIMATE.put(p.getUUID(), age + 1);
        ServerLevel level = p.serverLevel();
        Vec3 c = p.position();
        if (age < 40) {
            for (int i = 0; i < 4; i++)
                bolt(level, c.add(0, 1, 0), around(c.add(0, 1, 0), level.random, 3, 4));
            dust(level, BLACK, c.add(0, 1, 0), 20, 0.8);
            return;
        }
        if ((age - 40) % 10 != 0) return;
        for (int i = 0; i < 16; i++) {
            Vec3 ground = around(c, level.random, 18, 1);
            bolt(level, ground.add(0, 14, 0), ground);
        }
        for (int i = 0; i < 4; i++) {
            Vec3 v = around(c, level.random, 14, 1);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, v.x, v.y, v.z, 1, 0, 0, 0, 0);
        }
        for (LivingEntity t : targets(p, c, 20)) {
            LightningBolt l = EntityType.LIGHTNING_BOLT.create(level);
            if (l != null) {
                l.moveTo(t.position());
                l.setVisualOnly(true); // ไม่ติดไฟ ไม่ทำลายของ
                level.addFreshEntity(l);
            }
            damage(p, t, 60F);
            t.setDeltaMovement(t.getDeltaMovement().add(0, 0.6, 0));
            t.hurtMarked = true;
        }
        sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8F);
        sound(p, SoundEvents.GENERIC_EXPLODE, 0.6F);
    }

    // เส้นสายฟ้าหยักๆ แกนขาว ขอบแดง แตกกิ่งดำ
    private static void bolt(ServerLevel level, Vec3 a, Vec3 b) {
        int segments = Math.max(3, (int) a.distanceTo(b));
        Vec3 prev = a;
        for (int i = 1; i <= segments; i++) {
            Vec3 next = a.lerp(b, (double) i / segments);
            if (i < segments) next = around(next, level.random, 0.6, 0.6);
            for (int j = 0; j < 5; j++) {
                Vec3 v = prev.lerp(next, j / 5.0);
                dust(level, RED, v, 1, 0.07);
                dust(level, WHITE, v, 1, 0);
            }
            if (level.random.nextInt(3) == 0) dust(level, BLACK, around(next, level.random, 0.8, 0.8), 2, 0.1);
            prev = next;
        }
    }

    private static Vec3 around(Vec3 c, RandomSource r, double h, double v) {
        return c.add((r.nextDouble() * 2 - 1) * h, (r.nextDouble() * 2 - 1) * v, (r.nextDouble() * 2 - 1) * h);
    }

    private static void dust(ServerLevel l, DustParticleOptions d, Vec3 v, int count, double spread) {
        l.sendParticles(d, v.x, v.y, v.z, count, spread, spread, spread, 0);
    }

    private static List<LivingEntity> targets(ServerPlayer p, Vec3 c, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(c, c).inflate(r),
                t -> t != p && t.isAlive() && !(t instanceof ArmorStand) && !p.isAlliedTo(t)
                        && !(t instanceof TamableAnimal pet && pet.isOwnedBy(p))
                        && !(t instanceof Player other && !p.canHarmPlayer(other)));
    }

    private static void damage(ServerPlayer p, LivingEntity t, float amount) {
        t.invulnerableTime = 0;
        t.hurt(p.damageSources().playerAttack(p), amount);
    }

    private static void buff(LivingEntity t, MobEffect effect, int ticks, int level) {
        t.addEffect(new MobEffectInstance(effect, ticks, level));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float pitch) {
        p.serverLevel().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, 1.5F, pitch);
    }
}

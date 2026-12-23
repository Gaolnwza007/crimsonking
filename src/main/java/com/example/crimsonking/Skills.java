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
    private static final Map<UUID, Integer> KNEELING = new HashMap<>();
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
            buff(p, MobEffects.DAMAGE_RESISTANCE, 140, 4);
            send(p, new FxPacket(1, 125, new int[0]));
            Effek.play(p.serverLevel(), "charge", p.position(), 2F);
            sound(p, SoundEvents.WARDEN_SONIC_CHARGE, 0.8F);
        }
    }

    // Z: คลื่นกดดัน ดีบัฟรอบตัว 12 บล็อก
    private static void roar(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Effek.play(level, "roar", p.position(), 3F);
        for (int r = 2; r <= 20; r += 2)
            for (int a = 0; a < 360; a += 10) {
                double x = p.getX() + Math.cos(Math.toRadians(a)) * r;
                double z = p.getZ() + Math.sin(Math.toRadians(a)) * r;
                dust(level, r % 4 == 0 ? BLACK : RED, new Vec3(x, p.getY() + 0.3, z), 2, 0.15);
            }
        for (int i = 0; i < 8; i++)
            bolt(level, p.position().add(0, 1, 0), around(p.position(), level.random, 7, 3));
        for (LivingEntity t : targets(p, p.position(), 20)) {
            buff(t, MobEffects.MOVEMENT_SLOWDOWN, 160, 4);
            buff(t, MobEffects.WEAKNESS, 200, 2);
            buff(t, MobEffects.DIG_SLOWDOWN, 200, 2);
            buff(t, MobEffects.GLOWING, 200, 0);
            buff(t, MobEffects.DARKNESS, 100, 0);
            if (t instanceof Mob mob) mob.setTarget(null);
        }
        List<LivingEntity> down = targets(p, p.position(), 20);
        for (LivingEntity t : down) KNEELING.put(t.getUUID(), p.server.getTickCount() + 100);
        int[] ids = down.stream().mapToInt(Entity::getId).toArray();
        for (ServerPlayer viewer : p.serverLevel().players())
            if (viewer.distanceToSqr(p) < 96 * 96) {
                send(viewer, new FxPacket(0, 100, ids));
                send(viewer, new FxPacket(2, 14, new int[0]));
            }
        sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.7F);
    }

    // X: ฟันคลื่นอัสนีไปข้างหน้า 16 บล็อก พร้อมพุ่งตัว
    private static void slash(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle(), from = p.getEyePosition().add(0, -0.4, 0);
        Set<LivingEntity> hit = new HashSet<>();
        Effek.play(level, "slash", from.add(look.scale(3)), 2F);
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
        if (!p.isAlive() || age > 120) { ULTIMATE.remove(p.getUUID()); return; }
        ULTIMATE.put(p.getUUID(), age + 1);
        ServerLevel level = p.serverLevel();
        Vec3 c = p.position();
        if (age % 4 == 0) circle(level, c, 11, age * 0.04);
        if (age >= 20 && age < 50 && age % 2 == 0) orb(level, c.add(0, 5.5, 0), 0.4 + (age - 20) * 0.07, age);
        if (age >= 50 && age % 15 == 8) crescent(level, c.add(0, 1.5, 0), 9, age);
        if (age < 50) {
            // ชาร์จ: เกลียวพลังและสายฟ้ารอบตัว
            for (int i = 0; i < 6; i++) {
                double a = age * 0.35 + i * Math.PI / 3, r = 3.5 - age * 0.05;
                dust(level, i % 2 == 0 ? RED : BLACK, c.add(Math.cos(a) * r, age * 0.08, Math.sin(a) * r), 4, 0.1);
            }
            for (int i = 0; i < 3; i++)
                bolt(level, c.add(0, 1, 0), around(c.add(0, 1.5, 0), level.random, 4, 3));
            if (age % 12 == 0) sound(p, SoundEvents.WARDEN_HEARTBEAT, 0.6F);
            return;
        }
        // คลื่นกระแทกวงแหวนขยายออกถึง 50 บล็อก
        double radius = (age - 50) * 0.8;
        if (radius <= 50 && age % 2 == 0)
            for (int a = 0; a < 360; a += 5) {
                Vec3 v = c.add(Math.cos(Math.toRadians(a)) * radius, 0.5, Math.sin(Math.toRadians(a)) * radius);
                dust(level, a % 10 == 0 ? RED : BLACK, v, 2, 0.4);
            }
        if ((age - 50) % 15 != 0) return;
        Effek.play(level, "ultimate", c, 6F);
        // เสาแสงกลางวง
        for (double y = 0; y < 30; y += 0.5) dust(level, y % 1 == 0 ? WHITE : RED, c.add(0, y, 0), 4, 0.5);
        for (int i = 0; i < 18; i++) {
            Vec3 ground = around(c, level.random, 45, 1);
            bolt(level, ground.add(0, 18, 0), ground);
        }
        for (int i = 0; i < 6; i++) {
            Vec3 v = around(c, level.random, 35, 1);
            show(level, ParticleTypes.EXPLOSION_EMITTER, v, 1, 0);
        }
        int strikes = 0;
        for (LivingEntity t : targets(p, c, 50)) {
            LightningBolt l = strikes++ < 40 ? EntityType.LIGHTNING_BOLT.create(level) : null;
            if (l != null) {
                l.moveTo(t.position());
                l.setVisualOnly(true);
                level.addFreshEntity(l);
            }
            damage(p, t, 60F);
            t.setDeltaMovement(t.getDeltaMovement().add(0, 0.6, 0));
            t.hurtMarked = true;
        }
        for (ServerPlayer viewer : level.players())
            if (viewer.distanceToSqr(p) < 96 * 96) send(viewer, new FxPacket(2, 14, new int[0]));
        sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8F);
        sound(p, SoundEvents.GENERIC_EXPLODE, 0.6F);
    }

    // ตรึงเป้าหมายที่กำลังคุกเข่า
    @SubscribeEvent
    public static void kneel(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent e) {
        LivingEntity t = e.getEntity();
        if (t.level().isClientSide || KNEELING.isEmpty()) return;
        Integer until = KNEELING.get(t.getUUID());
        if (until == null) return;
        int now = t.getServer().getTickCount();
        if (now >= until || until - now > 100) { KNEELING.remove(t.getUUID()); return; }
        t.setDeltaMovement(0, Math.min(0, t.getDeltaMovement().y), 0);
        t.hurtMarked = true;
        if (t instanceof Mob mob) { mob.getNavigation().stop(); mob.setTarget(null); }
    }

    private static void send(ServerPlayer to, FxPacket packet) {
        CrimsonKing.NET.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> to), packet);
    }

    // ส่งพาร์ติเคิลแบบมองเห็นได้ไกลเกิน 32 บล็อก
    private static <T extends net.minecraft.core.particles.ParticleOptions> void show(
            ServerLevel l, T particle, Vec3 v, int count, double spread) {
        for (ServerPlayer viewer : l.players())
            l.sendParticles(viewer, particle, true, v.x, v.y, v.z, count, spread, spread, spread, 0);
    }

    // วงเวท: วงซ้อนสามชั้น + ดาวหกแฉกหมุน
    private static void circle(ServerLevel l, Vec3 c, double r, double spin) {
        Vec3 base = c.add(0, 0.15, 0);
        for (int a = 0; a < 360; a += 8) {
            double t = Math.toRadians(a);
            for (double k : new double[]{1, 0.9, 0.45})
                dust(l, RED, base.add(Math.cos(t) * r * k, 0, Math.sin(t) * r * k), 1, 0);
        }
        for (int i = 0; i < 6; i++) {
            double a = spin + i * Math.PI / 3, b = a + Math.PI * 2 / 3;
            Vec3 from = base.add(Math.cos(a) * r * 0.9, 0, Math.sin(a) * r * 0.9);
            Vec3 to = base.add(Math.cos(b) * r * 0.9, 0, Math.sin(b) * r * 0.9);
            for (int j = 0; j < 14; j++) dust(l, j % 3 == 0 ? WHITE : RED, from.lerp(to, j / 14.0), 1, 0);
        }
    }

    // ลูกพลังแกนดำ มีวงแหวนเอียงหมุนรอบ
    private static void orb(ServerLevel l, Vec3 c, double r, int age) {
        dust(l, BLACK, c, 30, r * 0.35);
        for (int ring = 0; ring < 3; ring++) {
            double tilt = ring * Math.PI / 3 + age * 0.06;
            for (int a = 0; a < 360; a += 15) {
                double t = Math.toRadians(a) + age * 0.2;
                double x = Math.cos(t) * r, z = Math.sin(t) * r;
                dust(l, ring == 0 ? WHITE : RED, c.add(x, z * Math.sin(tilt), z * Math.cos(tilt)), 1, 0);
            }
        }
    }

    // คมดาบเสี้ยวยักษ์กวาดรอบตัว
    private static void crescent(ServerLevel l, Vec3 c, double r, int age) {
        double start = age * 0.9;
        for (int i = 0; i <= 60; i++) {
            double t = start + i * 0.06, width = Math.sin(Math.PI * i / 60.0);
            for (int j = 0; j < 4; j++) {
                double k = r - j * width * 0.5;
                dust(l, j == 0 ? WHITE : RED, c.add(Math.cos(t) * k, Math.sin(i * 0.05) * 2, Math.sin(t) * k), 1, 0.05);
            }
        }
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
        show(l, d, v, count, spread);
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

package com.example.crimsonking;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid = CrimsonKing.ID, value = Dist.CLIENT)
public class ClientFx {
    private static final Map<Integer, Integer> KNEEL = new HashMap<>();
    private static final Set<Integer> PUSHED = new HashSet<>();
    private static ArmorStand camera;
    private static CameraType oldType;
    private static int age, length, shake;

    static void receive(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (p.type() == 0) {
            for (int id : p.ids()) KNEEL.put(id, p.ticks());
        } else if (p.type() == 1) {
            stop(mc);
            age = 0; length = p.ticks();
            oldType = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            camera = new ArmorStand(mc.level, mc.player.getX(), mc.player.getY(), mc.player.getZ());
            move(mc);
            move(mc); // ให้ตำแหน่งเก่า = ใหม่ กันภาพกระตุกเฟรมแรก
            mc.setCameraEntity(camera);
        } else shake = p.ticks();
    }

    private static void stop(Minecraft mc) {
        if (camera == null) return;
        camera = null;
        mc.options.setCameraType(oldType);
        if (mc.player != null) mc.setCameraEntity(mc.player);
    }

    // มุมกล้อง 3 ช็อต: ซูมหน้า -> หมุนรอบ -> ถอยมุมสูง
    private static void move(Minecraft mc) {
        Vec3 look = mc.player.position().add(0, 1.3, 0);
        double front = Math.toRadians(mc.player.getYRot() + 90);
        double angle, dist, height;
        if (age < 35) { angle = front; dist = 4.5 - age * 0.06; height = -0.4; }
        else if (age < 75) { angle = front + (age - 35) * 0.08; dist = 6; height = 1.2; }
        else { double t = Math.min(1, (age - 75) / 30.0); angle = front + 3.2; dist = 8 + t * 16; height = 3 + t * 12; }
        Vec3 want = look.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
        HitResult hit = mc.level.clip(new ClipContext(look, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS) want = look.add(hit.getLocation().subtract(look).scale(0.85));
        Vec3 d = look.subtract(want);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90F;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        camera.xo = camera.xOld = camera.getX();
        camera.yo = camera.yOld = camera.getY();
        camera.zo = camera.zOld = camera.getZ();
        camera.yRotO = camera.getYRot();
        camera.xRotO = camera.getXRot();
        camera.setPos(want.x, want.y - camera.getEyeHeight(), want.z);
        // กันมุมกล้องหมุนย้อนรอบตอนข้าม 180 องศา
        camera.setYRot(camera.yRotO + net.minecraft.util.Mth.wrapDegrees(yaw - camera.yRotO));
        camera.setXRot(pitch);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.player == null || mc.level == null) {
            if (camera != null) { camera = null; mc.options.setCameraType(oldType); }
            KNEEL.clear(); shake = 0;
            return;
        }
        KNEEL.replaceAll((k, v) -> v - 1);
        KNEEL.values().removeIf(v -> v <= 0);
        if (shake > 0) shake--;
        if (camera != null) {
            if (++age >= length || !mc.player.isAlive()) stop(mc);
            else move(mc);
        }
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        if (shake <= 0) return;
        double t = (Minecraft.getInstance().level.getGameTime() + e.getPartialTick()) * 2.7;
        float power = Math.min(shake, 20) * 0.12F;
        e.setRoll(e.getRoll() + (float) Math.sin(t) * power);
        e.setPitch(e.getPitch() + (float) Math.cos(t * 1.3) * power);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (camera != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void hud(RenderGuiOverlayEvent.Pre e) { if (camera != null) e.setCanceled(true); }

    // แถบดำแบบหนัง + แฟลชแดง + ชื่อท่า
    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post e) {
        GuiGraphics g = e.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        if (shake > 0) g.fill(0, 0, w, h, (Math.min(shake, 12) * 8) << 24 | 0x99001A);
        if (camera == null) return;
        int bar = Math.min(h / 8, age * 4);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        if (age > 20 && age < 75) {
            g.pose().pushPose();
            g.pose().translate(w / 2F, h * 0.7F, 0);
            g.pose().scale(3, 3, 1);
            g.drawCenteredString(mc.font, net.minecraft.network.chat.Component.translatable("skill.crimsonking.2"), 0, 0, 0xFF3048);
            g.pose().popPose();
        }
    }

    // ท่าคุกเข่า: ทรุดตัวลงและก้มไปข้างหน้า
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderLivingEvent.Pre<?, ?> e) {
        int id = e.getEntity().getId();
        if (!KNEEL.containsKey(id)) return;
        double yaw = Math.toRadians(e.getEntity().yBodyRot);
        e.getPoseStack().pushPose();
        e.getPoseStack().translate(0, -e.getEntity().getBbHeight() * 0.28, 0);
        e.getPoseStack().mulPose(com.mojang.math.Axis.of(
                new org.joml.Vector3f((float) Math.cos(yaw), 0, (float) Math.sin(yaw))).rotationDegrees(25));
        PUSHED.add(id);
    }

    @SubscribeEvent
    public static void post(RenderLivingEvent.Post<?, ?> e) {
        if (PUSHED.remove(e.getEntity().getId())) e.getPoseStack().popPose();
    }
}

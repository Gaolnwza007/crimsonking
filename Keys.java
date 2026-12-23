package com.example.crimsonking;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public class Keys {
    static final KeyMapping[] SKILLS = { key("z", GLFW.GLFW_KEY_Z), key("x", GLFW.GLFW_KEY_X), key("c", GLFW.GLFW_KEY_C) };

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.crimsonking." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, "key.categories.crimsonking");
    }

    @Mod.EventBusSubscriber(modid = CrimsonKing.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Register {
        @SubscribeEvent
        public static void onRegister(RegisterKeyMappingsEvent e) {
            for (KeyMapping k : SKILLS) e.register(k);
        }
    }

    @Mod.EventBusSubscriber(modid = CrimsonKing.ID, value = Dist.CLIENT)
    public static class Tick {
        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
            for (int i = 0; i < SKILLS.length; i++) {
                while (SKILLS[i].consumeClick()) {
                    if (Minecraft.getInstance().player.getMainHandItem().is(CrimsonKing.SWORD.get()))
                        CrimsonKing.NET.sendToServer(new SkillPacket(i));
                }
            }
        }
    }
}

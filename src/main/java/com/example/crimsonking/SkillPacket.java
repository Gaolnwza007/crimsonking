package com.example.crimsonking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public record SkillPacket(int skill) {
    public static void encode(SkillPacket p, FriendlyByteBuf b) { b.writeByte(p.skill); }
    public static SkillPacket decode(FriendlyByteBuf b) { return new SkillPacket(b.readByte()); }
    public static void handle(SkillPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) Skills.use(player, p.skill);
        });
        ctx.get().setPacketHandled(true);
    }
}

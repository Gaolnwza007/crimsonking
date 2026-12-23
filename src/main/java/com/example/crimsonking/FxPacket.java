package com.example.crimsonking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** type 0 = คุกเข่า, 1 = คัตซีน, 2 = จอสั่น/แฟลช */
public record FxPacket(int type, int ticks, int[] ids) {
    public static void encode(FxPacket p, FriendlyByteBuf b) {
        b.writeByte(p.type); b.writeVarInt(p.ticks); b.writeVarIntArray(p.ids);
    }
    public static FxPacket decode(FriendlyByteBuf b) {
        return new FxPacket(b.readByte(), b.readVarInt(), b.readVarIntArray());
    }
    public static void handle(FxPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFx.receive(p)));
        ctx.get().setPacketHandled(true);
    }
}

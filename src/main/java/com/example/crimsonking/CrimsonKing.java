package com.example.crimsonking;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod(CrimsonKing.ID)
public class CrimsonKing {
    public static final String ID = "crimsonking";
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    // ดาเมจรวม = 1 (ผู้เล่น) + 4 (Netherite) + 25 = 30
    public static final RegistryObject<Item> SWORD = ITEMS.register("king_blade",
            () -> new SwordItem(Tiers.NETHERITE, 25, -2.4F,
                    new Item.Properties().fireResistant().rarity(Rarity.EPIC)));

    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public CrimsonKing() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(SWORD);
        });
        NET.registerMessage(0, SkillPacket.class, SkillPacket::encode, SkillPacket::decode, SkillPacket::handle);
        NET.registerMessage(1, FxPacket.class, FxPacket::encode, FxPacket::decode, FxPacket::handle);
    }
}

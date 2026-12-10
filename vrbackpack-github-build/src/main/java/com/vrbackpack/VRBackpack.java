package com.vrbackpack;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod("vrbackpack")
public class VRBackpack {
    public static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(new ResourceLocation("vrbackpack", "main"), () -> "1", "1"::equals, "1"::equals);

    public VRBackpack() {
        NET.registerMessage(0, Pkt.class, Pkt::write, Pkt::new, Pkt::handle);
        MinecraftForge.EVENT_BUS.register(Pkt.class);
    }
}

package com.vrbackpack;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.vivecraft.api.client.VRClientAPI;
import org.vivecraft.api.data.VRBodyPart;
import org.vivecraft.api.data.VRPose;
import org.vivecraft.client.VivecraftVRMod;
import org.vivecraft.client_vr.ClientDataHolderVR;
import org.vivecraft.client_vr.provider.ControllerType;
import org.vivecraft.client_vr.provider.MCVR;
import org.vivecraft.client_vr.provider.openvr_lwjgl.VRInputAction;

@Mod.EventBusSubscriber(modid = "vrbackpack", value = Dist.CLIENT)
public class VRClient {
    static final boolean[] held = new boolean[2];
    static final boolean[] off = new boolean[2];
    static final boolean[] near = new boolean[2];
    static final Vec3[] last = new Vec3[2];
    static int lock = -1, prev;
    static boolean live, hooked;

    @SubscribeEvent
    public static void hud(RenderGuiOverlayEvent.Pre e) {
        if (e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id()) && VRClientAPI.instance().isVRActive()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            held[0] = held[1] = live = false;
            return;
        }
        VRClientAPI api = VRClientAPI.instance();
        VRPose pose = api.isVRActive() && mc.player != null && mc.screen == null ? api.getPostTickWorldPose() : null;
        live = pose != null;
        if (live) {
            ClientDataHolderVR.getInstance().vrSettings.vrTouchHotbar = false;
            hook();
        }
        boolean any = false;
        for (int h = 0; h < 2; h++) {
            Vec3 pos = last[h];
            boolean on = false, back = false;
            near[h] = false;
            if (live) {
                boolean main = (h == 0) != pose.isLeftHanded();
                pos = pose.getBodyPartData(main ? VRBodyPart.MAIN_HAND : VRBodyPart.OFF_HAND).getPos();
                on = trig(h) && grip(h);
                back = behind(pose, pos);
                near[h] = back || !mc.level.getEntitiesOfClass(ItemEntity.class, new AABB(pos, pos).inflate(0.5)).isEmpty();
                off[h] = !main;
            }
            Vec3 vel = last[h] == null || pos == null ? Vec3.ZERO : pos.subtract(last[h]);
            if (vel.length() > 1.5) vel = vel.scale(1.5 / vel.length());
            if (on && !held[h]) {
                mc.options.keyAttack.setDown(false);
                mc.options.keyUse.setDown(false);
                if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
            }
            if (on) send(held[h] ? 1 : 0, h, back, pos, vel);
            else if (held[h]) send(2, h, back, pos, vel);
            held[h] = on;
            last[h] = pos;
            any |= on;
        }
        if (mc.player == null) return;
        if (any) {
            if (lock < 0) lock = prev;
            mc.player.getInventory().selected = lock;
        } else {
            lock = -1;
            prev = mc.player.getInventory().selected;
        }
    }

    static void hook() {
        MCVR vr = MCVR.get();
        if (hooked || vr == null) return;
        hooked = true;
        for (VRInputAction a : vr.getInputActions()) {
            a.registerListener(new VRInputAction.KeyListener() {
                public boolean onPressed(ControllerType c) {
                    return blocked((c != null ? c : a.getCurrentHand()).ordinal());
                }

                public boolean onUnpressed(ControllerType c) {
                    return false;
                }

                public int getPriority() {
                    return 1000;
                }
            });
        }
    }

    static boolean blocked(int h) {
        return live && (held[h] || (trig(h) && grip(h)) || ((trig(h) || grip(h)) && near[h]));
    }

    static boolean trig(int h) {
        return down(Minecraft.getInstance().options.keyAttack, h) || down(VivecraftVRMod.INSTANCE.keyTeleport, h);
    }

    static boolean grip(int h) {
        return down(VivecraftVRMod.INSTANCE.keyHotbarPrev, h) || down(VivecraftVRMod.INSTANCE.keyHotbarNext, h);
    }

    static void send(int op, int h, boolean back, Vec3 pos, Vec3 vel) {
        VRBackpack.NET.sendToServer(new Pkt((byte) op, off[h], back, pos, vel));
    }

    static boolean down(KeyMapping k, int h) {
        MCVR vr = MCVR.get();
        VRInputAction a = vr == null ? null : vr.getInputAction(k);
        return a != null && a.digitalData[h].state;
    }

    static boolean behind(VRPose pose, Vec3 hand) {
        Vec3 hp = pose.getHead().getPos();
        Vec3 hd = pose.getHead().getDir();
        Vec3 r = hand.subtract(hp);
        return r.dot(new Vec3(hd.x, 0, hd.z).normalize()) < -0.1 && r.y < 0.05 && r.y > -0.7 && r.horizontalDistance() < 0.8;
    }
}

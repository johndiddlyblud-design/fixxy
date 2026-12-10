package com.vrbackpack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkEvent;

public class Pkt {
    static final Map<UUID, ItemEntity> HELD = new HashMap<>();
    static final String KEY = "vrbackpack";
    final byte op;
    final boolean off, back;
    final Vec3 pos, vel;

    Pkt(byte op, boolean off, boolean back, Vec3 pos, Vec3 vel) {
        this.op = op;
        this.off = off;
        this.back = back;
        this.pos = pos;
        this.vel = vel;
    }

    Pkt(FriendlyByteBuf b) {
        this(b.readByte(), b.readBoolean(), b.readBoolean(), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()));
    }

    void write(FriendlyByteBuf b) {
        b.writeByte(op);
        b.writeBoolean(off);
        b.writeBoolean(back);
        b.writeDouble(pos.x);
        b.writeDouble(pos.y);
        b.writeDouble(pos.z);
        b.writeDouble(vel.x);
        b.writeDouble(vel.y);
        b.writeDouble(vel.z);
    }

    void handle(Supplier<NetworkEvent.Context> c) {
        NetworkEvent.Context ctx = c.get();
        ctx.enqueueWork(() -> {
            ServerPlayer p = ctx.getSender();
            if (p != null && p.distanceToSqr(pos) < 100) run(p);
        });
        ctx.setPacketHandled(true);
    }

    void run(ServerPlayer p) {
        ItemEntity e = HELD.get(p.getUUID());
        if (e != null && !e.isAlive()) {
            HELD.remove(p.getUUID());
            e = null;
        }
        if (op == 0 && e == null) start(p);
        else if (op == 1 && e != null) {
            e.setPos(pos);
            e.setDeltaMovement(Vec3.ZERO);
            e.hasImpulse = true;
        } else if (op == 2 && e != null) {
            HELD.remove(p.getUUID());
            release(p, e);
        }
    }

    void start(ServerPlayer p) {
        List<ItemEntity> near = p.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos, pos).inflate(0.5), i -> i.isAlive() && !HELD.containsValue(i));
        ItemEntity e = near.stream().min((a, b) -> Double.compare(a.distanceToSqr(pos), b.distanceToSqr(pos))).orElse(null);
        if (e == null) {
            InteractionHand h = off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack s = p.getItemInHand(h);
            if (!s.isEmpty()) p.setItemInHand(h, ItemStack.EMPTY);
            else if (back) s = take(p);
            if (s.isEmpty()) return;
            e = new ItemEntity(p.serverLevel(), pos.x, pos.y, pos.z, s);
            p.serverLevel().addFreshEntity(e);
        }
        e.setNoGravity(true);
        e.setPickUpDelay(32767);
        e.setDeltaMovement(Vec3.ZERO);
        HELD.put(p.getUUID(), e);
    }

    void release(ServerPlayer p, ItemEntity e) {
        if (back) {
            ItemStack s = e.getItem().copy();
            e.discard();
            store(p, s);
            return;
        }
        e.setNoGravity(false);
        e.setPickUpDelay(20);
        e.setDeltaMovement(vel.length() > 1.5 ? vel.scale(1.5 / vel.length()) : vel);
        e.hasImpulse = true;
        e.hurtMarked = true;
    }

    static void store(ServerPlayer p, ItemStack s) {
        ItemStack b = load(p);
        if (b.isEmpty()) {
            b = s;
            s = ItemStack.EMPTY;
        } else if (ItemStack.isSameItemSameTags(b, s)) {
            int n = Math.min(s.getCount(), b.getMaxStackSize() - b.getCount());
            b.grow(n);
            s.shrink(n);
        }
        save(p, b);
        p.displayClientMessage(Component.literal("Backpack: " + b.getCount() + "x ").append(b.getHoverName()), true);
        if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false);
    }

    static ItemStack load(ServerPlayer p) {
        return ItemStack.of(p.getPersistentData().getCompound(KEY));
    }

    static void save(ServerPlayer p, ItemStack s) {
        p.getPersistentData().put(KEY, s.save(new CompoundTag()));
    }

    static ItemStack take(ServerPlayer p) {
        ItemStack s = load(p);
        save(p, ItemStack.EMPTY);
        return s;
    }

    @SubscribeEvent
    public static void out(PlayerEvent.PlayerLoggedOutEvent e) {
        ItemEntity i = HELD.remove(e.getEntity().getUUID());
        if (i != null) {
            i.setNoGravity(false);
            i.setPickUpDelay(0);
        }
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone e) {
        e.getEntity().getPersistentData().put(KEY, e.getOriginal().getPersistentData().getCompound(KEY));
    }

    @SubscribeEvent
    public static void pick(EntityItemPickupEvent e) {
        e.setCanceled(true);
    }
}

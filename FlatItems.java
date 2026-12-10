package com.vrbackpack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "vrbackpack", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class FlatItems extends EntityRenderer<ItemEntity> {
    final ItemRenderer ir;

    FlatItems(EntityRendererProvider.Context c) {
        super(c);
        ir = c.getItemRenderer();
    }

    @SubscribeEvent
    public static void reg(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(EntityType.ITEM, FlatItems::new);
    }

    @Override
    public ResourceLocation getTextureLocation(ItemEntity e) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(ItemEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
        ItemStack s = e.getItem();
        BakedModel m = ir.getModel(s, e.level(), null, e.getId());
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.getYRot()));
        if (m.isGui3d()) {
            ps.translate(0, 0.15, 0);
            ps.scale(0.3f, 0.3f, 0.3f);
        } else {
            ps.translate(0, 0.02, 0);
            ps.mulPose(Axis.XP.rotationDegrees(-90));
            ps.scale(0.45f, 0.45f, 0.45f);
        }
        ir.render(s, ItemDisplayContext.NONE, false, ps, b, light, OverlayTexture.NO_OVERLAY, m);
        ps.popPose();
    }
}

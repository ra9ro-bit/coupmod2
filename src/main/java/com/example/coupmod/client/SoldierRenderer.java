package com.example.coupmod.client;

import com.example.coupmod.CoupMod;
import com.example.coupmod.SoldierEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SoldierRenderer extends HumanoidMobRenderer<SoldierEntity, HumanoidModel<SoldierEntity>> {
    public SoldierRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<SoldierEntity>(ctx.bakeLayer(ModelLayers.PLAYER)) {
            @Override
            public void prepareMobModel(SoldierEntity e, float swing, float amount, float partial) {
                rightArmPose = e.isAggressive() ? HumanoidModel.ArmPose.BOW_AND_ARROW : HumanoidModel.ArmPose.ITEM;
                super.prepareMobModel(e, swing, amount, partial);
            }
        }, 0.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(SoldierEntity e) {
        return new ResourceLocation(CoupMod.MODID, "textures/entity/soldier_" + e.side() + ".png");
    }
}

package com.example.coupmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class BorderPostItem extends Item {
    public BorderPostItem() { super(new Item.Properties().stacksTo(1)); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getPlayer() instanceof ServerPlayer p) {
            BlockPos pos = ctx.getClickedPos();
            if (!ctx.getLevel().getBlockState(pos).canBeReplaced()) pos = pos.relative(ctx.getClickedFace());
            if (p.isShiftKeyDown()) Borders.undo(p);
            else Borders.add(p, pos);
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && p.isShiftKeyDown()) Borders.undo(p);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}

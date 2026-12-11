package net.ixdarklord.ultimine_addition.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.ftb.mods.ftbultimine.FTBUltimine;
import dev.ftb.mods.ftbultimine.FTBUltiminePlayerData;
import dev.ftb.mods.ftbultimine.api.shape.Shape;
import dev.ftb.mods.ftbultimine.api.shape.ShapeContext;
import dev.ftb.mods.ftbultimine.rightclick.RightClickDispatcher;
import net.ixdarklord.ultimine_addition.common.progression.CardPerk;
import net.ixdarklord.ultimine_addition.common.progression.JuicePause;
import net.ixdarklord.ultimine_addition.common.progression.ToolAffinity;
import net.ixdarklord.ultimine_addition.common.progression.UltimineStats;
import net.ixdarklord.ultimine_addition.common.undo.UltimineInProgress;
import net.ixdarklord.ultimine_addition.common.undo.UltimineUndo;
import net.ixdarklord.ultimine_addition.config.UAServerConfig;
import net.ixdarklord.ultimine_addition.core.FTBUltimineIntegration;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

@Mixin(value = FTBUltimine.class)
public abstract class FTBUltimineMixin {
    @Redirect(method = "blockBroken", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbultimine/config/FTBUltimineServerConfig;getMaxBlocks(Lnet/minecraft/server/level/ServerPlayer;)I"))
    private int UA$Redirect$blockBroken(ServerPlayer player) {
        return FTBUltimineIntegration.getMaxBlocks(player);
    }

    @Redirect(method = "blockRightClick", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbultimine/config/FTBUltimineServerConfig;getMaxBlocks(Lnet/minecraft/server/level/ServerPlayer;)I"))
    private int UA$Redirect$blockRightClick(ServerPlayer player) {
        return FTBUltimineIntegration.getMaxBlocks(player);
    }

    @Redirect(method = "playerTick", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbultimine/FTBUltiminePlayerData;checkBlocks(Lnet/minecraft/server/level/ServerPlayer;ZLjava/util/function/IntSupplier;)V"))
    private void UA$Redirect$playerTick(FTBUltiminePlayerData data, ServerPlayer player, boolean sendUpdate, IntSupplier maxBlocks) {
        data.checkBlocks(player, sendUpdate, () -> FTBUltimineIntegration.getMaxBlocks(player));
    }

    @Inject(method = "blockBroken", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbultimine/FTBUltimine;breakBlocksInShape(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/phys/BlockHitResult;Ldev/ftb/mods/ftbultimine/FTBUltiminePlayerData;)V"))
    private void UA$undoBegin(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) ServerPlayer player, @Local(argsOnly = true) BlockPos origPos,
                              @Share("undoRan") LocalBooleanRef ran) {
        ran.set(true);
        UltimineInProgress.begin(player);
        UltimineUndo.begin(player, origPos);
    }

    @WrapOperation(method = "breakBlocksInShape", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;causeFoodExhaustion(F)V"))
    private static void UA$perkHunger(ServerPlayer player, float exhaustion, Operation<Void> original) {
        float factor = CardPerk.hungerFactor(player);
        if (factor > 0.0F) original.call(player, exhaustion * factor);
    }

    @WrapOperation(method = "breakBlocksInShape", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbultimine/FTBUltimine;tryBreakOneBlock(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/ftb/mods/ftbultimine/api/shape/Shape;Lnet/minecraft/world/phys/BlockHitResult;)Z"))
    private static boolean UA$undoRecordBlock(ServerPlayer player, BlockPos pos, BlockState state, Shape shape, BlockHitResult hit, Operation<Boolean> original) {
        BlockState before = player.level().getBlockState(pos);
        List<ItemStack> contents = new ArrayList<>();
        if (player.level().getBlockEntity(pos) instanceof Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                if (!container.getItem(i).isEmpty()) contents.add(container.getItem(i).copy());
            }
        }
        List<ItemStack> collected = UltimineInProgress.collected;
        int collectedBefore = collected.size();
        BlockState[] neighbours = UltimineUndo.neighbours(player.serverLevel(), pos);
        boolean result = original.call(player, pos, state, shape, hit);
        if (result) UltimineInProgress.broken++;
        List<ItemStack> blockDrops = collected.size() > collectedBefore ? List.copyOf(collected.subList(collectedBefore, collected.size())) : List.of();
        UltimineUndo.recordBlock(player, pos, before, neighbours, contents, blockDrops);
        return result;
    }

    @WrapOperation(method = "blockRightClick", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbultimine/rightclick/RightClickDispatcher;dispatchRightClick(Ldev/ftb/mods/ftbultimine/api/shape/ShapeContext;Lnet/minecraft/world/InteractionHand;Ldev/ftb/mods/ftbultimine/FTBUltiminePlayerData;)I"))
    private int UA$undoRecordRightClick(RightClickDispatcher dispatcher, ShapeContext context,
                                        InteractionHand hand, FTBUltiminePlayerData data, Operation<Integer> original) {
        ServerPlayer player = context.player();
        List<BlockPos> positions = data.cachedPositions() == null ? List.of() : List.copyOf(data.cachedPositions());
        List<BlockState> before = positions.stream().map(pos -> player.level().getBlockState(pos)).toList();
        int result = original.call(dispatcher, context, hand, data);
        if (result > 0) {
            JuicePause.onUltimine(player);
            List<BlockState> after = positions.stream().map(pos -> player.level().getBlockState(pos)).toList();
            UltimineUndo.recordRevert(player, context.origPos(), positions, before, after);
        }
        return result;
    }

    @Inject(method = "blockBroken", at = @At("RETURN"))
    private void UA$undoFinish(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) ServerPlayer player, @Share("undoRan") LocalBooleanRef ran) {
        UltimineUndo.finish(player, ran.get());
        if (ran.get() && UltimineInProgress.player == player) {
            int broken = UltimineInProgress.broken;
            UltimineStats.onUltimine(player, broken);
            JuicePause.onUltimine(player);
            ToolAffinity.add(player.getMainHandItem(), broken);
            if (broken >= 8 && UAServerConfig.ULTIMINE_SOUND.get()) {
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.PLAYERS, 0.5F, 0.8F + Math.min(broken, 64) / 64.0F * 0.8F);
            }
            boolean frenzy = CardPerk.FRENZY.has(player);
            if (broken > 1 && (frenzy || CardPerk.VIGOR.has(player))) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, CardPerk.VIGOR_TICKS, frenzy ? 1 : 0, true, false, true));
            }
            if (broken >= CardPerk.INSIGHT_BLOCKS && CardPerk.INSIGHT.has(player)) player.giveExperiencePoints(broken / CardPerk.INSIGHT_BLOCKS);
            ItemStack tool = UltimineInProgress.tool;
            int toolDamage = UltimineInProgress.toolDamage;
            if (!tool.isEmpty() && tool == player.getMainHandItem() && tool.getDamageValue() > toolDamage && CardPerk.THRIFTY.has(player)) {
                tool.setDamageValue(tool.getDamageValue() - (int) ((tool.getDamageValue() - toolDamage) * CardPerk.THRIFTY_FACTOR));
            }
            UltimineInProgress.clear();
        }
    }
}

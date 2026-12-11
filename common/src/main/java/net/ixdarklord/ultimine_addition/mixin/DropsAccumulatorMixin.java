package net.ixdarklord.ultimine_addition.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ftb.mods.ftblibrary.util.Lazy;
import dev.ftb.mods.ftbultimine.api.util.ItemCollector;
import net.ixdarklord.ultimine_addition.common.progression.CardPerk;
import net.ixdarklord.ultimine_addition.common.undo.UltimineInProgress;
import net.ixdarklord.ultimine_addition.common.undo.UltimineUndo;
import net.ixdarklord.ultimine_addition.config.UAServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Mixin(targets = "dev.ftb.mods.ftbultimine.FTBUltimine$DropsAccumulator")
public abstract class DropsAccumulatorMixin {
    @Shadow(remap = false) @Final private Lazy<ItemCollector> tempBlockDropsList;

    @Inject(method = "start", at = @At("TAIL"), remap = false)
    private void UA$start(CallbackInfo ci) {
        UltimineInProgress.collector = this.tempBlockDropsList.get();
    }

    @WrapOperation(method = "finish", at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbultimine/api/util/ItemCollector;drop(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V", remap = true), remap = false)
    private void UA$undoRecordDrops(ItemCollector collector, Level level, BlockPos pos, Operation<Void> original) {
        List<ItemStack> drops = List.copyOf(UltimineInProgress.collected);
        AABB area = new AABB(pos).inflate(1.5);
        Set<ItemEntity> before = new HashSet<>(level.getEntitiesOfClass(ItemEntity.class, area));
        original.call(collector, level, pos);
        List<ItemEntity> spawned = level.getEntitiesOfClass(ItemEntity.class, area, entity -> !before.contains(entity));
        UltimineUndo.recordDrops(drops, spawned);
        ServerPlayer player = UltimineInProgress.player;
        if (player != null && !player.isSpectator() && (UAServerConfig.DROPS_TO_INVENTORY.get() || CardPerk.MAGNET.has(player))) {
            for (ItemEntity entity : spawned) {
                if (!entity.isAlive()) continue;
                entity.setNoPickUpDelay();
                entity.playerTouch(player);
            }
        }
    }
}

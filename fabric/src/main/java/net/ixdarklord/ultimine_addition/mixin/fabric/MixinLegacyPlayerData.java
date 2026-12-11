package net.ixdarklord.ultimine_addition.mixin.fabric;

import net.ixdarklord.ultimine_addition.common.data.player.PlayerAbilityData;
import net.ixdarklord.ultimine_addition.core.Registration;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class MixinLegacyPlayerData {
    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void readLegacyUltimineData(ValueInput input, CallbackInfo ci) {
        input.read(PlayerAbilityData.DATA_ID.toString(), PlayerAbilityData.CODEC)
                .ifPresent(data -> Registration.PLAYER_ABILITY.set((Player) (Object) this, data));
    }
}

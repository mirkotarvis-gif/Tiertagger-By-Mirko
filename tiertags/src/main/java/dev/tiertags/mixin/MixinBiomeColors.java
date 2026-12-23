package dev.tiertags.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tiertags.config.TierTagsConfig;
import net.minecraft.client.renderer.BiomeColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Water color setting: the blended water color the game uses to draw water blocks. */
@Mixin(BiomeColors.class)
public abstract class MixinBiomeColors {
    @ModifyReturnValue(method = "getAverageWaterColor", at = @At("RETURN"), require = 0)
    private static int tiertags$waterColor(int original) {
        int override = TierTagsConfig.get().waterOverride();
        return override < 0 ? original : override;
    }
}

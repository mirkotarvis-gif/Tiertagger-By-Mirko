package dev.tiertags.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tiertags.config.TierTagsConfig;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Water color setting: replaces every biome's water color (vanilla and Sodium both read it here). */
@Mixin(Biome.class)
public abstract class MixinBiome {
    @ModifyReturnValue(method = "getWaterColor", at = @At("RETURN"), require = 0)
    private int tiertags$waterColor(int original) {
        int override = TierTagsConfig.get().waterOverride();
        return override < 0 ? original : override;
    }
}

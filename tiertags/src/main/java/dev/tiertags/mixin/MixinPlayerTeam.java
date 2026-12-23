package dev.tiertags.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tiertags.nick.NickManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerTeam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every player name with its team prefix/suffix goes through here: nametags, the tab list and
 * the scoreboard sidebar lines. Swapping nicks here covers all of them.
 */
@Mixin(PlayerTeam.class)
public abstract class MixinPlayerTeam {
    @ModifyReturnValue(method = "formatNameForTeam", at = @At("RETURN"), require = 0)
    private static MutableComponent tiertags$nickTeamName(MutableComponent original) {
        Component named = NickManager.apply(original);
        if (named == original) return original;
        return named instanceof MutableComponent m ? m : named.copy();
    }
}

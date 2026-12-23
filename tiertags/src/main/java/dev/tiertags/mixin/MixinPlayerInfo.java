package dev.tiertags.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.tiertags.config.TierTagsConfig;
import dev.tiertags.nick.NickManager;
import dev.tiertags.nick.NickSkins;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nicked players get the nick's skin: on their body, held/worn heads and tab list faces. */
@Mixin(PlayerInfo.class)
public abstract class MixinPlayerInfo {
    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"), require = 0)
    private PlayerSkin tiertags$nickSkin(PlayerSkin original) {
        if (!TierTagsConfig.get().nickSkins) return original;
        String nick = NickManager.nickFor(((PlayerInfo) (Object) this).getProfile().name());
        if (nick == null) return original;
        PlayerSkin skin = NickSkins.skinFor(nick);
        return skin == null ? original : skin;
    }
}

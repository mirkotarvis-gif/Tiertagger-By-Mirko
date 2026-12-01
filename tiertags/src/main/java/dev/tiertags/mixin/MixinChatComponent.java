package dev.tiertags.mixin;

import dev.tiertags.config.TierTagsConfig;
import dev.tiertags.nick.NickManager;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps nicked names in every chat message before it's shown. */
@Mixin(ChatComponent.class)
public abstract class MixinChatComponent {
    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private Component tiertags$nickChat(Component message) {
        if (!TierTagsConfig.get().nickChat) return message;
        return NickManager.apply(message);
    }
}

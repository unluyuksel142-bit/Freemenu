package de.freemenu.mixin;

import de.freemenu.ContentManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class PlayerSkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void freemenu$override(CallbackInfoReturnable<SkinTextures> cir) {
        if ((Object) this != MinecraftClient.getInstance().player) return;
        if (ContentManager.skin == null && ContentManager.cape == null) return;
        SkinTextures o = cir.getReturnValue();
        AssetInfo.TextureAsset body = ContentManager.skin != null
                ? new AssetInfo.TextureAssetInfo(ContentManager.skin, ContentManager.skin) : o.body();
        AssetInfo.TextureAsset cape = ContentManager.cape != null
                ? new AssetInfo.TextureAssetInfo(ContentManager.cape, ContentManager.cape) : o.cape();
        AssetInfo.TextureAsset elytra = ContentManager.cape != null
                ? new AssetInfo.TextureAssetInfo(ContentManager.cape, ContentManager.cape) : o.elytra();
        PlayerSkinType model = ContentManager.skin != null
                ? (ContentManager.slim ? PlayerSkinType.SLIM : PlayerSkinType.WIDE) : o.model();
        cir.setReturnValue(new SkinTextures(body, cape, elytra, model, o.secure()));
    }
}

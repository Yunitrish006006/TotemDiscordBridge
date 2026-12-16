package dev.totem.discord.gametest.mixin;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.impl.client.gametest.context.ClientGameTestContextImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Refresh Fabric 6.0.26's initial snapshot after all 26.4 key mappings are registered. */
@Mixin(value = ClientGameTestContextImpl.class, remap = false)
public abstract class GameTestOptionsSnapshotMixin {
    @Unique private static boolean totemDiscordBridge$initialSnapshotRefreshed;

    @Inject(method = "restoreDefaultGameOptions", at = @At("HEAD"), remap = false)
    private void totemDiscordBridge$refreshInitialOptions(CallbackInfo callback) {
        if (totemDiscordBridge$initialSnapshotRefreshed) return;
        ((ClientGameTestContext) this).runOnClient(client -> ClientGameTestContextImpl.initGameOptions(client.options));
        totemDiscordBridge$initialSnapshotRefreshed = true;
    }
}

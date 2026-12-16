package dev.totem.discord.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

final class PayloadPermissionChecks {
    private PayloadPermissionChecks() {
    }

    static boolean canManageServerConfiguration(ServerPlayer player) {
        var server = player.level().getServer();
        if (server == null) {
            return false;
        }

        if (server.isSingleplayer()) {
            var owner = server.getSingleplayerProfile();
            if (owner != null && owner.id().equals(player.getGameProfile().id())) {
                return true;
            }
        }

        return player.createCommandSourceStack().permissions().hasPermission(Permissions.COMMANDS_ADMIN);
    }
}



package dev.totem.discord.network;

import dev.totem.discord.transport.DiscordTransportService;
import dev.totem.discord.bootstrap.TotemDiscordBridgeBootstrap;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.level.GameType;

public final class DiscordPermissionGameTest {
    @GameTest(maxTicks = 40)
    public void onlyAdministratorsCanManageConfiguration(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var players = helper.getLevel().getServer().getPlayerList();
        var identity = new NameAndId(player.getGameProfile());
        var ops = players.getOps();
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        TotemDiscordBridgeBootstrap.registerCommands(dispatcher);
        var manage = dispatcher.getRoot().getChild("discordbridge");
        var link = dispatcher.getRoot().getChild("discordlink");
        require(helper, manage != null && link != null, "Discord commands were not registered");
        try {
            require(helper, !DiscordTransportService.isEnabled(), "GameTest requires a disabled relay");
            ops.remove(identity);
            player.setGameMode(GameType.CREATIVE);
            require(helper, !PayloadPermissionChecks.canManageServerConfiguration(player),
                    "Creative non-operator can manage Discord configuration");
            require(helper, !manage.canUse(player.createCommandSourceStack()), "Creative non-operator can use admin command");
            require(helper, link.canUse(player.createCommandSourceStack()), "Player cannot use account-link command");
            require(helper, !link.canUse(helper.getLevel().getServer().createCommandSourceStack()),
                    "Console can use player-only account-link command");
            assertDeniedHandlers(helper, player);

            ops.add(new ServerOpListEntry(identity, LevelBasedPermissionSet.MODERATOR, false));
            require(helper, !PayloadPermissionChecks.canManageServerConfiguration(player),
                    "Low-permission operator can manage Discord configuration");
            require(helper, !manage.canUse(player.createCommandSourceStack()), "Low-permission operator can use admin command");
            assertDeniedHandlers(helper, player);

            ops.add(new ServerOpListEntry(identity, LevelBasedPermissionSet.ADMIN, false));
            require(helper, PayloadPermissionChecks.canManageServerConfiguration(player),
                    "Administrator cannot manage Discord configuration");
            require(helper, manage.canUse(player.createCommandSourceStack()), "Administrator cannot use admin command");
        } finally {
            ops.remove(identity);
            player.discard();
        }
        helper.succeed();
    }

    private static void assertDeniedHandlers(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player) {
        boolean enabled = DiscordTransportService.isEnabled();
        String workerUrl = DiscordTransportService.getWorkerUrl();
        int channels = DiscordTransportService.getChannels().size();
        DiscordPayloadRegistration.handleConfigRequest(player);
        DiscordPayloadRegistration.handleConfigSave(player, true, "https://invalid.example", "test-secret");
        DiscordPayloadRegistration.handleChannelManagement(player, "add", "123456789012345678", "test-channel");
        require(helper, DiscordTransportService.isEnabled() == enabled
                        && DiscordTransportService.getWorkerUrl().equals(workerUrl)
                        && DiscordTransportService.getChannels().size() == channels,
                "Unauthorized payload handler changed Discord configuration");
    }

    private static void require(GameTestHelper helper, boolean condition, String message) {
        if (!condition) throw helper.assertionException(message);
    }
}

package dev.totem.discord.client;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

@SuppressWarnings("UnstableApiUsage")
public final class DiscordConfigVisualGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.getInput().resizeWindow(1280, 720);
        for (String language : new String[]{"en_us", "zh_tw"}) {
            var reload = new AtomicReference<CompletableFuture<Void>>();
            context.runOnClient(client -> {
                client.options.languageCode = language;
                client.getLanguageManager().setSelected(language);
                reload.set(client.reloadResourcePacks());
            });
            context.waitFor(client -> reload.get() != null && reload.get().isDone());
            reload.get().join();
            context.waitFor(client -> client.gui.overlay() == null);
            context.setScreen(DiscordConfigScreen::new);
            context.waitForScreen(DiscordConfigScreen.class);
            context.waitTicks(3);
            context.takeScreenshot("discord-config-" + language);
            for (int i = 0; i < 30; i++) {
                context.getInput().scroll(-1);
            }
            context.waitTicks(3);
            context.takeScreenshot("discord-config-scrolled-" + language);
            context.setScreen(() -> null);
        }
    }
}

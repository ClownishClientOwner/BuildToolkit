package dev.buildtoolkit;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Dedicated-server entrypoint for BuildToolkit.
 *
 * Server policy is authoritative: client settings never grant placement
 * permissions or bypass survival inventory and server protection rules.
 */
public final class BuildToolkit implements ModInitializer {
    private static final Path CONFIG_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("buildtoolkit-server.properties");

    private static volatile ServerConfig config = ServerConfig.defaults();

    @Override
    public void onInitialize() {
        loadConfig();

        ServerLifecycleEvents.SERVER_STARTED.register(server ->
                server.getLogger().info("[BuildToolkit] Server module ready. "
                        + "No-material building is " + (config.allowNoMaterial ? "allowed by policy" : "disabled")
                        + "; survival assistance is " + (config.allowSurvivalAssist ? "enabled" : "disabled") + "."));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("buildtoolkit")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("status").executes(context -> {
                            ServerConfig current = config;
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "BuildToolkit server policy: noMaterial=" + current.allowNoMaterial
                                            + ", survivalAssist=" + current.allowSurvivalAssist), false);
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(Commands.literal("reload").executes(context -> {
                            loadConfig();
                            context.getSource().sendSuccess(
                                    () -> Component.literal("BuildToolkit server config reloaded."), true);
                            return Command.SINGLE_SUCCESS;
                        }))));

        FabricLoader.getInstance().getModContainer("buildtoolkit").ifPresent(mod ->
                System.out.println("[BuildToolkit] Server/common module initialized."));
    }

    private static synchronized void loadConfig() {
        Properties properties = new Properties();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            if (Files.notExists(CONFIG_PATH)) {
                writeDefaults();
            }
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                properties.load(reader);
            }
            config = new ServerConfig(
                    Boolean.parseBoolean(properties.getProperty("allowNoMaterial", "false")),
                    Boolean.parseBoolean(properties.getProperty("allowSurvivalAssist", "true"))
            );
        } catch (IOException exception) {
            config = ServerConfig.defaults();
            System.err.println("[BuildToolkit] Could not load server config; using safe defaults: "
                    + exception.getMessage());
        }
    }

    private static void writeDefaults() throws IOException {
        Properties properties = new Properties();
        properties.setProperty("allowNoMaterial", "false");
        properties.setProperty("allowSurvivalAssist", "true");
        properties.setProperty("requireOperatorForBuildCommands", "true");
        try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
            properties.store(writer, "BuildToolkit server policy. Changes take effect after /buildtoolkit reload.");
        }
    }

    private record ServerConfig(boolean allowNoMaterial, boolean allowSurvivalAssist) {
        private static ServerConfig defaults() {
            return new ServerConfig(false, true);
        }
    }
}

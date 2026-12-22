package cc.npwymetica.cosmetic;

import cc.npwymetica.Npwymetica;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Shared external data directory for user-managed cosmetic files and settings. */
public final class ModDataPaths {
    private static final Path DATA_DIR = FabricLoader.getInstance().getGameDir().resolve("npwymetica");
    private static boolean migrated;

    private ModDataPaths() {}

    public static synchronized Path getDataDir() {
        if (!migrated) {
            migrateLegacyDirectory();
            migrated = true;
        }
        try {
            Files.createDirectories(DATA_DIR);
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Failed to create Npwymetica data directory", e);
        }
        return DATA_DIR;
    }

    private static void migrateLegacyDirectory() {
        Path legacy = FabricLoader.getInstance().getConfigDir().resolve("npwymetica");
        if (!Files.isDirectory(legacy) || legacy.normalize().equals(DATA_DIR.normalize())) return;
        try (var paths = Files.walk(legacy)) {
            paths.forEach(source -> {
                try {
                    Path relative = legacy.relativize(source);
                    Path target = DATA_DIR.resolve(relative);
                    if (Files.isDirectory(source)) {
                        Files.createDirectories(target);
                    } else if (!Files.exists(target)) {
                        Files.createDirectories(target.getParent());
                        Files.copy(source, target);
                    }
                } catch (IOException e) {
                    Npwymetica.LOGGER.warn("Could not migrate legacy data file {}", source, e);
                }
            });
            Npwymetica.LOGGER.info("Migrated Npwymetica data from {} to {}", legacy, DATA_DIR);
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Failed to migrate legacy Npwymetica data directory", e);
        }
    }
}

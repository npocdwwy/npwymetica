package cc.npwymetica.pack;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.RenderFlags;
import cc.npwymetica.cosmetic.Transform;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Profile packs + backup for equipped.json.
 */
public final class PackManager {
    private static PackManager INSTANCE;
    private final Path packsDir;
    private final Path configDir;
    private final Path dataFile;
    private final Path backupDir;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    private PackManager() {
        configDir = FabricLoader.getInstance().getConfigDir().resolve("npwymetica");
        packsDir = configDir.resolve("packs");
        dataFile = configDir.resolve("equipped.json");
        backupDir = configDir.resolve("backups");
        try {
            Files.createDirectories(packsDir);
            Files.createDirectories(backupDir);
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Failed to create pack/backup dirs", e);
        }
    }

    public static PackManager getInstance() {
        if (INSTANCE == null) INSTANCE = new PackManager();
        return INSTANCE;
    }

    public Path getPacksDir() { return packsDir; }
    public Path getBackupDir() { return backupDir; }

    // ----- Backup -----

    /** Copy equipped.json to a uniquely timestamped backup file. */
    public Path backupEquipped() {
        try {
            Files.createDirectories(backupDir);
            if (!Files.exists(dataFile)) {
                Npwymetica.LOGGER.info("No equipped.json to backup");
                return null;
            }
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
            Path dest = backupDir.resolve("equipped_" + stamp + ".json");
            Files.copy(dataFile, dest, StandardCopyOption.REPLACE_EXISTING);
            // Keep only last 20 backups
            try (var stream = Files.list(backupDir)) {
                List<Path> list = stream.filter(p -> p.getFileName().toString().startsWith("equipped_"))
                        .sorted().toList();
                if (list.size() > 20) {
                    for (int i = 0; i < list.size() - 20; i++) {
                        Files.deleteIfExists(list.get(i));
                    }
                }
            }
            Npwymetica.LOGGER.info("Backed up equipped.json -> {}", dest.getFileName());
            return dest;
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Backup failed", e);
            return null;
        }
    }

    public List<Path> listBackups() {
        List<Path> out = new ArrayList<>();
        try {
            if (!Files.isDirectory(backupDir)) return out;
            try (var stream = Files.list(backupDir)) {
                stream.filter(p -> p.getFileName().toString().endsWith(".json"))
                        .sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()))
                        .forEach(out::add);
            }
        } catch (IOException ignored) {}
        return out;
    }

    public boolean restoreBackup(Path backup) {
        try {
            if (backup == null) return false;
            Path candidate = backup.toAbsolutePath().normalize();
            if (!candidate.startsWith(backupDir.toAbsolutePath().normalize())
                    || !Files.isRegularFile(candidate)) return false;
            backupEquipped(); // snapshot current first
            Files.createDirectories(configDir);
            Files.copy(candidate, dataFile, StandardCopyOption.REPLACE_EXISTING);
            // Do not call reload(): it flushes the current in-memory state and would
            // immediately overwrite the backup we just restored.
            CosmeticManager.getInstance().reloadFromDisk();
            return true;
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Restore failed", e);
            return false;
        }
    }

    // ----- Profile packs -----

    public List<ProfilePack> listPacks() {
        List<ProfilePack> out = new ArrayList<>();
        try {
            if (!Files.isDirectory(packsDir)) return out;
            try (var stream = Files.list(packsDir)) {
                stream.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(p -> {
                    ProfilePack pack = loadPack(p);
                    if (pack != null) out.add(pack);
                });
            }
        } catch (IOException e) {
            Npwymetica.LOGGER.error("List packs failed", e);
        }
        return out;
    }

    public ProfilePack loadPack(Path path) {
        try (Reader r = Files.newBufferedReader(path)) {
            ProfilePack pack = gson.fromJson(r, ProfilePack.class);
            if (pack != null && pack.id == null) {
                pack.id = path.getFileName().toString().replace(".json", "");
            }
            return pack;
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Failed to load pack {}", path, e);
            return null;
        }
    }

    /** Snapshot current equipped state into a pack file. */
    public ProfilePack saveCurrentAsPack(String id, String name, String description) {
        CosmeticManager mgr = CosmeticManager.getInstance();
        String safeId = id == null ? "" : id.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
        if (safeId.isEmpty() || safeId.equals(".") || safeId.equals("..")) {
            throw new IllegalArgumentException("Pack ID must contain at least one letter or number");
        }
        ProfilePack pack = new ProfilePack();
        pack.id = safeId;
        pack.name = name != null ? name : safeId;
        pack.description = description != null ? description : "";
        for (EquippedCosmetic eq : mgr.getAllEquipped()) {
            ProfilePack.Entry e = new ProfilePack.Entry();
            e.cosmeticId = eq.cosmetic.id;
            e.transform = eq.transform.copy();
            e.animation = eq.selectedAnimation;
            e.flags = eq.flags != null ? eq.flags.copy() : new RenderFlags();
            pack.entries.put(e.cosmeticId, e);
        }
        try {
            Files.createDirectories(packsDir);
            Path out = packsDir.resolve(safeId + ".json").normalize();
            if (!out.startsWith(packsDir.normalize())) {
                throw new IllegalArgumentException("Invalid pack ID: " + id);
            }
            Files.writeString(out, gson.toJson(pack));
            Npwymetica.LOGGER.info("Saved pack {} ({} entries)", id, pack.entries.size());
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Save pack failed", e);
        }
        return pack;
    }

    /** Apply a pack: unequip all, equip pack entries with transforms. */
    public void applyPack(ProfilePack pack) {
        if (pack == null || pack.entries == null) return;
        CosmeticManager mgr = CosmeticManager.getInstance();
        // Unequip everything first
        for (EquippedCosmetic eq : new ArrayList<>(mgr.getAllEquipped())) {
            mgr.unequip(eq.cosmetic.id);
        }
        for (ProfilePack.Entry e : pack.entries.values()) {
            if (e == null || e.cosmeticId == null) continue;
            Cosmetic cos = mgr.getCosmetic(e.cosmeticId);
            if (cos == null) continue;
            mgr.equip(e.cosmeticId);
            if (e.transform != null) mgr.updateTransform(e.cosmeticId, e.transform);
            if (e.animation != null) mgr.setSelectedAnimation(e.cosmeticId, e.animation);
            if (e.flags != null) mgr.updateFlags(e.cosmeticId, e.flags);
        }
        mgr.flushSync(true);
    }

    /** Export pack as shareable folder note (models still need to be present). */
    public String packSummary(ProfilePack pack) {
        if (pack == null) return "Pack: (invalid)\n";
        StringBuilder sb = new StringBuilder();
        sb.append("Pack: ").append(pack.name).append(" (").append(pack.id).append(")\n");
        if (pack.description != null && !pack.description.isEmpty()) {
            sb.append(pack.description).append("\n");
        }
        sb.append("Cosmetics:\n");
        if (pack.entries != null) for (var e : pack.entries.values()) {
            if (e == null) continue;
            sb.append(" - ").append(e.cosmeticId);
            if (e.animation != null) sb.append(" [anim=").append(e.animation).append("]");
            sb.append("\n");
        }
        return sb.toString();
    }
}

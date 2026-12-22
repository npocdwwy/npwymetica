package cc.npwymetica.emote;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import cc.npwymetica.cosmetic.ModDataPaths;

/** Client-side active emotes, indexed by entity ID, plus an isolated GUI preview pose. */
public final class EmoteManager {
    private static final Map<Integer, ActiveEmote> ACTIVE = new ConcurrentHashMap<>();
    private static volatile ActiveEmote preview;
    private static volatile String titleScreenEmote = loadTitleScreenEmote();
    private EmoteManager() {}

    private static String loadTitleScreenEmote() {
        Path file = ModDataPaths.getDataDir().resolve("title-screen-emote.txt");
        try {
            if (Files.exists(file)) {
                String id = Files.readString(file).trim();
                if (EmoteLibrary.isValid(id)) return id;
            }
        } catch (IOException ignored) {
        }
        return "wave";
    }

    public static String getTitleScreenEmote() {
        return titleScreenEmote;
    }

    public static void setTitleScreenEmote(String emoteId) {
        if (!EmoteLibrary.isValid(emoteId)) return;
        titleScreenEmote = emoteId;
        Path file = ModDataPaths.getDataDir().resolve("title-screen-emote.txt");
        try {
            Files.writeString(file, emoteId);
        } catch (IOException ignored) {
        }
    }

    public static void play(int entityId, String emoteId) {
        if ("stop".equals(emoteId) || !EmoteLibrary.isValid(emoteId)) return;
        ACTIVE.put(entityId, new ActiveEmote(emoteId, System.currentTimeMillis()));
    }

    public static void stop(int entityId) {
        ACTIVE.remove(entityId);
    }

    public static void clear() {
        ACTIVE.clear();
        clearPreview();
    }

    public static ActiveEmote get(int entityId) {
        return ACTIVE.get(entityId);
    }

    /** Select a GUI-only animation. Re-selecting the same clip does not reset its clock. */
    public static void setPreview(String emoteId) {
        if (emoteId == null || !EmoteLibrary.isValid(emoteId)) {
            clearPreview();
            return;
        }
        ActiveEmote current = preview;
        if (current == null || !current.id().equals(emoteId)) {
            preview = new ActiveEmote(emoteId, System.currentTimeMillis());
        }
    }

    public static void clearPreview() {
        preview = null;
    }

    public static ActiveEmote getPreview() {
        return preview;
    }

    public record ActiveEmote(String id, long startedAtMs) {
        public float elapsedSeconds() {
            return Math.max(0, (System.currentTimeMillis() - startedAtMs) / 1000.0f);
        }
    }
}

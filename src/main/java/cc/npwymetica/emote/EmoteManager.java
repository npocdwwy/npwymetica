package cc.npwymetica.emote;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side active emotes, indexed by entity ID, plus an isolated GUI preview pose. */
public final class EmoteManager {
    private static final Map<Integer, ActiveEmote> ACTIVE = new ConcurrentHashMap<>();
    private static volatile ActiveEmote preview;
    private EmoteManager() {}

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

package cc.npwymetica.emote;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side active emotes, indexed by the Minecraft entity network ID. */
public final class EmoteManager {
    private static final Map<Integer, ActiveEmote> ACTIVE = new ConcurrentHashMap<>();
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
    }

    public static ActiveEmote get(int entityId) {
        return ACTIVE.get(entityId);
    }

    public record ActiveEmote(String id, long startedAtMs) {
        public float elapsedSeconds() {
            return Math.max(0, (System.currentTimeMillis() - startedAtMs) / 1000.0f);
        }
    }
}

package cc.npwymetica.pack;

import cc.npwymetica.cosmetic.RenderFlags;
import cc.npwymetica.cosmetic.Transform;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A named profile: which cosmetics are equipped + transforms + flags + animations.
 * Saved as JSON under config/npwymetica/packs/.
 */
public class ProfilePack {
    public String id;
    public String name;
    public String description = "";
    /** cosmeticId -> entry */
    public Map<String, Entry> entries = new LinkedHashMap<>();

    public static class Entry {
        public String cosmeticId;
        public Transform transform = new Transform();
        public String animation;
        public RenderFlags flags = new RenderFlags();
    }
}

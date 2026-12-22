package cc.npwymetica.cosmetic;

/**
 * Player-model attachment locations. Detailed cosmetic locations use the
 * nearest vanilla player-model bone; the model transform handles final fitting.
 */
public enum AttachPoint {
    HEAD,
    NECK,
    BODY,
    WAIST,
    BACK,
    LEFT_SHOULDER,
    RIGHT_SHOULDER,
    LEFT_ARM,
    RIGHT_ARM,
    LEFT_HAND,
    RIGHT_HAND,
    LEFT_LEG,
    RIGHT_LEG,
    LEFT_FOOT,
    RIGHT_FOOT,
    CAPE,
    ELYTRA;

    public static AttachPoint fromString(String value) {
        if (value == null || value.isBlank()) return HEAD;
        String normalized = value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "SHOULDER", "SHOULDER_LEFT" -> LEFT_SHOULDER;
            case "SHOULDER_RIGHT" -> RIGHT_SHOULDER;
            case "FOOT", "SHOES", "BOOT", "BOOTS" -> LEFT_FOOT;
            case "FOOT_RIGHT", "SHOES_RIGHT", "RIGHT_BOOT" -> RIGHT_FOOT;
            case "HAND" -> RIGHT_HAND;
            case "TORSO", "CHEST" -> BODY;
            case "SPINE" -> BACK;
            case "CUSTOM_CAPE", "CLOAK" -> CAPE;
            case "CUSTOM_ELYTRA", "ELYTRA_WINGS" -> ELYTRA;
            default -> {
                try {
                    yield AttachPoint.valueOf(normalized);
                } catch (IllegalArgumentException e) {
                    yield HEAD;
                }
            }
        };
    }
}

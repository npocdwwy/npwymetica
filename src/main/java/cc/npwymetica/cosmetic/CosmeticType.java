package cc.npwymetica.cosmetic;

/** User-facing cosmetic categories used by JSON and Blockbench metadata. */
public enum CosmeticType {
    HAT,
    HELMET,
    FACE,
    NECK,
    SHOULDER,
    BACK,
    WINGS,
    ELYTRA,
    CAPE,
    ANIMATED_CAPE,
    CHEST,
    SHIRT,
    WAIST,
    PANTS,
    SHOES,
    HAND,
    ACCESSORY,
    OTHER;

    public static CosmeticType fromString(String value) {
        if (value == null || value.isBlank()) return OTHER;
        String normalized = value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "BOOTS", "FOOTWEAR", "FOOT", "SNEAKERS" -> SHOES;
            case "SHOULDERS", "PAULDRON", "PAULDRONS" -> SHOULDER;
            case "WING" -> WINGS;
            case "HATS" -> HAT;
            case "MASK", "GLASSES", "EYEWEAR" -> FACE;
            case "BELT" -> WAIST;
            case "GLOVES", "BRACELET", "RING" -> HAND;
            case "BACKPACK", "BACKPACKS" -> BACK;
            case "CUSTOM_ELYTRA", "ELYTRA_WINGS" -> ELYTRA;
            case "CUSTOM_CAPE", "CLOAK" -> CAPE;
            case "CAPE_ANIMATED", "ANIMATED_CLOAK" -> ANIMATED_CAPE;
            default -> {
                try {
                    yield CosmeticType.valueOf(normalized);
                } catch (IllegalArgumentException e) {
                    yield OTHER;
                }
            }
        };
    }
}

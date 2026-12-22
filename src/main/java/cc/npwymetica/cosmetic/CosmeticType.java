package cc.npwymetica.cosmetic;

/**
 * User-facing cosmetic categories. These values are also used by model metadata
 * in JSON and the Blockbench "npwymetica" object.
 */
public enum CosmeticType {
    HAT,
    HELMET,
    FACE,
    NECK,
    SHOULDER,
    BACK,
    WINGS,
    CAPE,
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

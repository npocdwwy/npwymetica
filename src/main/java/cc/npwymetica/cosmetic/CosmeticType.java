package cc.npwymetica.cosmetic;

public enum CosmeticType {
    HAT,
    WINGS,
    BACK,
    ACCESSORY,
    OTHER;

    public static CosmeticType fromString(String value) {
        if (value == null) return OTHER;
        try {
            return CosmeticType.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return OTHER;
        }
    }
}

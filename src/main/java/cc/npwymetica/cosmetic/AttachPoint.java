package cc.npwymetica.cosmetic;

public enum AttachPoint {
    HEAD,
    BODY,
    LEFT_ARM,
    RIGHT_ARM,
    LEFT_LEG,
    RIGHT_LEG,
    CAPE;

    public static AttachPoint fromString(String value) {
        if (value == null) return HEAD;
        try {
            return AttachPoint.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return HEAD;
        }
    }
}

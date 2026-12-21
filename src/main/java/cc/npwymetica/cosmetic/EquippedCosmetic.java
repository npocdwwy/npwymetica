package cc.npwymetica.cosmetic;

public class EquippedCosmetic {
    public final Cosmetic cosmetic;
    public final Transform transform;
    /** Currently selected animation clip name (null = use cosmetic default). */
    public String selectedAnimation;
    /** Per-equip override of render flags (starts as copy of cosmetic defaults). */
    public RenderFlags flags;

    public EquippedCosmetic(Cosmetic cosmetic) {
        this.cosmetic = cosmetic;
        this.transform = cosmetic.defaultTransform.copy();
        this.selectedAnimation = cosmetic.defaultAnimation;
        this.flags = cosmetic.renderFlags != null ? cosmetic.renderFlags.copy() : new RenderFlags();
    }

    public EquippedCosmetic(Cosmetic cosmetic, Transform transform) {
        this.cosmetic = cosmetic;
        this.transform = transform.copy();
        this.selectedAnimation = cosmetic.defaultAnimation;
        this.flags = cosmetic.renderFlags != null ? cosmetic.renderFlags.copy() : new RenderFlags();
    }

    public EquippedCosmetic(Cosmetic cosmetic, Transform transform, String selectedAnimation) {
        this.cosmetic = cosmetic;
        this.transform = transform.copy();
        this.selectedAnimation = selectedAnimation != null ? selectedAnimation : cosmetic.defaultAnimation;
        this.flags = cosmetic.renderFlags != null ? cosmetic.renderFlags.copy() : new RenderFlags();
    }

    public EquippedCosmetic(Cosmetic cosmetic, Transform transform, String selectedAnimation, RenderFlags flags) {
        this.cosmetic = cosmetic;
        this.transform = transform.copy();
        this.selectedAnimation = selectedAnimation != null ? selectedAnimation : cosmetic.defaultAnimation;
        this.flags = flags != null ? flags.copy() : (cosmetic.renderFlags != null ? cosmetic.renderFlags.copy() : new RenderFlags());
    }

    public void cycleAnimation() {
        if (cosmetic.animations == null || cosmetic.animations.isEmpty()) {
            selectedAnimation = null;
            return;
        }
        if (selectedAnimation == null) {
            selectedAnimation = cosmetic.animations.get(0).name;
            return;
        }
        int idx = -1;
        for (int i = 0; i < cosmetic.animations.size(); i++) {
            if (selectedAnimation.equalsIgnoreCase(cosmetic.animations.get(i).name)) {
                idx = i;
                break;
            }
        }
        int next = (idx + 1) % cosmetic.animations.size();
        selectedAnimation = cosmetic.animations.get(next).name;
    }

    public String getAnimationLabel() {
        if (selectedAnimation == null || selectedAnimation.isEmpty()) {
            return cosmetic.defaultAnimation != null ? cosmetic.defaultAnimation : "(none)";
        }
        return selectedAnimation;
    }
}

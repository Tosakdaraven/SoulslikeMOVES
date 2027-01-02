package dev.souls.moves;

/** GERADO por anim.py (edite lá). Tempos em ticks (20 = 1 s). */
public enum Move {
    SWORD_1(14, 7, 6, 3, 7, 1.00F, 140, 3.4, 0.28, 3, 0.4, 0.0, false, new int[]{5}),
    SWORD_2(14, 7, 6, 3, 7, 1.05F, 140, 3.4, 0.28, 3, 0.4, 0.0, false, new int[]{5}),
    SWORD_3(16, 9, 7, 4, 8, 1.15F, 110, 3.4, 0.35, 4, 0.4, 0.0, false, new int[]{6}),
    SWORD_4(18, 11, 10, 4, 11, 1.25F, 360, 3.4, 0.3, 5, 0.6, 0.0, true, new int[]{7}),
    SWORD_5(23, 18, 13, 8, 13, 1.75F, 90, 3.8, 0.55, 6, 0.9, 0.0, false, new int[]{11}),
    SWORD_HEAVY(25, 15, 15, 11, 16, 2.00F, 110, 4.6, 0.85, 11, 1.0, 0.0, false, new int[]{11, 13, 15}),
    SWORD_LAUNCH(20, 13, 10, 5, 11, 1.50F, 100, 3.4, 0.25, 5, 0.15, 0.62, false, new int[]{7}),
    SWORD_RUN(19, 12, 10, 5, 11, 1.40F, 150, 3.8, 1.0, 2, 0.7, 0.0, false, new int[]{7}),
    SWORD_ROLL(16, 8, 7, 3, 9, 1.20F, 110, 3.4, 0.4, 3, 0.4, 0.25, false, new int[]{6}),
    AXE_1(20, 14, 12, 8, 12, 1.15F, 120, 3.4, 0.3, 8, 0.6, 0.0, false, new int[]{10}),
    AXE_2(20, 13, 11, 7, 12, 1.20F, 150, 3.4, 0.3, 7, 0.6, 0.0, false, new int[]{9}),
    AXE_3(22, 15, 13, 7, 13, 1.35F, 110, 3.4, 0.3, 8, 0.4, 0.4, false, new int[]{10}),
    AXE_4(28, 22, 17, 11, 16, 1.90F, 90, 3.9, 0.45, 11, 1.1, 0.0, false, new int[]{14}),
    AXE_HEAVY(36, 29, 27, 13, 27, 1.50F, 360, 3.9, 0.35, 15, 1.0, 0.0, true, new int[]{16, 24}),
    AXE_RUN(25, 20, 15, 9, 14, 1.80F, 120, 3.8, 0.85, 4, 1.1, 0.0, false, new int[]{12}),
    AXE_ROLL(19, 13, 11, 5, 11, 1.25F, 160, 3.4, 0.35, 5, 0.7, 0.0, false, new int[]{7}),
    SWORD_AIR(41, 40, 40, 3, 41, 1.60F, 360, 3.2, 0.0, 0, 0.8, 0.0, false, new int[]{}),
    SWORD_LAND(16, 11, 8, 0, 2, 1.60F, 360, 3.2, 0.0, 0, 0.8, 0.0, false, new int[]{1}),
    AXE_AIR(41, 40, 40, 3, 41, 2.00F, 360, 3.8, 0.0, 0, 1.1, 0.0, false, new int[]{}),
    AXE_LAND(16, 11, 8, 0, 2, 2.00F, 360, 3.8, 0.0, 0, 1.1, 0.0, false, new int[]{1}),
    ROLL(12, 8, 9, 0, 0, 0.00F, 130, 3.4, 0.0, 0, 0.4, 0.0, true, new int[]{}),
    BACKSTEP(11, 6, 7, 0, 0, 0.00F, 130, 3.4, 0.0, 0, 0.4, 0.0, false, new int[]{}),
    DUAL_SWORD_1(14, 7, 6, 3, 9, 1.10F, 150, 3.5, 0.32, 3, 0.45, 0.0, false, new int[]{6}),
    DUAL_SWORD_2(14, 7, 6, 3, 9, 1.15F, 150, 3.5, 0.32, 3, 0.45, 0.0, false, new int[]{6}),
    DUAL_SWORD_3(16, 9, 7, 4, 10, 1.30F, 120, 3.5, 0.38, 4, 0.5, 0.0, false, new int[]{8}),
    DUAL_SWORD_4(18, 11, 10, 4, 13, 1.40F, 360, 3.6, 0.3, 5, 0.65, 0.0, true, new int[]{9}),
    DUAL_SWORD_5(22, 16, 12, 6, 14, 1.90F, 110, 3.9, 0.6, 6, 0.95, 0.0, false, new int[]{10}),
    DUAL_AXE_1(24, 16, 14, 8, 15, 1.45F, 140, 3.6, 0.35, 9, 0.8, 0.0, false, new int[]{13}),
    DUAL_AXE_2(24, 16, 14, 8, 15, 1.50F, 150, 3.6, 0.35, 9, 0.8, 0.0, false, new int[]{13}),
    DUAL_AXE_3(28, 19, 16, 10, 18, 1.80F, 120, 3.7, 0.4, 11, 1.0, 0.4, false, new int[]{16}),
    DUAL_AXE_4(34, 26, 22, 12, 24, 2.40F, 360, 4.1, 0.5, 14, 1.3, 0.0, true, new int[]{18}),
    BOW_HEAVY(26, 18, 16, 12, 16, 1.00F, 60, 32.0, 0.0, 0, 0.4, 0.0, false, new int[]{15}),
    SPEAR_1(16, 10, 9, 5, 11, 1.05F, 80, 4.6, 0.5, 5, 0.55, 0.0, false, new int[]{8}),
    SPEAR_2(18, 12, 10, 6, 14, 1.15F, 120, 4.4, 0.4, 6, 0.6, 0.0, false, new int[]{9, 13}),
    SPEAR_3(24, 17, 14, 8, 19, 1.50F, 140, 4.2, 0.35, 10, 0.8, 0.0, false, new int[]{17}),
    SPEAR_4(24, 17, 14, 6, 21, 1.40F, 360, 4.4, 0.4, 8, 0.75, 0.0, true, new int[]{12, 20}),
    SPEAR_HEAVY(26, 19, 16, 10, 20, 2.10F, 70, 5.2, 0.9, 11, 1.1, 0.0, false, new int[]{16}),
    LONGSWORD_1(26, 19, 15, 9, 17, 1.65F, 150, 4.4, 0.45, 9, 0.85, 0.0, false, new int[]{15}),
    LONGSWORD_2(28, 21, 17, 10, 19, 1.75F, 210, 4.4, 0.4, 10, 0.9, 0.0, false, new int[]{17}),
    LONGSWORD_3(28, 21, 17, 11, 19, 1.85F, 140, 4.2, 0.4, 11, 0.95, 0.0, false, new int[]{17}),
    LONGSWORD_4(32, 24, 20, 8, 24, 2.00F, 360, 4.6, 0.35, 10, 1.0, 0.0, true, new int[]{16, 23}),
    LONGSWORD_HEAVY(36, 28, 24, 14, 26, 2.80F, 120, 4.6, 0.8, 14, 1.3, 0.0, false, new int[]{24}),
    KATANA_1(18, 11, 10, 6, 12, 1.00F, 140, 3.9, 0.4, 6, 0.4, 0.0, false, new int[]{9}),
    KATANA_2(18, 11, 10, 6, 12, 1.05F, 140, 3.9, 0.35, 6, 0.4, 0.0, false, new int[]{9}),
    KATANA_3(20, 13, 11, 7, 13, 1.15F, 190, 3.9, 0.45, 7, 0.55, 0.0, false, new int[]{10}),
    KATANA_4(28, 21, 20, 6, 21, 0.95F, 120, 4.2, 0.5, 6, 0.6, 0.0, false, new int[]{9, 19}),
    KATANA_HEAVY(34, 26, 22, 15, 21, 2.20F, 200, 4.8, 1.3, 15, 1.0, 0.0, false, new int[]{18});

    public final int length, chain, cancel, trailStart, trailEnd, arc, lungeAt;
    public final float damage;
    public final double reach, lunge, knockback, lift;
    public final boolean spin;
    public final int[] hits;

    Move(int length, int chain, int cancel, int trailStart, int trailEnd, float damage, int arc, double reach,
         double lunge, int lungeAt, double knockback, double lift, boolean spin, int[] hits) {
        this.length = length; this.chain = chain; this.cancel = cancel;
        this.trailStart = trailStart; this.trailEnd = trailEnd; this.damage = damage; this.arc = arc;
        this.reach = reach; this.lunge = lunge; this.lungeAt = lungeAt; this.knockback = knockback;
        this.lift = lift; this.spin = spin; this.hits = hits;
    }

    public boolean isDodge() { return this == ROLL || this == BACKSTEP; }
    public boolean isAir() { return this == SWORD_AIR || this == AXE_AIR; }
    public boolean isLand() { return this == SWORD_LAND || this == AXE_LAND; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}

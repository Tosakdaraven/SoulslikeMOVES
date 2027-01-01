package dev.souls.moves;

/** GERADO por anim.py (edite lá). Tempos em ticks (20 = 1 s). */
public enum Move {
    SWORD_1(17, 10, 9, 4, 9, 1.00F, 140, 3.4, 0.28, 4, 0.4, 0.0, false, new int[]{6}),
    SWORD_2(17, 10, 9, 4, 9, 1.05F, 140, 3.4, 0.28, 4, 0.4, 0.0, false, new int[]{6}),
    SWORD_3(19, 12, 10, 5, 10, 1.15F, 110, 3.4, 0.35, 5, 0.4, 0.0, false, new int[]{7}),
    SWORD_4(22, 15, 13, 5, 14, 1.25F, 360, 3.4, 0.3, 6, 0.6, 0.0, true, new int[]{9}),
    SWORD_5(28, 23, 17, 10, 16, 1.75F, 90, 3.8, 0.55, 7, 0.9, 0.0, false, new int[]{14}),
    SWORD_HEAVY(30, 19, 20, 13, 19, 2.00F, 45, 4.4, 0.85, 13, 1.0, 0.0, false, new int[]{16}),
    SWORD_LAUNCH(24, 17, 14, 6, 13, 1.50F, 100, 3.4, 0.25, 6, 0.15, 0.62, false, new int[]{9}),
    SWORD_RUN(23, 16, 14, 6, 13, 1.40F, 150, 3.8, 1.0, 3, 0.7, 0.0, false, new int[]{9}),
    SWORD_ROLL(19, 11, 10, 4, 11, 1.20F, 110, 3.4, 0.4, 4, 0.4, 0.25, false, new int[]{7}),
    AXE_1(25, 18, 16, 10, 15, 1.15F, 120, 3.4, 0.3, 10, 0.6, 0.0, false, new int[]{12}),
    AXE_2(25, 17, 15, 8, 15, 1.20F, 150, 3.4, 0.3, 9, 0.6, 0.0, false, new int[]{11}),
    AXE_3(27, 19, 17, 9, 16, 1.35F, 110, 3.4, 0.3, 10, 0.4, 0.4, false, new int[]{12}),
    AXE_4(34, 28, 22, 13, 19, 1.90F, 90, 3.9, 0.45, 13, 1.1, 0.0, false, new int[]{17}),
    AXE_HEAVY(44, 37, 34, 16, 33, 1.50F, 360, 3.9, 0.35, 18, 1.0, 0.0, true, new int[]{20, 29}),
    AXE_RUN(31, 26, 20, 11, 17, 1.80F, 120, 3.8, 0.85, 5, 1.1, 0.0, false, new int[]{15}),
    AXE_ROLL(23, 17, 15, 6, 13, 1.25F, 160, 3.4, 0.35, 6, 0.7, 0.0, false, new int[]{9}),
    SWORD_AIR(50, 50, 50, 4, 50, 1.60F, 360, 3.2, 0.0, 0, 0.8, 0.0, false, new int[]{}),
    SWORD_LAND(20, 15, 11, 0, 3, 1.60F, 360, 3.2, 0.0, 0, 0.8, 0.0, false, new int[]{1}),
    AXE_AIR(50, 50, 50, 4, 50, 2.00F, 360, 3.8, 0.0, 0, 1.1, 0.0, false, new int[]{}),
    AXE_LAND(20, 15, 11, 0, 3, 2.00F, 360, 3.8, 0.0, 0, 1.1, 0.0, false, new int[]{1}),
    ROLL(15, 11, 12, 0, 0, 0.00F, 130, 3.4, 0.0, 0, 0.4, 0.0, true, new int[]{}),
    BACKSTEP(13, 9, 10, 0, 0, 0.00F, 130, 3.4, 0.0, 0, 0.4, 0.0, false, new int[]{});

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

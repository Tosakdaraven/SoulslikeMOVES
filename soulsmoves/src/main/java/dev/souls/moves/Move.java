package dev.souls.moves;

/** Tempos em ticks (20 = 1 s). impact = quadro em que o golpe acerta. arc = abertura em graus. */
public enum Move {
    SWORD_1(14, 6, 1.0F, 15, 130), SWORD_2(14, 6, 1.05F, 15, 130), SWORD_3(20, 10, 1.35F, 20, 70),
    SWORD_HEAVY(30, 17, 2.0F, 35, 40),
    AXE_1(22, 12, 1.15F, 24, 110), AXE_2(28, 16, 1.4F, 28, 60), AXE_HEAVY(36, 21, 1.9F, 45, 360),
    ROLL(14, 0, 0F, 25, 0);

    public final int length, impact, stamina, arc;
    public final float damage;

    Move(int length, int impact, float damage, int stamina, int arc) {
        this.length = length; this.impact = impact; this.damage = damage; this.stamina = stamina; this.arc = arc;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}

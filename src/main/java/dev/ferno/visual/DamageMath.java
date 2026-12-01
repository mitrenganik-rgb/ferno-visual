package dev.ferno.visual;

/** Урон по обычным правилам Майнкрафта для Fake Player. Без кода Майнкрафта */
public final class DamageMath {
    /** Удар до брони. charge: заряд атаки 0..1, attack: урон оружия, sharpness: уровень остроты */
    static float hit(double attack, float charge, boolean crit, int sharpness) {
        double base = attack * (0.2 + charge * charge * 0.8);
        if (crit) base *= 1.5;
        double sharp = sharpness > 0 ? (0.5 + 0.5 * sharpness) * charge : 0;
        return (float) (base + sharp);
    }

    /** Что остаётся после брони, прочности брони и «Защиты». pieces: сколько частей надето */
    static float armored(float damage, double armor, double toughness, int protection, int pieces) {
        double weak = 2 + toughness / 4;
        double kept = Math.max(armor * 0.2, Math.min(20, armor - damage / weak));
        double after = damage * (1 - kept / 25);
        double enchant = Math.min(20, protection * pieces);
        return (float) (after * (1 - enchant / 25));
    }
}

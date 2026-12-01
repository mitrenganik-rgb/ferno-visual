package dev.ferno.visual;

/** Armor durability: цвет брони противника по оставшейся прочности. Без кода Майнкрафта */
public final class EnemyArmor {
    /** left: доля оставшейся прочности от 0 до 1. 0 значит «не перекрашивать» */
    public static int of(float left) {
        if (left >= 0.75f) return 0;
        if (left >= 0.5f) return 0xFFFFE23D;
        if (left >= 0.25f) return 0xFFFF8A1F;
        return 0xFFFF2A2A;
    }
}

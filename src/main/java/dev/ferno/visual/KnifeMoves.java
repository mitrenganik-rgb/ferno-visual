package dev.ferno.visual;

/**
 * Движения ножей, похожие по духу на CS2: керамбит крутится на кольце, бабочка раскрывается
 * и перелетает, остальные поворачивают клинок к тебе и подбрасываются. Без кода Майнкрафта
 */
public final class KnifeMoves {
    /** Точки поворота в координатах модели: оси рукоятей ножа-бабочки */
    static final float[] PIVOT_A = {7.85f, 8.41f}, PIVOT_B = {8.41f, 7.85f};

    static long length(int knife, boolean inspect) {
        if (!inspect) return knife == 1 ? 1100 : 900;
        return switch (knife) {
            case 0 -> 2800;
            case 1 -> 2600;
            case 2 -> 3200;
            case 5 -> 2600;
            default -> 2400;
        };
    }

    /** В каком месте рукояти (вдоль ножа) его держит кулак */
    static float grip(int knife) {
        float[] at = {19.5f, 17f, 18f, 17f, 19f, 16.25f, 18f, 17f};
        return at[knife];
    }

    /** Вокруг чего нож крутится в своей плоскости: кольцо керамбита или рукоять */
    static float[] spinPivot(int knife) {
        if (knife == 0) return new float[]{3.09f, 2.74f};
        if (knife == 5) return new float[]{4.6f, 4.6f};
        return knife == 3 ? new float[]{8f, 8f} : new float[]{5.4f, 5.4f};
    }

    static float spin(int knife, boolean inspect, float t) {
        if (knife == 0) {
            return inspect ? MotionArt.keys(t, 0, 0, 0.24f, 720, 0.46f, 735, 0.52f, 710, 0.76f, -12, 0.86f, 0)
                    : MotionArt.keys(t, 0, -540, 0.82f, 18, 1, 0);
        }
        if (knife == 2) {
            return inspect ? MotionArt.keys(t, 0.66f, 0, 0.86f, 360) : MotionArt.keys(t, 0, -150, 0.75f, 10, 1, 0);
        }
        if (knife == 3) {
            return inspect ? MotionArt.keys(t, 0.08f, 0, 0.42f, -360) : MotionArt.keys(t, 0, -360, 0.85f, 6, 1, 0);
        }
        if (knife == 5) {
            // тычки зажаты в кулаке, поэтому клинок только качается вместе с кистью
            return inspect ? MotionArt.keys(t, 0.08f, 0, 0.28f, -26, 0.48f, 18, 0.68f, -10, 0.88f, 0)
                    : MotionArt.keys(t, 0, -70, 0.75f, 9, 1, 0);
        }
        return inspect ? 0 : MotionArt.keys(t, 0, -90, 0.7f, 8, 1, 0);
    }

    /** Углы бабочки: клинок относительно рукояти в руке и вторая рукоять относительно клинка */
    static float[] butterfly(boolean inspect, float t) {
        float blade, bite;
        if (inspect) {
            blade = MotionArt.keys(t, 0, 0, 0.14f, 180, 0.30f, 180, 0.46f, 0, 0.58f, 0, 0.70f, -180,
                    0.82f, -180, 0.94f, 0);
            bite = MotionArt.keys(t, 0.12f, 0, 0.30f, -360, 0.40f, -360, 0.52f, 0, 0.66f, 360, 0.80f, 360,
                    0.94f, 720);
        } else {
            blade = MotionArt.keys(t, 0, 180, 0.30f, 180, 0.70f, -15, 0.86f, 6, 1, 0);
            bite = MotionArt.keys(t, 0, 0, 0.48f, 360);
        }
        // bite задан относительно руки, а игре нужен угол относительно клинка
        return new float[]{blade, bite - blade};
    }

    /** Движение руки: x, y, z, наклон, поворот, крен */
    static float[] hand(int knife, boolean inspect, float t) {
        if (!inspect) {
            float drop = 1 - MotionArt.ease(t * 1.8f);
            return new float[]{0, -0.28f * drop, 0, 0, 0, 22 * drop};
        }
        // к концу всё возвращается на место
        float show = MotionArt.keys(t, 0, 0, 0.16f, 1, 0.84f, 1, 1, 0);
        return switch (knife) {
            case 0 -> new float[]{-0.17f * show, 0.09f * show, 0,
                    0, MotionArt.keys(t, 0.26f, 0, 0.36f, 40, 0.50f, 40, 0.62f, 0), -14 * show};
            case 1 -> new float[]{-0.15f * show, 0.07f * show, 0, 0, 18 * show,
                    MotionArt.keys(t, 0, 0, 0.14f, -12, 0.46f, 10, 0.70f, -10, 1, 0)};
            case 2 -> new float[]{-0.26f * show, 0.11f * show, 0.04f * show, 8 * show,
                    MotionArt.keys(t, 0, 0, 0.16f, 62, 0.36f, 70, 0.50f, -48, 0.64f, -56, 0.86f, 0),
                    -24 * show};
            case 3 -> new float[]{-0.18f * show,
                    MotionArt.keys(t, 0, 0, 0.08f, 0, 0.25f, 0.34f, 0.42f, 0.02f, 0.56f, 0.10f, 0.84f, 0.10f, 1, 0),
                    0, 0, MotionArt.keys(t, 0.46f, 0, 0.60f, 58, 0.76f, -40, 0.92f, 0), -18 * show};
            case 5 -> new float[]{-0.10f * show, 0.10f * show, 0.03f * show, 6 * show,
                    MotionArt.keys(t, 0.42f, 0, 0.54f, 55, 0.68f, 55, 0.82f, 0), -10 * show};
            default -> new float[]{-0.22f * show, 0.09f * show, 0, 0,
                    MotionArt.keys(t, 0.10f, 0, 0.34f, 70, 0.52f, 70, 0.78f, 360), -20 * show};
        };
    }

    /**
     * Где в руке оказывается точка модели (x, y от 0 до 16) после поворота предмета от первого
     * лица: сдвиг [1.13, 3.2, 1.13], поворот [0, -80, 25], размер 0.72, как в файлах моделей
     */
    static float[] inHand(float x, float y, float side) {
        double px = (x / 16 - 0.5) * 0.72, py = (y / 16 - 0.5) * 0.72;
        double z = Math.toRadians(25), turn = Math.toRadians(-80);
        double rx = px * Math.cos(z) - py * Math.sin(z), ry = px * Math.sin(z) + py * Math.cos(z);
        return new float[]{(float) (side * 1.13 / 16 + rx * Math.cos(turn)), (float) (3.2 / 16 + ry),
                (float) (1.13 / 16 - rx * Math.sin(turn))};
    }
}

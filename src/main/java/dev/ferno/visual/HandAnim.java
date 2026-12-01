package dev.ferno.visual;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** Hand animation: добавляет своё движение поверх обычного взмаха */
public final class HandAnim {
    /** side: 1 правая рука, -1 левая. swing: ход удара от 0 до 1 */
    public static void apply(MatrixStack matrices, float side, float swing) {
        Config.Module m = Config.Module.HANDANIM;
        if (!m.active() || swing <= 0) return;
        float power = m.value("power") / 100f;
        // wave плавно идёт 0 → 1 → 0 за время удара, fast достигает вершины раньше
        float wave = (float) Math.sin(Math.PI * swing) * power;
        float fast = (float) Math.sin(Math.PI * Math.sqrt(swing)) * power;
        matrices.translate(side * 0.56f, -0.52f, -0.72f);
        switch (m.value("style")) {
            case 0 -> { // свайп поперёк экрана
                matrices.translate(-side * 0.25f * fast, 0.08f * wave, 0);
                turn(matrices, 0, side * 38 * fast, side * 30 * wave);
            }
            case 1 -> // выпад вперёд
                    matrices.translate(-side * 0.18f * fast, 0.14f * fast, -0.45f * fast);
            case 2 -> { // полный оборот
                float spin = MotionArt.ease(swing) * 360;
                turn(matrices, -spin, 0, 0);
            }
            case 3 -> { // рубящий удар сверху
                matrices.translate(0, 0.22f * wave, -0.1f * fast);
                turn(matrices, -55 * fast + 20 * wave, 0, side * 10 * wave);
            }
            default -> { // спокойный: рука чуть покачивается
                matrices.translate(0, -0.1f * wave, -0.08f * wave);
                turn(matrices, 0, 0, side * 18 * wave);
            }
        }
        matrices.translate(-side * 0.56f, 0.52f, 0.72f);
    }

    private static void turn(MatrixStack matrices, float x, float y, float z) {
        if (y != 0) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(y));
        if (z != 0) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(z));
        if (x != 0) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(x));
    }
}

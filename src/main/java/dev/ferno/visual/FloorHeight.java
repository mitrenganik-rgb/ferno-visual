package dev.ferno.visual;

import net.minecraft.util.math.Box;
import java.util.List;

/**
 * На какой высоте блок целиком закрывает свою клетку сверху. У полного блока это его верх, у ступеньки
 * нижняя половина, у ковра и снега их высота. У открытого люка и забора такой высоты нет, и плитку
 * туда не кладём: раньше она зависала в воздухе над ними
 */
public final class FloorHeight {
    private static final int GRID = 16;

    private FloorHeight() {}

    /** Высота внутри блока от 0 до 1 или -1, если клетка нигде не закрыта целиком */
    public static double of(List<Box> boxes) {
        double best = -1;
        for (Box top : boxes) {
            double h = top.maxY;
            if (h <= best) continue;
            if (covered(boxes, h)) best = h;
        }
        return best;
    }

    private static boolean covered(List<Box> boxes, double h) {
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                double x = (i + 0.5) / GRID, z = (j + 0.5) / GRID;
                boolean hit = false;
                for (Box b : boxes) {
                    if (b.minY <= h + 1e-6 && b.maxY >= h - 1e-6 && x >= b.minX && x <= b.maxX && z >= b.minZ
                            && z <= b.maxZ) {
                        hit = true;
                        break;
                    }
                }
                if (!hit) return false;
            }
        }
        return true;
    }
}

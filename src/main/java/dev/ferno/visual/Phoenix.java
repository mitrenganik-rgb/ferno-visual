package dev.ferno.visual;

import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Крылья феникса в мире: изогнутые, из огненных перьев, с искрами */
public final class Phoenix {
    private static Vec3d place(Vec3d root, Vec3d forward, Vec3d right, int side, double size, double[] p) {
        return root.add(right.multiply(side * p[0] * size)).add(0, p[1] * size, 0)
                .add(forward.multiply(-p[2] * size));
    }

    /** root: точка на спине. flap: фаза взмаха. strength: 0..1, насколько видно */
    public static void draw(Vec3d root, Vec3d forward, Vec3d right, double size, double flap, double strength,
                            boolean embers) {
        if (size <= 0.05 || strength <= 0.02) return;
        for (int side = -1; side <= 1; side += 2) {
            Vec3d[][] grid = new Vec3d[PhoenixShape.SPAN + 1][PhoenixShape.BANDS + 1];
            for (int i = 0; i <= PhoenixShape.SPAN; i++) {
                for (int j = 0; j <= PhoenixShape.BANDS; j++) {
                    grid[i][j] = place(root, forward, right, side, size, PhoenixShape.point(
                            i / (double) PhoenixShape.SPAN, j / (double) PhoenixShape.BANDS, flap));
                }
            }
            for (int i = 0; i < PhoenixShape.SPAN; i++) {
                // соседние перья чуть разной яркости, чтобы крыло не было плоским
                int alpha = (int) ((i % 2 == 0 ? 228 : 205) * strength);
                for (int j = 0; j < PhoenixShape.BANDS; j++) {
                    int color = PhoenixShape.color((i + 0.5) / PhoenixShape.SPAN, (j + 0.5) / PhoenixShape.BANDS);
                    WorldFx.quad(grid[i][j], grid[i + 1][j], grid[i + 1][j + 1], grid[i][j + 1],
                            Draw.alpha(color, alpha));
                }
                WorldFx.line(grid[i][0], grid[i + 1][0], Draw.alpha(0xFF7A1A, (int) (210 * strength)), 3f);
                if (i % 2 == 1) {
                    WorldFx.line(grid[i][2], grid[i][PhoenixShape.BANDS],
                            Draw.alpha(0xFFD257, (int) (130 * strength)), 1.4f);
                }
            }
        }
        if (!embers) return;
        double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
        for (int i = 0; i < 18; i++) {
            double life = (time * (0.6 + (i % 5) * 0.09) + i * 0.618) % 1.0;
            double u = 0.25 + (i * 0.381) % 0.75;
            Vec3d at = place(root, forward, right, i % 2 == 0 ? 1 : -1, size,
                    PhoenixShape.point(u, 0.9, flap)).add(0, -life * 0.55 * size, 0);
            GizmoDrawing.point(at, Draw.alpha(life < 0.4 ? 0xFFD257 : 0xFF5A12,
                    (int) (220 * (1 - life) * strength)), (float) (6 * (1 - life) + 2));
        }
    }
}

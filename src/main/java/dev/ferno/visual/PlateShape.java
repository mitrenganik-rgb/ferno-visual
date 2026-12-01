package dev.ferno.visual;

/** Какие клетки займёт пласт. Это предположение о форме: размеры настраиваются. Без кода Майнкрафта */
public final class PlateShape {
    /** Возвращает minX, minY, minZ, maxX, maxY, maxZ в границах блоков */
    static int[] box(double x, double y, double z, float yaw, float pitch, int width, int height, int thick,
                     int distance) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y + 0.01), bz = (int) Math.floor(z);
        // 0 юг (+z), 1 запад (-x), 2 север (-z), 3 восток (+x)
        int facing = Math.floorMod(Math.round(yaw / 90f), 4);
        boolean alongZ = facing == 0 || facing == 2;
        int sign = facing == 0 || facing == 3 ? 1 : -1;
        int left = (width - 1) / 2;
        if (Math.abs(pitch) > 50) {
            // лежачая плита: смотришь вниз - на уровне пола перед тобой, вверх - над головой
            int level = pitch > 0 ? by - thick : by + 1 + distance;
            int ahead = pitch > 0 ? sign * distance : 0;
            int cx = bx + (alongZ ? 0 : ahead), cz = bz + (alongZ ? ahead : 0);
            int back = (height - 1) / 2;
            int x0 = cx - (alongZ ? left : back), z0 = cz - (alongZ ? back : left);
            return new int[]{x0, level, z0, x0 + (alongZ ? width : height), level + thick,
                    z0 + (alongZ ? height : width)};
        }
        int start = (alongZ ? bz : bx) + sign * distance;
        int from = sign > 0 ? start : start - thick + 1, to = from + thick;
        int side = (alongZ ? bx : bz) - left;
        return alongZ ? new int[]{side, by, from, side + width, by + height, to}
                : new int[]{from, by, side, to, by + height, side + width};
    }
}

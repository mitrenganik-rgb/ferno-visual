package dev.ferno.visual;

/**
 * Анимации тела. Углы в радианах, как у модели игрока: pitch меньше нуля поднимает руку или ногу вперёд,
 * roll больше нуля отводит правую руку в сторону (левую наоборот). Обычный Java-код без Minecraft
 */
public enum Emote {
    DANCE("Танец"), FLOSS("Флосс"), SQUAT("Присядка"), SPIN("Вертушка"),
    DAB("Дэб"), WAVE("Привет"), CLAP("Хлопки"), FLIP("Сальто");

    /** Поза: для каждой части {pitch, yaw, roll} */
    public static final class Pose {
        public final float[] head = new float[3], body = new float[3];
        public final float[] rightArm = new float[3], leftArm = new float[3];
        public final float[] rightLeg = new float[3], leftLeg = new float[3];
        /** Вся фигура: смещение в блоках и повороты в градусах */
        public float side, up, spin, flip;
    }

    public final String title;

    Emote(String title) {
        this.title = title;
    }

    private static void set(float[] part, double pitch, double yaw, double roll) {
        part[0] = (float) pitch;
        part[1] = (float) yaw;
        part[2] = (float) roll;
    }

    private static double ease(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    /** t: секунды с начала анимации */
    public Pose pose(double t) {
        Pose p = new Pose();
        double pi = Math.PI;
        switch (this) {
            case DANCE -> {
                double beat = t * pi * 2.1;
                double sway = Math.sin(beat);
                double bounce = Math.abs(Math.cos(beat));
                set(p.head, 0.12 * Math.sin(beat * 2), 0.25 * sway, 0.18 * sway);
                set(p.body, 0, 0.18 * sway, 0);
                set(p.rightArm, -2.25 - 0.8 * sway, 0, 0.55 + 0.35 * sway);
                set(p.leftArm, -2.25 + 0.8 * sway, 0, -0.55 + 0.35 * sway);
                set(p.rightLeg, -0.35 * Math.max(0, sway), 0, 0.06);
                set(p.leftLeg, -0.35 * Math.max(0, -sway), 0, -0.06);
                p.side = (float) (0.09 * sway);
                p.up = (float) (0.09 * bounce);
                p.spin = (float) (12 * sway);
            }
            case FLOSS -> {
                double beat = t * pi * 3.2;
                double swing = Math.tanh(2.2 * Math.sin(beat));
                // руки идут то перед телом, то за ним
                double front = Math.tanh(3 * Math.sin(beat / 2 + 0.4));
                set(p.rightArm, -0.35 * front, 0, 0.75 * swing);
                set(p.leftArm, 0.35 * front, 0, 0.75 * swing);
                set(p.rightLeg, 0, 0, -0.14 * swing);
                set(p.leftLeg, 0, 0, -0.14 * swing);
                set(p.head, 0, 0, -0.1 * swing);
                p.side = (float) (-0.13 * swing);
            }
            case SQUAT -> {
                double beat = t * pi * 2.4;
                double kick = Math.sin(beat);
                set(p.rightArm, -1.45, -0.7, 0);
                set(p.leftArm, -1.45, 0.7, 0);
                set(p.rightLeg, kick > 0 ? -1.45 * kick : 0.25, 0, 0.12);
                set(p.leftLeg, kick < 0 ? 1.45 * kick : 0.25, 0, -0.12);
                set(p.head, 0, 0, 0.1 * Math.sin(beat / 2));
                p.up = (float) (-0.3 + 0.16 * Math.abs(Math.cos(beat)));
            }
            case SPIN -> {
                double wave = Math.sin(t * pi * 4);
                set(p.rightArm, 0, 0, 1.65 + 0.2 * wave);
                set(p.leftArm, 0, 0, -1.65 + 0.2 * wave);
                set(p.rightLeg, 0, 0, 0.1);
                set(p.leftLeg, 0, 0, -0.1);
                set(p.head, -0.2, 0, 0);
                p.spin = (float) ((t * 420) % 360);
                p.up = (float) (0.12 + 0.1 * Math.sin(t * pi * 2));
            }
            case DAB -> {
                double in = ease((t % 2.0) / 0.25) * (1 - ease((t % 2.0 - 1.55) / 0.35));
                set(p.rightArm, -1.75 * in, -0.95 * in, 0.15 * in);
                set(p.leftArm, -0.3 * in, 0, -2.2 * in);
                set(p.head, 0.6 * in, 0.45 * in, 0.2 * in);
                set(p.rightLeg, 0, 0, 0.12 * in);
                set(p.leftLeg, 0, 0, -0.12 * in);
            }
            case WAVE -> {
                double wave = Math.sin(t * pi * 3.4);
                set(p.rightArm, -0.15, 0, 2.55 + 0.38 * wave);
                set(p.leftArm, 0, 0, -0.08);
                set(p.head, -0.08, 0, 0.14 + 0.05 * wave);
                p.up = (float) (0.025 * Math.abs(wave));
            }
            case CLAP -> {
                double open = Math.abs(Math.sin(t * pi * 2.6));
                set(p.rightArm, -1.5, -0.55 + 0.6 * open, 0);
                set(p.leftArm, -1.5, 0.55 - 0.6 * open, 0);
                set(p.head, 0.1 * Math.sin(t * pi * 5.2), 0, 0);
                p.up = (float) (0.07 * (1 - open));
            }
            case FLIP -> {
                double time = t % 1.6;
                double crouch = ease(time / 0.25) * (1 - ease((time - 0.25) / 0.15))
                        + ease((time - 1.05) / 0.12) * (1 - ease((time - 1.2) / 0.25));
                double air = Math.max(0, Math.min(1, (time - 0.3) / 0.8));
                double tuck = Math.sin(pi * air);
                set(p.rightArm, -2.6 * tuck + 0.6 * crouch, 0, 0.15);
                set(p.leftArm, -2.6 * tuck + 0.6 * crouch, 0, -0.15);
                set(p.rightLeg, -1.35 * tuck - 0.45 * crouch, 0, 0.05);
                set(p.leftLeg, -1.35 * tuck - 0.45 * crouch, 0, -0.05);
                p.up = (float) (1.25 * tuck - 0.14 * crouch);
                p.flip = (float) (-360 * ease(air));
                if (air >= 1) p.flip = 0;
            }
        }
        return p;
    }
}

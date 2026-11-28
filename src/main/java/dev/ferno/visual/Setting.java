package dev.ferno.visual;

/** Одна настройка функции: показывается в панели справа */
public final class Setting {
    public enum Kind { TOGGLE, SLIDER, CHOICE, KEY, ACTION }

    public final Kind kind;
    public final String id;
    public final String title;
    public final int def, min, max;
    public final String suffix;
    public final String[] options;
    public int value;

    private Setting(Kind kind, String id, String title, int def, int min, int max, String suffix, String[] options) {
        this.kind = kind;
        this.id = id;
        this.title = title;
        this.def = def;
        this.min = min;
        this.max = max;
        this.suffix = suffix;
        this.options = options;
        this.value = def;
    }

    static Setting toggle(String id, String title, boolean def) {
        return new Setting(Kind.TOGGLE, id, title, def ? 1 : 0, 0, 1, "", null);
    }

    static Setting slider(String id, String title, int def, int min, int max, String suffix) {
        return new Setting(Kind.SLIDER, id, title, def, min, max, suffix, null);
    }

    static Setting choice(String id, String title, int def, String... options) {
        return new Setting(Kind.CHOICE, id, title, def, 0, options.length - 1, "", options);
    }

    static Setting key(String id, String title, int def) {
        return new Setting(Kind.KEY, id, title, def, -16, 400, "", null);
    }

    static Setting action(String id, String title) {
        return new Setting(Kind.ACTION, id, title, 0, 0, 0, "", null);
    }

    public boolean on() {
        return value != 0;
    }
}

package dev.ferno.visual;

import org.lwjgl.glfw.GLFW;

/** Клавиши и кнопки мыши для bind. Код больше 0: клавиатура, меньше 0: мышь */
public final class Keys {
    public static int mouse(int button) {
        return -(button + 1);
    }

    public static boolean down(int code) {
        long window = GLFW.glfwGetCurrentContext();
        if (code > 0) return GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS;
        if (code < 0) return GLFW.glfwGetMouseButton(window, -code - 1) == GLFW.GLFW_PRESS;
        return false;
    }

    public static String name(int code) {
        if (code == 0) return "нет";
        if (code < 0) {
            int b = -code - 1;
            return switch (b) {
                case 0 -> "ЛКМ";
                case 1 -> "ПКМ";
                case 2 -> "Колесо";
                default -> "Мышь " + (b + 1);
            };
        }
        if ((code >= 'A' && code <= 'Z') || (code >= '0' && code <= '9')) return String.valueOf((char) code);
        if (code >= 290 && code <= 314) return "F" + (code - 289);
        if (code >= 320 && code <= 329) return "Num " + (code - 320);
        return switch (code) {
            case 32 -> "Пробел";
            case 39 -> "'";
            case 44 -> ",";
            case 45 -> "-";
            case 46 -> ".";
            case 47 -> "/";
            case 59 -> ";";
            case 61 -> "=";
            case 91 -> "[";
            case 92 -> "\\";
            case 93 -> "]";
            case 96 -> "`";
            case 258 -> "Tab";
            case 259 -> "Backspace";
            case 260 -> "Insert";
            case 261 -> "Delete";
            case 262 -> "Вправо";
            case 263 -> "Влево";
            case 264 -> "Вниз";
            case 265 -> "Вверх";
            case 266 -> "PageUp";
            case 267 -> "PageDown";
            case 268 -> "Home";
            case 269 -> "End";
            case 280 -> "CapsLock";
            case 340 -> "LShift";
            case 341 -> "LCtrl";
            case 342 -> "LAlt";
            case 344 -> "RShift";
            case 345 -> "RCtrl";
            case 346 -> "RAlt";
            default -> "Клавиша " + code;
        };
    }
}

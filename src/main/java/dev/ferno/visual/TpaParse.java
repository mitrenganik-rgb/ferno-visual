package dev.ferno.visual;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Узнаёт в сообщении сервера просьбу о телепортации и ник просящего. Обычный Java-код без Minecraft */
public final class TpaParse {
    private static final String NICK = "(?<![\\p{L}\\p{N}_])([A-Za-z0-9_]{3,16})";
    private static final String ASKS = "(?:просит|хочет|желает|отправил[аи]?(?:\\(а\\))?(?: вам)? "
            + "(?:запрос|просьбу)(?: на| о)?)";
    private static final Pattern[] FORMS = {
            // «Ник просит телепортироваться к вам»
            Pattern.compile(NICK + " " + ASKS + " [^:»>]{0,20}?(?:телепорт|тп)", Pattern.CASE_INSENSITIVE),
            // «Запрос на телепортацию от игрока Ник»
            Pattern.compile("(?:запрос|просьба) (?:на|о) телепорт\\p{L}* от (?:игрока )?" + NICK,
                    Pattern.CASE_INSENSITIVE),
            // «Ник has requested to teleport to you»
            Pattern.compile(NICK + " (?:has requested|wants) (?:to teleport|that you teleport)",
                    Pattern.CASE_INSENSITIVE)};
    /** Такие знаки стоят в чате между ником и текстом: это писал игрок, а не сервер */
    private static final Pattern PLAYER_TEXT = Pattern.compile("[:»➤➜→≫|<>]");

    /** Ник того, кто просит, или null */
    public static String sender(String raw) {
        if (raw == null) return null;
        String text = raw.replaceAll("§.", "").replace('\n', ' ').trim();
        if (text.toLowerCase(Locale.ROOT).startsWith("ferno")) return null;
        for (Pattern form : FORMS) {
            Matcher m = form.matcher(text);
            // перед просьбой не должно быть разделителя чата, иначе это обычное сообщение игрока
            if (m.find() && !PLAYER_TEXT.matcher(text.substring(0, m.end())).find()) return m.group(1);
        }
        return null;
    }
}

package dev.ferno.visual;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Превращает настройки в короткий код для друга и обратно. Без кода Майнкрафта */
public final class ConfigCode {
    private static final String HEAD = "FERNO1-";
    private static final int LIMIT = 100_000;

    public static String encode(Map<String, String> values) {
        StringBuilder text = new StringBuilder();
        new TreeMap<>(values).forEach((k, v) -> text.append(k).append('=').append(v).append('\n'));
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        deflater.setInput(text.toString().getBytes(StandardCharsets.UTF_8));
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] part = new byte[1024];
        while (!deflater.finished()) out.write(part, 0, deflater.deflate(part));
        deflater.end();
        return HEAD + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    /** null, если это не наш код или он испорчен */
    public static Map<String, String> decode(String code) {
        if (code == null) return null;
        // при пересылке в код могли попасть пробелы и переносы строк
        String clean = code.replaceAll("\\s+", "");
        if (!clean.startsWith(HEAD) || clean.length() > LIMIT) return null;
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(Base64.getUrlDecoder().decode(clean.substring(HEAD.length())));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[1024];
            while (!inflater.finished()) {
                int read = inflater.inflate(part);
                if (read == 0 || out.size() > LIMIT) return null;
                out.write(part, 0, read);
            }
            Map<String, String> values = new LinkedHashMap<>();
            for (String line : out.toString(StandardCharsets.UTF_8).split("\n")) {
                int at = line.indexOf('=');
                if (at > 0) values.put(line.substring(0, at), line.substring(at + 1));
            }
            return values.containsKey("ferno") ? values : null;
        } catch (Exception e) {
            return null;
        } finally {
            inflater.end();
        }
    }
}

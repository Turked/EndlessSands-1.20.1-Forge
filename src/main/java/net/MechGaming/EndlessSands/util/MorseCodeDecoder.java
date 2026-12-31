package net.MechGaming.EndlessSands.util;

import java.util.Locale;
import java.util.Map;

/** Timing and translation shared by the handheld decoder and its deterministic checks. */
public final class MorseCodeDecoder {
    public static final long DASH_MILLIS = 250;
    public static final long LETTER_GAP_MILLIS = 700;
    public static final long WORD_GAP_MILLIS = 1800;
    public static final int MAX_TEXT_LENGTH = 48;
    private static final Map<String, String> ALPHABET = Map.ofEntries(
            Map.entry(".-", "A"), Map.entry("-...", "B"), Map.entry("-.-.", "C"),
            Map.entry("-..", "D"), Map.entry(".", "E"), Map.entry("..-.", "F"),
            Map.entry("--.", "G"), Map.entry("....", "H"), Map.entry("..", "I"),
            Map.entry(".---", "J"), Map.entry("-.-", "K"), Map.entry(".-..", "L"),
            Map.entry("--", "M"), Map.entry("-.", "N"), Map.entry("---", "O"),
            Map.entry(".--.", "P"), Map.entry("--.-", "Q"), Map.entry(".-.", "R"),
            Map.entry("...", "S"), Map.entry("-", "T"), Map.entry("..-", "U"),
            Map.entry("...-", "V"), Map.entry(".--", "W"), Map.entry("-..-", "X"),
            Map.entry("-.--", "Y"), Map.entry("--..", "Z"),
            Map.entry("-----", "0"), Map.entry(".----", "1"), Map.entry("..---", "2"),
            Map.entry("...--", "3"), Map.entry("....-", "4"), Map.entry(".....", "5"),
            Map.entry("-....", "6"), Map.entry("--...", "7"), Map.entry("---..", "8"),
            Map.entry("----.", "9"), Map.entry(".-.-.-", "."), Map.entry("--..--", ","),
            Map.entry("..--..", "?"), Map.entry("-.-.--", "!"), Map.entry("-..-.", "/"),
            Map.entry("-....-", "-"), Map.entry(".--.-.", "@"));
    private final StringBuilder symbols = new StringBuilder();
    private final StringBuilder text = new StringBuilder();
    private boolean pressed;
    private long pressedAt;
    private long releasedAt;

    public void press(long now) {
        if (pressed) return;
        tick(now);
        if (!text.isEmpty() && now - releasedAt >= WORD_GAP_MILLIS
                && text.charAt(text.length() - 1) != ' ') text.append(' ');
        pressed = true;
        pressedAt = now;
    }

    public void release(long now) {
        if (!pressed) return;
        // Seven symbols cannot be an entry above; keep one bounded invalid sequence until the pause.
        if (symbols.length() < 7) symbols.append(now - pressedAt >= DASH_MILLIS ? '-' : '.');
        pressed = false;
        releasedAt = now;
    }

    public void tick(long now) {
        if (!pressed && !symbols.isEmpty() && now - releasedAt >= LETTER_GAP_MILLIS) {
            text.append(decode(symbols.toString()));
            symbols.setLength(0);
            if (text.length() > MAX_TEXT_LENGTH) text.delete(0, text.length() - MAX_TEXT_LENGTH);
        }
    }

    public String display(long now) {
        String pending = symbols.toString() + (pressed ? now - pressedAt >= DASH_MILLIS ? "-" : "." : "");
        return text + (!text.isEmpty() && !pending.isEmpty() ? "  " : "") + pending;
    }

    public boolean isPressed() {
        return pressed;
    }

    public String translatedText() {
        return text.toString().stripTrailing();
    }

    public static boolean containsKeyword(String text, String expected) {
        return !expected.isEmpty() && text.replaceAll("\\p{javaWhitespace}+", "")
                .toUpperCase(Locale.ROOT).contains(expected.toUpperCase(Locale.ROOT));
    }

    public void clear() {
        symbols.setLength(0);
        text.setLength(0);
        pressed = false;
        pressedAt = releasedAt = 0;
    }

    public static String decode(String code) {
        return ALPHABET.getOrDefault(code, "?");
    }
}

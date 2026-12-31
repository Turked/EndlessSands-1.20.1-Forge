package net.MechGaming.EndlessSands.util;

/** Uses a fake clock to exercise tap/hold boundaries, grouping, and the actual quest clues. */
public final class MorseCodeDecoderTest {
    public static void main(String[] args) {
        alphabetAndNumbers();
        tapAndHoldFeedback();
        letterPause();
        questMessages();
        questKeywordsWithSurroundingCharacters();
        duplicateInputAndReset();
        invalidAndLongInput();
        System.out.println("All 7 Morse code device checks passed.");
    }

    private static void alphabetAndNumbers() {
        String[] alphabet = {".-", "-...", "-.-.", "-..", ".", "..-.", "--.", "....", "..", ".---", "-.-", ".-..",
                "--", "-.", "---", ".--.", "--.-", ".-.", "...", "-", "..-", "...-", ".--", "-..-", "-.--", "--.."};
        for (int i = 0; i < alphabet.length; i++) equal("" + (char) ('A' + i), MorseCodeDecoder.decode(alphabet[i]));
        String[] numbers = {"-----", ".----", "..---", "...--", "....-", ".....", "-....", "--...", "---..", "----."};
        for (int i = 0; i < numbers.length; i++) equal("" + i, MorseCodeDecoder.decode(numbers[i]));
    }

    private static void tapAndHoldFeedback() {
        var decoder = new MorseCodeDecoder();
        decoder.press(0);
        equal(".", decoder.display(249));
        equal("-", decoder.display(250));
        decoder.release(250);
        equal("-", decoder.display(250));
        decoder.tick(950);
        equal("T", decoder.display(950));
        decoder.clear();
        decoder.press(0);
        decoder.release(249);
        decoder.tick(949);
        equal("E", decoder.display(949));
    }

    private static void letterPause() {
        var decoder = new MorseCodeDecoder();
        decoder.press(0);
        decoder.release(100);
        decoder.tick(799);
        equal(".", decoder.display(799));
        // Starting the next press must finish a letter even if no tick ran during the gap.
        decoder.press(800);
        equal("E  .", decoder.display(800));
        decoder.release(900);
        decoder.tick(1600);
        equal("EE", decoder.display(1600));
        decoder.press(2700);
        decoder.release(2800);
        decoder.tick(3500);
        equal("EE E", decoder.display(3500));
    }

    private static void questMessages() {
        var decoder = new MorseCodeDecoder();
        long now = 0;
        for (String code : new String[]{"-.-", "..", ".-..", ".-.."}) now = enter(decoder, code, now);
        equal("KILL", decoder.display(now));
        now += 1800;
        for (String code : new String[]{"-", "....", "."}) now = enter(decoder, code, now);
        equal("KILL THE", decoder.display(now));
        now += 1800;
        for (String code : new String[]{"-...", "---", "...", "..."}) now = enter(decoder, code, now);
        equal("KILL THE BOSS", decoder.display(now));
    }

    private static void questKeywordsWithSurroundingCharacters() {
        for (String text : new String[]{"?T H E", "?THE", "K I L L T H E", "THE?", "TMTHE", "TMTHEX",
                "BREATHE", "ANOTHER", "THEM", "a T h\tE z"}) {
            if (!MorseCodeDecoder.containsKeyword(text, "THE")) {
                throw new AssertionError("Expected a translated THE in '" + text + "'");
            }
        }
        for (String text : new String[]{"T?HE", "TEH", "TH", "T H X E", ""}) {
            if (MorseCodeDecoder.containsKeyword(text, "THE")) {
                throw new AssertionError("Unexpected translated THE in '" + text + "'");
            }
        }
        var decoder = new MorseCodeDecoder();
        long now = enter(decoder, ".......", 0);
        for (String code : new String[]{"-", "....", "."}) now = enter(decoder, code, now);
        equal("?THE", decoder.translatedText());
        if (!MorseCodeDecoder.containsKeyword(decoder.translatedText(), "THE")) {
            throw new AssertionError("A failed earlier Morse letter blocked the correct translation");
        }
        decoder.clear();
        for (String code : new String[]{"-", "--", "-", "....", ".", "-..-"}) now = enter(decoder, code, now);
        equal("TMTHEX", decoder.translatedText());
        if (!MorseCodeDecoder.containsKeyword(decoder.translatedText(), "THE")) {
            throw new AssertionError("Surrounding Morse letters blocked the correct translation");
        }
    }

    private static void duplicateInputAndReset() {
        var decoder = new MorseCodeDecoder();
        decoder.press(0);
        decoder.press(240);
        decoder.release(260);
        decoder.release(300);
        decoder.tick(960);
        equal("T", decoder.display(960));
        decoder.press(1200);
        decoder.clear();
        decoder.release(1300);
        decoder.tick(3000);
        equal("", decoder.display(3000));
    }

    private static void invalidAndLongInput() {
        var decoder = new MorseCodeDecoder();
        long now = enter(decoder, ".................", 0);
        equal("?", decoder.display(now));
        decoder.clear();
        for (int i = 0; i < 100; i++) now = enter(decoder, ".", now);
        equal("E".repeat(48), decoder.display(now));
    }

    private static long enter(MorseCodeDecoder decoder, String code, long now) {
        for (char symbol : code.toCharArray()) {
            decoder.press(now);
            now += symbol == '-' ? 350 : 100;
            decoder.release(now);
            now += 100;
        }
        now += 600;
        decoder.tick(now);
        return now;
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected '" + expected + "', got '" + actual + "'");
    }
}

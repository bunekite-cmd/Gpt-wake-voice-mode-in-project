package com.desmond.gptwake;

import java.text.Normalizer;
import java.util.Locale;

/**
 * "Duch pracowni": Polish wake phrases. Whisper transcripts of a short command are noisy
 * ("Pracownio, obudź się" comes back as "Pracowni obuć się" or "Patownia obud się"), so matching
 * is tolerant: letters only, diacritics folded, and the phrase may sit anywhere in the transcript
 * within an edit budget proportional to its length.
 */
public final class PolishText {

    private static final Locale PL = new Locale("pl");

    public static String normalizeInput(String text) {
        if (text == null) return "";
        return Normalizer.normalize(text, Normalizer.Form.NFC)
                .replaceAll("[\\s\\p{Z}]+", " ").trim();
    }

    public static boolean isPhraseCharacter(int c) {
        return Character.isLetter(c) || c == ' ' || c == ',' || c == '.' || c == '!' || c == '?'
                || c == '-' || c == '\'';
    }

    /** "Pracownio, obudź się!" -> "pracownioobudzsie". */
    public static String compact(String text) {
        String s = normalizeInput(text).toLowerCase(PL);
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = fold(s.charAt(i));
            if (c >= 'a' && c <= 'z') out.append(c);
        }
        return out.toString();
    }

    static char fold(char c) {
        switch (c) {
            case 'ą': return 'a';
            case 'ć': return 'c';
            case 'ę': return 'e';
            case 'ł': return 'l';
            case 'ń': return 'n';
            case 'ó': return 'o';
            case 'ś': return 's';
            case 'ź':
            case 'ż': return 'z';
            default:
                if (c < 128) return c;
                // Other accented Latin letters Whisper may emit: strip the accent.
                String d = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD);
                return d.isEmpty() ? c : d.charAt(0);
        }
    }

    /** Vowel groups; Polish "i" before a vowel only softens, so "nio" counts once. */
    public static int syllables(String phrase) {
        int n = 0;
        boolean previousVowel = false;
        for (char c : compact(phrase).toCharArray()) {
            boolean vowel = "aeiouy".indexOf(c) >= 0;
            if (vowel && !previousVowel) n++;
            previousVowel = vowel;
        }
        return n;
    }

    /** Smallest edit distance between the phrase and any substring of the transcript (Sellers). */
    static int bestDistance(String phrase, String transcript) {
        int m = phrase.length();
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int i = 0; i <= m; i++) prev[i] = i;
        int best = prev[m];
        for (int j = 0; j < transcript.length(); j++) {
            char t = transcript.charAt(j);
            cur[0] = 0;
            for (int i = 1; i <= m; i++) {
                int substitution = prev[i - 1] + (phrase.charAt(i - 1) == t ? 0 : 1);
                cur[i] = Math.min(substitution, Math.min(cur[i - 1], prev[i]) + 1);
            }
            best = Math.min(best, cur[m]);
            int[] swap = prev;
            prev = cur;
            cur = swap;
        }
        return best;
    }

    /**
     * Edit budget from the sensitivity slider (0.20..0.60, lower = more sensitive): the default
     * 0.40 allows 30 % of the phrase's letters to differ, 0.20 allows 50 %, 0.60 only 10 %.
     */
    public static float tolerance(float sliderThreshold) {
        return Math.max(0.10f, Math.min(0.50f, 0.70f - sliderThreshold));
    }

    public static int allowedErrors(int phraseLetters, float tolerance) {
        return (int) Math.floor(phraseLetters * tolerance + 1e-6);
    }

    /** Distance, or -1 when either side has no letters. */
    public static int distance(String transcript, String phrase) {
        String p = compact(phrase);
        String t = compact(transcript);
        if (p.isEmpty() || t.isEmpty()) return -1;
        return bestDistance(p, t);
    }

    public static boolean matches(String transcript, String phrase, float tolerance) {
        int d = distance(transcript, phrase);
        return d >= 0 && d <= allowedErrors(compact(phrase).length(), tolerance);
    }

    private PolishText() {
    }
}

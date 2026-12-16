package quizapp;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/** Decides whether a typed answer matches one of the accepted answers. */
final class AnswerChecker {

    enum Match { EXACT, CLOSE, NONE }

    /** Punctuation that never changes the meaning of a short answer. Symbols like + # % are kept. */
    private static final String IGNORED = ".,;:!?'\"`()[]{}_-/\\";

    private AnswerChecker() {
    }

    /**
     * EXACT if the answer equals an accepted answer after {@link #simplify}; CLOSE if typos are
     * allowed and it is within a small edit distance of one; otherwise NONE.
     */
    static Match check(String given, List<String> accepted, boolean allowTypos) {
        String g = simplify(given);
        if (g.isEmpty()) {
            return Match.NONE;
        }
        for (String a : accepted) {
            if (simplify(a).equals(g)) {
                return Match.EXACT;
            }
        }
        if (allowTypos && g.length() <= 200) {
            for (String a : accepted) {
                String s = simplify(a);
                int tolerance = typoTolerance(s);
                if (tolerance > 0 && Math.abs(s.length() - g.length()) <= tolerance
                        && distance(s, g) <= tolerance) {
                    return Match.CLOSE;
                }
            }
        }
        return Match.NONE;
    }

    /**
     * Ignores case, accents, spacing, a leading "the"/"a"/"an", and punctuation such as quotes,
     * hyphens and parentheses. Decimal points, minus signs, fraction slashes and symbols like + or #
     * are kept, so "3.14" is not "314", ".5" is "0.5" but not "5", "1 / 4" is "1/4", and "C++" is
     * not "C".
     */
    static String simplify(String s) {
        if (s == null) {
            return "";
        }
        String t = Normalizer.normalize(s, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "");
        t = t.toLowerCase(Locale.ROOT)
                .replace('‘', '\'').replace('’', '\'')
                .replace('“', '"').replace('”', '"')
                .replace('–', '-').replace('—', '-').replace('−', '-')
                .replace("&", " and ");
        t = t.strip().replaceAll("\\s+", " ");
        t = t.replaceFirst("^(the|a|an) (?=\\S)", "");
        t = t.replaceAll("(?<=\\d),(?=\\d{3}(\\D|$))", ""); // 1,000 -> 1000

        StringBuilder out = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isWhitespace(c)) {
                continue;
            }
            if (IGNORED.indexOf(c) >= 0) {
                char prev = i > 0 ? t.charAt(i - 1) : ' ';
                char next = i + 1 < t.length() ? t.charAt(i + 1) : ' ';
                // Spacing doesn't matter between numbers, so "1 / 4" is "1/4".
                boolean betweenDigits = Character.isDigit(neighbor(t, i, -1)) && Character.isDigit(neighbor(t, i, 1));
                boolean startsNumber = Character.isDigit(next)
                        || next == '.' && i + 2 < t.length() && Character.isDigit(t.charAt(i + 2));
                boolean minusSign = c == '-' && startsNumber && !Character.isLetterOrDigit(prev);
                // A bare leading decimal point: ".5" is "0.5", never "5".
                boolean leadingPoint = c == '.' && Character.isDigit(next) && !Character.isLetterOrDigit(prev);
                if (leadingPoint) {
                    out.append('0');
                } else if (!betweenDigits && !minusSign) {
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    /** The nearest character before (step -1) or after (step 1) position i that isn't a space. */
    private static char neighbor(String s, int i, int step) {
        int j = i + step;
        while (j >= 0 && j < s.length() && Character.isWhitespace(s.charAt(j))) {
            j += step;
        }
        return j >= 0 && j < s.length() ? s.charAt(j) : ' ';
    }

    /** Short answers and anything with digits must be exact; longer words may have a typo or two. */
    private static int typoTolerance(String simplified) {
        for (int i = 0; i < simplified.length(); i++) {
            if (Character.isDigit(simplified.charAt(i))) {
                return 0;
            }
        }
        int n = simplified.length();
        return n >= 12 ? 2 : n >= 6 ? 1 : 0;
    }

    /** Edit distance where an insertion, deletion, substitution or swap of neighbours costs 1. */
    static int distance(String a, String b) {
        int n = a.length();
        int m = b.length();
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= m; j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[n][m];
    }
}

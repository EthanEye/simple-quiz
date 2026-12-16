package quizapp;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * A quiz file read from disk.
 *
 * @param title       the file's "title", or a name made from the file name
 * @param description the file's optional "description"; may be null
 * @param questions   every question that could be read
 * @param problems    one message per question that had to be skipped
 * @param error       why the file couldn't be read at all, or null if it could
 */
record QuizFile(Path path, String title, String description, List<Question> questions,
                List<String> problems, String error) {

    private static final Set<String> CHOICE_TYPES = Set.of(
            "choice", "choices", "multiplechoice", "multiple", "mc", "mcq", "single", "singlechoice",
            "singleselect", "radio", "select", "options");
    private static final Set<String> MULTI_TYPES = Set.of(
            "multi", "multiselect", "multipleselect", "multipleanswer", "multipleanswers", "selectall",
            "selectallthatapply", "checkbox", "checkboxes", "multiresponse", "multipleresponse");
    private static final Set<String> TEXT_TYPES = Set.of(
            "text", "typed", "type", "typein", "typedanswer", "short", "shortanswer", "input", "fill",
            "fillin", "fillintheblank", "fillblank", "free", "freeresponse", "freetext", "written",
            "open", "write", "answer");

    /** Choices like "All of the above" or "Both A and B" only make sense in their written order. */
    private static final Pattern POSITIONAL = Pattern.compile(
            "(?i)(of the above|all of these|none of these"
                    + "|\\b(both|either|neither)\\s+[a-h]\\b"
                    + "|\\b[a-h]\\s+(and|or)\\s+[a-h]\\b"
                    + "|\\b[a-h]\\s*&\\s*[a-h]\\b)");

    String name() {
        return fileName(path);
    }

    static QuizFile read(Path path) {
        String name = fileName(path);
        String text;
        try {
            text = decode(Files.readAllBytes(path));
        } catch (NoSuchFileException e) {
            return failed(path, "The file doesn't exist.");
        } catch (AccessDeniedException e) {
            return failed(path, "Permission denied.");
        } catch (IOException e) {
            return failed(path, "Couldn't read the file (" + e.getMessage() + ").");
        }

        Object root;
        try {
            root = Json.parse(text);
        } catch (Json.ParseException e) {
            return failed(path, "Not valid JSON. " + e.getMessage());
        }

        String title = null;
        String description = null;
        List<?> items;
        if (root instanceof Map<?, ?> map) {
            Map<String, Object> m = normalizeKeys(map);
            title = text(field(m, "title", "name"));
            description = text(field(m, "description", "subtitle"));
            Object list = field(m, "questions", "items", "cards");
            if (!(list instanceof List<?> l)) {
                return failed(path, "There is no \"questions\" list in this file.");
            }
            items = l;
        } else if (root instanceof List<?> l) {
            items = l;
        } else {
            return failed(path, "Expected an object with a \"questions\" list.");
        }
        if (title == null || title.isEmpty()) {
            title = prettyName(name);
        }
        if (description != null && description.isEmpty()) {
            description = null;
        }

        List<Question> questions = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            Question q = parseQuestion(items.get(i), i + 1, name, problems);
            if (q != null) {
                questions.add(q);
            }
        }
        if (items.isEmpty()) {
            problems.add("The \"questions\" list is empty.");
        }
        return new QuizFile(path, title, description, List.copyOf(questions), List.copyOf(problems), null);
    }

    private static Question parseQuestion(Object raw, int number, String source, List<String> problems) {
        String where = "Question " + number;
        if (!(raw instanceof Map<?, ?> map)) {
            problems.add(where + ": expected { ... } but found " + describe(raw) + ".");
            return null;
        }
        Map<String, Object> m = normalizeKeys(map);

        String prompt = text(field(m, "question", "prompt", "q", "text", "term"));
        if (prompt == null || prompt.isEmpty()) {
            problems.add(where + ": missing the \"question\" text.");
            return null;
        }
        where += " (\"" + excerpt(prompt) + "\")";

        // Some formats list the options as "answers": [{"text": ..., "correct": true}, ...].
        Object choicesRaw = field(m, "choices", "options");
        Object answersField = m.get("answers");
        if (choicesRaw == null && answersField instanceof List<?> l && !l.isEmpty()
                && l.stream().allMatch(e -> e instanceof Map)) {
            choicesRaw = answersField;
            answersField = null;
        }
        Object answerRaw = field(m, "answer", "correct", "correctanswer", "correctanswers", "solution");
        if (answerRaw == null) {
            answerRaw = answersField;
        }

        Boolean isChoice = null;
        boolean forceMulti = false;
        String typeName = text(field(m, "type", "kind", "format"));
        if (typeName != null && !typeName.isEmpty()) {
            String t = typeName.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
            if (CHOICE_TYPES.contains(t)) {
                isChoice = true;
            } else if (MULTI_TYPES.contains(t)) {
                isChoice = true;
                forceMulti = true;
            } else if (TEXT_TYPES.contains(t)) {
                isChoice = false;
            } else {
                problems.add(where + ": unknown type \"" + typeName + "\" (use \"choice\" or \"text\").");
                return null;
            }
        }
        if (isChoice == null) {
            isChoice = choicesRaw != null;
        }

        List<String> hints = new ArrayList<>();
        addTexts(hints, field(m, "hint"));
        addTexts(hints, field(m, "hints"));
        hints.removeIf(String::isEmpty);
        String explanation = text(field(m, "explanation", "explain", "why", "rationale", "feedback", "reason"));
        if (explanation != null && explanation.isEmpty()) {
            explanation = null;
        }

        if (isChoice) {
            if (!(choicesRaw instanceof List<?> rawChoices)) {
                problems.add(where + ": multiple choice needs a \"choices\" list.");
                return null;
            }
            List<String> choices = new ArrayList<>();
            Set<Integer> correct = new TreeSet<>();
            for (Object c : rawChoices) {
                String choiceText;
                if (c instanceof Map<?, ?> cm) {
                    Map<String, Object> o = normalizeKeys(cm);
                    choiceText = text(field(o, "text", "choice", "option", "label", "answer"));
                    if (isTrue(field(o, "correct", "iscorrect", "right"))) {
                        correct.add(choices.size());
                    }
                } else {
                    choiceText = text(c);
                }
                if (choiceText == null || choiceText.isEmpty()) {
                    problems.add(where + ": every choice needs some text.");
                    return null;
                }
                choices.add(choiceText);
            }
            if (choices.size() < 2) {
                problems.add(where + ": needs at least 2 choices.");
                return null;
            }
            if (answerRaw != null) {
                List<?> answers = answerRaw instanceof List<?> l ? l : List.of(answerRaw);
                for (Object a : answers) {
                    int index = resolveChoice(a, choices);
                    if (index < 0) {
                        problems.add(where + ": the answer " + quote(a) + " doesn't match any of the choices.");
                        return null;
                    }
                    correct.add(index);
                }
            }
            if (correct.isEmpty()) {
                problems.add(where + ": doesn't say which choice is correct (add an \"answer\").");
                return null;
            }
            boolean multi = forceMulti || correct.size() > 1
                    || isTrue(field(m, "multiselect", "selectall", "multipleanswers"));
            boolean shuffleable = !isFalse(field(m, "shuffle", "shufflechoices", "randomize"))
                    && choices.stream().noneMatch(c -> POSITIONAL.matcher(c).find());
            return new Question(Question.Type.CHOICE, prompt, List.copyOf(choices),
                    Collections.unmodifiableSet(correct), multi, shuffleable, List.of(),
                    List.copyOf(hints), explanation, source, number);
        }

        List<String> accepted = new ArrayList<>();
        addTexts(accepted, answerRaw);
        addTexts(accepted, field(m, "accept", "accepted", "alternatives", "alternates", "aliases", "also"));
        accepted = accepted.stream().filter(s -> !s.isEmpty()).distinct().toList();
        if (accepted.isEmpty()) {
            problems.add(where + ": missing the \"answer\".");
            return null;
        }
        return new Question(Question.Type.TEXT, prompt, List.of(), Set.of(), false, false,
                accepted, List.copyOf(hints), explanation, source, number);
    }

    /** Finds the choice an answer refers to: by its text, else by 0-based index, else by letter. */
    private static int resolveChoice(Object answer, List<String> choices) {
        String text = text(answer);
        if (text == null) {
            return -1;
        }
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).equals(text)) {
                return i;
            }
        }
        String loose = squash(text);
        for (int i = 0; i < choices.size(); i++) {
            if (squash(choices.get(i)).equals(loose)) {
                return i;
            }
        }
        if (answer instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())) {
            long i = n.longValue();
            return i >= 0 && i < choices.size() ? (int) i : -1;
        }
        if (text.length() == 1 && Character.isLetter(text.charAt(0))) {
            int i = Character.toUpperCase(text.charAt(0)) - 'A';
            if (i >= 0 && i < choices.size()) {
                return i;
            }
        }
        return -1;
    }

    // ----- small helpers -------------------------------------------------------------------------

    private static QuizFile failed(Path path, String error) {
        return new QuizFile(path, prettyName(fileName(path)), null, List.of(), List.of(), error);
    }

    private static String fileName(Path path) {
        Path name = path.getFileName();
        return name == null ? path.toString() : name.toString();
    }

    private static String prettyName(String fileName) {
        String base = fileName.replaceFirst("(?i)\\.json$", "").replaceAll("[_-]+", " ").strip();
        return base.isEmpty() ? fileName : base;
    }

    /** Lower-cases keys and drops spaces, dashes and underscores so "Correct_Answer" finds "correctanswer". */
    private static Map<String, Object> normalizeKeys(Map<?, ?> map) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String key = String.valueOf(e.getKey()).toLowerCase(Locale.ROOT).replaceAll("[\\s_-]", "");
            out.putIfAbsent(key, e.getValue());
        }
        return out;
    }

    private static Object field(Map<String, Object> m, String... keys) {
        for (String key : keys) {
            Object value = m.get(key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    /** A JSON value as display text, or null if it is not a simple value. */
    static String text(Object o) {
        if (o instanceof String s) {
            return s.strip();
        }
        if (o instanceof Double d) {
            boolean whole = !d.isInfinite() && d == Math.rint(d) && Math.abs(d) < 1e15;
            return whole ? Long.toString(d.longValue()) : d.toString();
        }
        if (o instanceof Number || o instanceof Boolean) {
            return o.toString();
        }
        return null;
    }

    private static void addTexts(List<String> out, Object o) {
        if (o instanceof List<?> list) {
            for (Object item : list) {
                String t = text(item);
                if (t != null) {
                    out.add(t);
                }
            }
        } else {
            String t = text(o);
            if (t != null) {
                out.add(t);
            }
        }
    }

    private static boolean isTrue(Object o) {
        String t = text(o);
        return t != null && (t.equalsIgnoreCase("true") || t.equalsIgnoreCase("yes"));
    }

    private static boolean isFalse(Object o) {
        String t = text(o);
        return t != null && (t.equalsIgnoreCase("false") || t.equalsIgnoreCase("no"));
    }

    private static String squash(String s) {
        return s.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String excerpt(String s) {
        String one = s.replaceAll("\\s+", " ");
        return one.length() <= 40 ? one : one.substring(0, 40).strip() + "…";
    }

    private static String quote(Object o) {
        return o instanceof String s ? "\"" + s + "\"" : String.valueOf(o);
    }

    private static String describe(Object o) {
        if (o == null) {
            return "null";
        }
        if (o instanceof String) {
            return "plain text";
        }
        if (o instanceof Number) {
            return "a number";
        }
        if (o instanceof List) {
            return "a list";
        }
        return "a " + o.getClass().getSimpleName();
    }

    /** Reads UTF-8 (with or without a BOM) or UTF-16, falling back to Windows-1252 for old "ANSI" files. */
    private static String decode(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF) {
            return new String(b, 3, b.length - 3, StandardCharsets.UTF_8);
        }
        if (b.length >= 2 && (((b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF)
                || ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE))) {
            return new String(b, StandardCharsets.UTF_16);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(b))
                    .toString();
        } catch (CharacterCodingException notUtf8) {
            Charset fallback = Charset.isSupported("windows-1252")
                    ? Charset.forName("windows-1252") : StandardCharsets.ISO_8859_1;
            return new String(b, fallback);
        }
    }
}

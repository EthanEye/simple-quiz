package quizapp;

import java.util.List;
import java.util.Set;

/**
 * One question read from a quiz file.
 *
 * @param type          multiple choice, or a typed answer
 * @param prompt        the question text
 * @param choices       CHOICE: the options, in the order the file lists them
 * @param correct       CHOICE: indexes into {@code choices} of every correct option
 * @param multiSelect   CHOICE: "select all that apply" (checkboxes) instead of a single pick
 * @param shuffleable   CHOICE: whether the options may be shown in a random order
 * @param accepted      TEXT: answers that count as correct; the first is shown as "the" answer
 * @param hints         zero or more hints, revealed one at a time
 * @param explanation   shown after the question is answered; may be null
 * @param source        name of the file the question came from
 * @param number        1-based position of the question in that file
 */
record Question(
        Type type,
        String prompt,
        List<String> choices,
        Set<Integer> correct,
        boolean multiSelect,
        boolean shuffleable,
        List<String> accepted,
        List<String> hints,
        String explanation,
        String source,
        int number) {

    enum Type { CHOICE, TEXT }

    boolean isChoice() {
        return type == Type.CHOICE;
    }
}

package quizapp;

/** Text for the Help menu. */
final class Help {

    private Help() {
    }

    static final String FORMAT = """
            A quiz file is JSON with a title and a list of questions:

            {
              "title": "Sample Quiz",
              "questions": [
                {
                  "question": "Which planet is known as the Red Planet?",
                  "choices": ["Venus", "Mars", "Jupiter", "Saturn"],
                  "answer": "Mars",
                  "hint": "It's named after the Roman god of war.",
                  "explanation": "Iron oxide (rust) on its surface makes it look red."
                },
                {
                  "question": "Which of these are prime numbers?",
                  "choices": ["2", "4", "7", "9"],
                  "answer": ["2", "7"]
                },
                {
                  "question": "Who wrote Romeo and Juliet?",
                  "answer": "William Shakespeare",
                  "accept": ["Shakespeare"],
                  "hints": ["He was an English playwright.", "His initials are W.S."]
                }
              ]
            }

            QUESTION FIELDS

              question     The question text. Required.

              choices      The options for a multiple-choice question.
                           Leave it out for a typed-answer question.

              answer       Multiple choice: the text of the correct choice
                           (or its position, counting from 0). Give a list
                           when several choices are correct; the question
                           then says "Select all that apply".
                           Typed answer: the expected answer, or a list of
                           answers that all count as correct.

              accept       Optional. More typed answers to accept.

              hint         Optional. One hint, or use "hints" with a list
                           to reveal them one at a time.

              explanation  Optional. Shown after the question is answered.

              shuffle      Optional. false keeps the choices in the order
                           written ("All of the above" does this on its own).

              multiSelect  Optional. true shows "Select all that apply"
                           even when only one choice is correct.

            TYPED ANSWERS are checked ignoring capitals, spacing, accents,
            most punctuation, and a leading "the", "a" or "an". With
            "Accept small typos" on, a one-letter slip in a longer answer
            still counts (never for answers that contain numbers).

            ALSO ALLOWED: // comments, trailing commas, and a file that is
            just a list of questions: [ { ... }, { ... } ]
            """;

    static String shortcuts() {
        String mod = Ui.isMac() ? "Cmd" : "Ctrl";
        StringBuilder text = new StringBuilder("WHILE ANSWERING\n\n");
        line(text, "A, B, C ...  or  1, 2, 3 ...", "Pick a choice");
        line(text, "Up / Down", "Move the selection");
        line(text, "Enter", "Submit, then go to the next question");
        line(text, "?", "Show a hint (multiple choice)");
        line(text, mod + " + Shift + H", "Show a hint (any question)");
        text.append("\nANYWHERE\n\n");
        line(text, mod + " + O", "Open quiz files");
        line(text, mod + " + R", "Restart the quiz");
        return text.toString();
    }

    private static void line(StringBuilder text, String keys, String action) {
        text.append(String.format("  %-30s %s", keys, action)).append('\n');
    }
}

package quizapp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/** One run through a set of questions: their order, the answers given, and the score. */
final class Session {

    /**
     * How a question was answered.
     *
     * @param picked CHOICE: indexes into the question's choices that were selected
     * @param typed  TEXT: what was typed (null if the answer was revealed)
     */
    record Outcome(boolean correct, boolean revealed, boolean closeMatch, Set<Integer> picked, String typed) {
    }

    /** A question as presented in this session. */
    static final class Item {
        private final Question question;
        private final int[] order; // display position -> index into question.choices()
        private Outcome outcome;
        private int hintsShown;

        Item(Question question, int[] order) {
            this.question = question;
            this.order = order;
        }

        Question question() {
            return question;
        }

        int choiceAt(int position) {
            return order[position];
        }

        int positionOf(int choice) {
            for (int p = 0; p < order.length; p++) {
                if (order[p] == choice) {
                    return p;
                }
            }
            return -1;
        }

        Outcome outcome() {
            return outcome;
        }

        void setOutcome(Outcome outcome) {
            this.outcome = outcome;
        }

        int hintsShown() {
            return hintsShown;
        }

        void showNextHint() {
            hintsShown = Math.min(hintsShown + 1, question.hints().size());
        }
    }

    private final Quiz quiz;
    private final String title;
    private final List<Item> items = new ArrayList<>();
    private final boolean multipleSources;
    private int position;

    Session(Quiz quiz, String title, List<Question> questions, boolean shuffleQuestions, boolean shuffleChoices) {
        this.quiz = quiz;
        this.title = title;
        Random random = new Random();
        List<Question> list = new ArrayList<>(questions);
        if (shuffleQuestions) {
            Collections.shuffle(list, random);
        }
        for (Question q : list) {
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < q.choices().size(); i++) {
                order.add(i);
            }
            if (shuffleChoices && q.shuffleable()) {
                Collections.shuffle(order, random);
            }
            items.add(new Item(q, order.stream().mapToInt(Integer::intValue).toArray()));
        }
        multipleSources = list.stream().map(Question::source).distinct().count() > 1;
    }

    Quiz quiz() {
        return quiz;
    }

    String title() {
        return title;
    }

    int size() {
        return items.size();
    }

    int position() {
        return position;
    }

    Item current() {
        return items.get(position);
    }

    Item item(int index) {
        return items.get(index);
    }

    boolean hasNext() {
        return position + 1 < items.size();
    }

    void advance() {
        if (hasNext()) {
            position++;
        }
    }

    /** True when the questions came from more than one file. */
    boolean multipleSources() {
        return multipleSources;
    }

    int answeredCount() {
        return (int) items.stream().filter(i -> i.outcome != null).count();
    }

    int correctCount() {
        return (int) items.stream().filter(i -> i.outcome != null && i.outcome.correct()).count();
    }

    int hintsUsed() {
        return (int) items.stream().filter(i -> i.outcome != null && i.hintsShown > 0).count();
    }

    boolean finished() {
        return answeredCount() == items.size();
    }

    /** Answered questions that were wrong, in the order they were asked. */
    List<Item> missed() {
        return items.stream().filter(i -> i.outcome != null && !i.outcome.correct()).toList();
    }

    int indexOf(Item item) {
        return items.indexOf(item);
    }

    /** The correct answer as display text (one line per correct choice). */
    static String correctText(Question q) {
        if (!q.isChoice()) {
            return q.accepted().get(0);
        }
        return bulleted(q.correct().stream().map(i -> q.choices().get(i)).toList());
    }

    /** What the user answered, as display text. */
    static String givenText(Item item) {
        Outcome o = item.outcome();
        if (o == null || o.revealed()) {
            return "No answer (revealed)";
        }
        Question q = item.question();
        if (!q.isChoice()) {
            return o.typed();
        }
        return bulleted(o.picked().stream().sorted().map(i -> q.choices().get(i)).toList());
    }

    private static String bulleted(List<String> lines) {
        if (lines.size() == 1) {
            return lines.get(0);
        }
        return lines.stream().map(s -> "• " + s).collect(Collectors.joining("\n"));
    }
}

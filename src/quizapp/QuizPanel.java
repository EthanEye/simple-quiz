package quizapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** Asks one question at a time and marks each answer right or wrong as soon as it's submitted. */
final class QuizPanel extends JPanel {

    private final MainWindow app;
    private final Settings settings;

    private final JLabel titleLabel = Ui.label("", 14f, Font.BOLD, Theme.TEXT);
    private final JLabel statusLabel = Ui.label("", 13f, Font.PLAIN, Theme.MUTED);
    private final ProgressStrip strip = new ProgressStrip();
    private final ScrollColumn body = new ScrollColumn(0);
    private final JScrollPane scroller;

    final Action hintAction = Ui.action("Hint", this::showHint);
    final Action revealAction = Ui.action("Show Answer", () -> submit(true));
    final Action endAction = Ui.action("End Quiz", this::endQuiz);
    private final Action primaryAction = Ui.action("Submit", this::primary);
    private final JButton primaryButton = new JButton(primaryAction);

    private Session session;
    private boolean answered;
    private final List<ChoiceCard> cards = new ArrayList<>();
    private final Set<Integer> selected = new TreeSet<>(); // display positions
    private JTextField answerField;
    private RoundBox answerBox;
    private Column hintList;
    private Column hintHolder;
    private RoundBox feedbackBox;
    private Column feedbackHolder;

    QuizPanel(MainWindow app, Settings settings) {
        super(new BorderLayout());
        this.app = app;
        this.settings = settings;
        setBackground(Theme.BACKGROUND);
        setFocusable(true);

        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(Theme.SURFACE);
        header.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        header.add(titleLabel, BorderLayout.CENTER);
        header.add(statusLabel, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout());
        top.add(header, BorderLayout.CENTER);
        top.add(strip, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        body.maxContentWidth(760);
        body.setBorder(BorderFactory.createEmptyBorder(28, 28, 40, 28));
        scroller = Ui.scroller(body);
        add(scroller, BorderLayout.CENTER);

        // Keep the main button the same width whether it says Submit, Next or See Results.
        primaryButton.setText("See Results");
        Dimension size = primaryButton.getPreferredSize();
        size.width += 16;
        primaryButton.setPreferredSize(size);
        primaryButton.setMinimumSize(size);
        primaryButton.setMaximumSize(size);
        primaryButton.setText("Submit");

        JPanel footer = new JPanel();
        footer.setLayout(new BoxLayout(footer, BoxLayout.X_AXIS));
        footer.setBackground(Theme.SURFACE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)));
        footer.add(Ui.secondaryButton(hintAction));
        footer.add(Box.createHorizontalStrut(8));
        footer.add(Ui.secondaryButton(revealAction));
        footer.add(Box.createHorizontalGlue());
        footer.add(Ui.secondaryButton(endAction));
        footer.add(Box.createHorizontalStrut(8));
        footer.add(primaryButton);
        add(footer, BorderLayout.SOUTH);

        installKeys();
        deactivate();
    }

    JButton primaryButton() {
        return primaryButton;
    }

    void start(Session session) {
        this.session = session;
        titleLabel.setText(session.title());
        showQuestion();
    }

    /** Called when another screen is shown, so the Quiz menu items switch off. */
    void deactivate() {
        session = null;
        hintAction.setEnabled(false);
        revealAction.setEnabled(false);
        endAction.setEnabled(false);
    }

    /** True while a quiz has answers that would be lost by leaving it. */
    boolean inProgress() {
        return session != null && session.answeredCount() > 0 && !session.finished();
    }

    // ----- building a question -------------------------------------------------------------------

    private void showQuestion() {
        Session.Item item = session.current();
        Question q = item.question();
        answered = false;
        selected.clear();
        cards.clear();
        answerField = null;
        body.removeAll();

        String meta = "QUESTION " + (session.position() + 1) + " OF " + session.size();
        if (session.multipleSources()) {
            meta += "   ·   " + q.source();
        }
        body.add(Ui.wrap(meta, 12f, Font.BOLD, Theme.MUTED));
        body.add(Ui.space(10));
        body.add(Ui.wrap(q.prompt(), 20f, Font.BOLD, Theme.TEXT).lineSpacing(1.25f));
        body.add(Ui.space(8));
        body.add(Ui.wrap(instructions(q), 13f, Font.PLAIN, Theme.MUTED));
        body.add(Ui.space(18));

        if (q.isChoice()) {
            Column list = new Column(10);
            for (int p = 0; p < q.choices().size(); p++) {
                int position = p;
                ChoiceCard card = new ChoiceCard(Ui.keyLabel(p), q.choices().get(item.choiceAt(p)),
                        q.multiSelect(), () -> pick(position));
                cards.add(card);
                list.add(card);
            }
            body.add(list);
        } else {
            answerField = new JTextField();
            answerField.setFont(Theme.font(17f, Font.PLAIN));
            answerField.setForeground(Theme.TEXT);
            answerField.setOpaque(false);
            answerField.setBorder(BorderFactory.createEmptyBorder());
            answerField.getDocument().addDocumentListener(Ui.onChange(this::updateActions));
            answerBox = new RoundBox(0, 12, 16, Theme.SURFACE, Theme.LINE_STRONG).lineWidth(2f);
            answerBox.add(answerField);
            answerBox.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
            answerBox.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    answerField.requestFocusInWindow(); // clicks on the padding focus the field too
                }
            });
            answerField.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    if (!answered) {
                        answerBox.setColors(Theme.SURFACE, Theme.ACCENT);
                    }
                }

                @Override
                public void focusLost(FocusEvent e) {
                    if (!answered) {
                        answerBox.setColors(Theme.SURFACE, Theme.LINE_STRONG);
                    }
                }
            });
            body.add(answerBox);
        }

        hintList = new Column(8);
        RoundBox hintBox = new RoundBox(8, 14, 18, Theme.HINT_SOFT, Theme.HINT_LINE);
        hintBox.add(Ui.wrap("HINT", 11.5f, Font.BOLD, Theme.HINT));
        hintBox.add(hintList);
        hintHolder = Ui.margin(hintBox, 18);
        body.add(hintHolder);
        showHints(item);

        feedbackBox = new RoundBox(12, 16, 18, Theme.SURFACE, Theme.LINE).lineWidth(1.6f);
        feedbackHolder = Ui.margin(feedbackBox, 18);
        feedbackHolder.setVisible(false);
        body.add(feedbackHolder);

        updateHeader();
        updateActions();
        body.revalidate();
        body.repaint();
        SwingUtilities.invokeLater(() -> {
            body.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
            if (answerField != null) {
                answerField.requestFocusInWindow();
            } else {
                requestFocusInWindow();
            }
        });
    }

    private static String instructions(Question q) {
        String hint = q.hints().isEmpty() ? "" : " Press ? for a hint.";
        if (!q.isChoice()) {
            return "Type your answer, then press Enter.";
        }
        int n = Math.min(q.choices().size(), 26);
        String keys = "A–" + Ui.keyLabel(n - 1);
        if (q.multiSelect()) {
            return "Select all that apply. Press " + keys + " to toggle, then Enter to submit." + hint;
        }
        return "Choose one answer. Press " + keys + " to pick, then Enter to submit." + hint;
    }

    // ----- answering -----------------------------------------------------------------------------

    void pick(int position) {
        if (session == null || answered || position >= cards.size()) {
            return;
        }
        if (session.current().question().multiSelect()) {
            if (!selected.remove(position)) {
                selected.add(position);
            }
        } else {
            selected.clear();
            selected.add(position);
        }
        for (int p = 0; p < cards.size(); p++) {
            cards.get(p).setState(selected.contains(p) ? ChoiceCard.State.SELECTED : ChoiceCard.State.IDLE);
        }
        updateActions();
    }

    private void move(int delta) {
        if (session == null || answered || cards.isEmpty() || session.current().question().multiSelect()) {
            return;
        }
        int current = selected.isEmpty() ? (delta > 0 ? -1 : cards.size()) : selected.iterator().next();
        int next = Math.max(0, Math.min(cards.size() - 1, current + delta));
        pick(next);
        scrollTo(cards.get(next));
    }

    void showHint() {
        if (session == null || answered) {
            return;
        }
        Session.Item item = session.current();
        if (item.hintsShown() >= item.question().hints().size()) {
            return;
        }
        item.showNextHint();
        showHints(item);
        updateActions();
        SwingUtilities.invokeLater(() -> scrollTo(hintHolder));
    }

    private void showHints(Session.Item item) {
        List<String> hints = item.question().hints();
        hintList.removeAll();
        for (int i = 0; i < item.hintsShown(); i++) {
            String text = hints.size() > 1 ? (i + 1) + ".  " + hints.get(i) : hints.get(i);
            hintList.add(Ui.wrap(text, 14.5f, Font.PLAIN, Theme.TEXT));
        }
        hintHolder.setVisible(item.hintsShown() > 0);
        body.revalidate();
        body.repaint();
    }

    /** Marks the current question. {@code reveal} gives up and shows the answer (counts as wrong). */
    void submit(boolean reveal) {
        if (session == null || answered) {
            return;
        }
        Session.Item item = session.current();
        Question q = item.question();
        Session.Outcome outcome;
        if (q.isChoice()) {
            Set<Integer> picked = new TreeSet<>();
            for (int p : selected) {
                picked.add(item.choiceAt(p));
            }
            if (!reveal && picked.isEmpty()) {
                return;
            }
            if (reveal) {
                picked.clear();
            }
            boolean correct = !reveal && picked.equals(q.correct());
            outcome = new Session.Outcome(correct, reveal, false, Set.copyOf(picked), null);
        } else {
            String typed = answerField.getText().strip();
            if (!reveal && typed.isEmpty()) {
                return;
            }
            AnswerChecker.Match match = reveal
                    ? AnswerChecker.Match.NONE
                    : AnswerChecker.check(typed, q.accepted(), settings.allowTypos);
            boolean correct = match != AnswerChecker.Match.NONE;
            outcome = new Session.Outcome(correct, reveal, match == AnswerChecker.Match.CLOSE, Set.of(),
                    reveal ? null : typed);
            answerField.setEditable(false);
            if (reveal) {
                answerBox.setColors(Theme.SURFACE, Theme.LINE);
            } else {
                answerBox.setColors(correct ? Theme.GOOD_SOFT : Theme.BAD_SOFT, correct ? Theme.GOOD : Theme.BAD);
            }
        }
        item.setOutcome(outcome);
        answered = true;

        if (q.isChoice()) {
            for (int p = 0; p < cards.size(); p++) {
                int choice = item.choiceAt(p);
                boolean isCorrect = q.correct().contains(choice);
                boolean wasPicked = outcome.picked().contains(choice);
                cards.get(p).setState(wasPicked
                        ? (isCorrect ? ChoiceCard.State.RIGHT : ChoiceCard.State.WRONG)
                        : (isCorrect ? ChoiceCard.State.MISSED : ChoiceCard.State.DIMMED));
                cards.get(p).setInteractive(false);
            }
        }
        showFeedback(item, outcome);
        updateHeader();
        updateActions();
        SwingUtilities.invokeLater(() -> {
            scrollTo(feedbackHolder);
            if (answerField == null) {
                requestFocusInWindow();
            }
        });
    }

    private void showFeedback(Session.Item item, Session.Outcome o) {
        Question q = item.question();
        boolean good = o.correct();
        Color tone = good ? Theme.GOOD : Theme.BAD;
        feedbackBox.removeAll();
        feedbackBox.setColors(good ? Theme.GOOD_SOFT : Theme.BAD_SOFT, tone);
        String headline = good
                ? (o.closeMatch() ? "Correct (close enough)" : "Correct!")
                : (o.revealed() ? "Answer revealed" : "Incorrect");
        feedbackBox.add(Ui.wrap(headline, 18f, Font.BOLD, tone));

        if (q.isChoice()) {
            if (!good) {
                List<String> keys = q.correct().stream().map(item::positionOf).sorted().map(Ui::keyLabel).toList();
                String text = keys.size() == 1
                        ? "The correct answer is " + keys.get(0) + "."
                        : "The correct answers are " + joinWords(keys) + ".";
                if (q.multiSelect() && !o.revealed()) {
                    long right = o.picked().stream().filter(q.correct()::contains).count();
                    long wrong = o.picked().size() - right;
                    text += " You picked " + right + " of " + q.correct().size() + " correct"
                            + (wrong > 0 ? " and " + wrong + " wrong." : ".");
                }
                feedbackBox.add(Ui.wrap(text, 15f, Font.PLAIN, Theme.TEXT));
            }
        } else if (!good) {
            feedbackBox.add(Ui.labeled("Correct answer", q.accepted().get(0), Theme.TEXT));
            if (q.accepted().size() > 1) {
                List<String> others = q.accepted().subList(1, q.accepted().size());
                feedbackBox.add(Ui.labeled("Also accepted", String.join(", ", others), Theme.MUTED));
            }
        } else if (o.closeMatch()) {
            feedbackBox.add(Ui.labeled("Exact answer", q.accepted().get(0), Theme.TEXT));
        }
        if (q.explanation() != null) {
            feedbackBox.add(Ui.labeled("Explanation", q.explanation(), Theme.TEXT));
        }
        feedbackHolder.setVisible(true);
        body.revalidate();
        body.repaint();
    }

    /** Submit, then Next, then See Results on the last question. */
    void primary() {
        if (session == null) {
            return;
        }
        if (!answered) {
            submit(false);
        } else if (session.hasNext()) {
            session.advance();
            showQuestion();
        } else {
            app.showResults(session);
        }
    }

    private void endQuiz() {
        if (session == null) {
            return;
        }
        int n = session.answeredCount();
        if (n == 0) {
            if (Ui.confirm(this, "End Quiz", "End this quiz and go back to the start screen?", "End Quiz")) {
                app.showHome();
            }
        } else if (Ui.confirm(this, "End Quiz", "End the quiz now and see results for the "
                + Ui.plural(n, "question") + " you answered?", "See Results")) {
            app.showResults(session);
        }
    }

    // ----- state of the header and buttons --------------------------------------------------------

    private void updateHeader() {
        statusLabel.setText("Question " + (session.position() + 1) + " of " + session.size()
                + "      Score " + session.correctCount() + " / " + session.answeredCount());
        strip.repaint();
    }

    private void updateActions() {
        if (session == null) {
            return;
        }
        Session.Item item = session.current();
        Question q = item.question();
        boolean hasInput = q.isChoice()
                ? !selected.isEmpty()
                : answerField != null && !answerField.getText().isBlank();
        primaryAction.putValue(Action.NAME, !answered ? "Submit" : session.hasNext() ? "Next" : "See Results");
        primaryAction.setEnabled(answered || hasInput);

        int hints = q.hints().size();
        hintAction.putValue(Action.NAME,
                hints > 1 ? "Hint " + Math.min(item.hintsShown() + 1, hints) + "/" + hints : "Hint");
        hintAction.putValue(Action.SHORT_DESCRIPTION, hints == 0 ? "This question has no hint" : null);
        hintAction.setEnabled(!answered && item.hintsShown() < hints);
        revealAction.setEnabled(!answered);
        endAction.setEnabled(true);
    }

    // ----- keyboard ------------------------------------------------------------------------------

    private void installKeys() {
        InputMap keys = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        ActionMap actions = getActionMap();
        for (int i = 0; i < 26; i++) {
            int position = i;
            actions.put("pick" + i, choiceKey(() -> pick(position)));
            keys.put(KeyStroke.getKeyStroke((char) ('a' + i)), "pick" + i);
            keys.put(KeyStroke.getKeyStroke((char) ('A' + i)), "pick" + i);
        }
        for (int i = 0; i < 9; i++) {
            keys.put(KeyStroke.getKeyStroke((char) ('1' + i)), "pick" + i);
        }
        actions.put("up", choiceKey(() -> move(-1)));
        actions.put("down", choiceKey(() -> move(1)));
        actions.put("hint", choiceKey(this::showHint));
        keys.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "up");
        keys.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "down");
        keys.put(KeyStroke.getKeyStroke('?'), "hint");
    }

    /**
     * Letter and number keys only act on unanswered multiple-choice questions. On typed-answer
     * questions the action reports itself disabled, so the key reaches the text field instead.
     */
    private Action choiceKey(Runnable run) {
        return new AbstractAction() {
            @Override
            public boolean isEnabled() {
                return session != null && !answered && answerField == null && isShowing();
            }

            @Override
            public void actionPerformed(ActionEvent e) {
                int modifiers = ActionEvent.CTRL_MASK | ActionEvent.META_MASK | ActionEvent.ALT_MASK;
                if ((e.getModifiers() & modifiers) == 0) {
                    run.run();
                }
            }
        };
    }

    // ----- helpers -------------------------------------------------------------------------------

    private static void scrollTo(JComponent c) {
        c.scrollRectToVisible(new Rectangle(0, 0, c.getWidth(), c.getHeight()));
    }

    private static String joinWords(List<String> words) {
        if (words.size() <= 2) {
            return String.join(" and ", words);
        }
        return String.join(", ", words.subList(0, words.size() - 1)) + ", and " + words.get(words.size() - 1);
    }

    /** A thin bar under the header: one segment per question, green or red once answered. */
    private final class ProgressStrip extends JComponent {
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(100, 5);
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            g.setColor(Theme.TRACK);
            g.fillRect(0, 0, w, h);
            if (session == null) {
                return;
            }
            int n = session.size();
            boolean gaps = w / Math.max(1, n) >= 8;
            for (int i = 0; i < n; i++) {
                Session.Outcome o = session.item(i).outcome();
                Color c = o != null ? (o.correct() ? Theme.GOOD : Theme.BAD)
                        : i == session.position() ? Theme.ACCENT : null;
                if (c == null) {
                    continue;
                }
                int x0 = (int) ((long) i * w / n);
                int x1 = (int) ((long) (i + 1) * w / n);
                g.setColor(c);
                g.fillRect(x0, 0, Math.max(1, x1 - x0 - (gaps ? 2 : 0)), h);
            }
        }
    }
}

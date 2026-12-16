package quizapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** The score at the end of a quiz, plus a review of every question that was missed. */
final class ResultsPanel extends JPanel {

    private final MainWindow app;
    private final ScrollColumn content = new ScrollColumn(0);
    private JButton defaultButton;

    ResultsPanel(MainWindow app) {
        super(new BorderLayout());
        this.app = app;
        setBackground(Theme.BACKGROUND);
        content.maxContentWidth(760);
        content.setBorder(BorderFactory.createEmptyBorder(36, 28, 48, 28));
        add(Ui.scroller(content), BorderLayout.CENTER);
    }

    /** The button Enter should press: Retry Missed if anything was missed, else Restart. */
    JButton defaultButton() {
        return defaultButton;
    }

    void show(Session s) {
        content.removeAll();
        int answered = s.answeredCount();
        int correct = s.correctCount();
        int percent = answered == 0 ? 0 : Math.round(100f * correct / answered);
        Color tone = answered == 0 ? Theme.MUTED
                : percent >= 80 ? Theme.GOOD
                : percent >= 60 ? Theme.HINT
                : Theme.BAD;

        content.add(Ui.wrap("RESULTS", 12f, Font.BOLD, Theme.MUTED));
        content.add(Ui.space(6));
        content.add(Ui.wrap(s.title(), 17f, Font.BOLD, Theme.TEXT));
        content.add(Ui.space(14));
        content.add(Ui.row(new ScoreLine(correct + " / " + answered, percent + "%", tone)));
        content.add(Ui.space(6));

        List<String> facts = new ArrayList<>();
        facts.add(correct + " correct");
        facts.add((answered - correct) + " wrong");
        if (s.hintsUsed() > 0) {
            facts.add("hints used on " + Ui.plural(s.hintsUsed(), "question"));
        }
        if (answered < s.size()) {
            facts.add("ended early (" + answered + " of " + s.size() + " answered)");
        }
        content.add(Ui.wrap(String.join("   ·   ", facts), 14f, Font.PLAIN, Theme.MUTED));
        content.add(Ui.space(22));

        List<Session.Item> missed = s.missed();
        JButton retry = new JButton("Retry Missed (" + missed.size() + ")");
        retry.addActionListener(e -> app.retryMissed(s));
        JButton restart = new JButton("Restart Quiz");
        restart.addActionListener(e -> app.start(s.quiz()));
        JButton home = new JButton("Start Screen");
        home.addActionListener(e -> app.showHome());
        content.add(missed.isEmpty() ? Ui.row(restart, home) : Ui.row(retry, restart, home));
        defaultButton = missed.isEmpty() ? restart : retry;

        content.add(Ui.space(36));
        if (missed.isEmpty()) {
            content.add(Ui.wrap(answered == 0 ? "No questions were answered." : "Perfect score. Nothing to review.",
                    17f, Font.BOLD, Theme.TEXT));
        } else {
            content.add(Ui.wrap("Review what you missed", 18f, Font.BOLD, Theme.TEXT));
            for (Session.Item item : missed) {
                content.add(Ui.space(12));
                content.add(reviewCard(s, item));
            }
        }
        content.revalidate();
        content.repaint();
        SwingUtilities.invokeLater(() -> content.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
    }

    private static Component reviewCard(Session s, Session.Item item) {
        Question q = item.question();
        RoundBox box = new RoundBox(10, 16, 18, Theme.SURFACE, Theme.LINE);
        String meta = "QUESTION " + (s.indexOf(item) + 1);
        if (s.multipleSources()) {
            meta += "   ·   " + q.source();
        }
        box.add(Ui.wrap(meta, 11.5f, Font.BOLD, Theme.MUTED));
        box.add(Ui.wrap(q.prompt(), 15.5f, Font.BOLD, Theme.TEXT).lineSpacing(1.25f));
        box.add(Ui.labeled("Your answer", Session.givenText(item), Theme.BAD));
        box.add(Ui.labeled("Correct answer", Session.correctText(q), Theme.GOOD));
        if (q.explanation() != null) {
            box.add(Ui.labeled("Explanation", q.explanation(), Theme.TEXT));
        }
        return box;
    }

    /** "34 / 40" in large type followed by "85%", sharing one baseline. */
    private static final class ScoreLine extends JComponent {
        private static final int GAP = 14;
        private final String score;
        private final String percent;
        private final Color tone;
        private final Font big = Theme.font(46f, Font.BOLD);
        private final Font small = Theme.font(24f, Font.BOLD);

        ScoreLine(String score, String percent, Color tone) {
            this.score = score;
            this.percent = percent;
            this.tone = tone;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics b = getFontMetrics(big);
            FontMetrics s = getFontMetrics(small);
            return new Dimension(b.stringWidth(score) + GAP + s.stringWidth(percent) + 2,
                    b.getAscent() + b.getDescent());
        }

        // BoxLayout aligns a row using its children's minimum sizes, so they must match.
        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                Ui.textQuality(g2);
                FontMetrics b = getFontMetrics(big);
                int baseline = b.getAscent();
                g2.setFont(big);
                g2.setColor(Theme.TEXT);
                g2.drawString(score, 0, baseline);
                g2.setFont(small);
                g2.setColor(tone);
                g2.drawString(percent, b.stringWidth(score) + GAP, baseline);
            } finally {
                g2.dispose();
            }
        }
    }
}

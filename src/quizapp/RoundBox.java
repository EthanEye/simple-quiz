package quizapp;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import javax.swing.BorderFactory;
import javax.swing.SwingUtilities;

/** A {@link Column} drawn as a rounded, filled and outlined box. Can be made clickable. */
class RoundBox extends Column {

    private static final int ARC = 16;

    private Color fill;
    private Color line;
    private float lineWidth = 1.2f;
    private boolean dashed;
    private boolean hover;
    private Color hoverFill;
    private Color hoverLine;

    RoundBox(int gap, int padVertical, int padHorizontal, Color fill, Color line) {
        super(gap);
        this.fill = fill;
        this.line = line;
        setBorder(BorderFactory.createEmptyBorder(padVertical, padHorizontal, padVertical, padHorizontal));
    }

    void setColors(Color fill, Color line) {
        this.fill = fill;
        this.line = line;
        repaint();
    }

    RoundBox lineWidth(float width) {
        lineWidth = width;
        repaint();
        return this;
    }

    RoundBox dashed(boolean dashed) {
        this.dashed = dashed;
        repaint();
        return this;
    }

    /** Runs {@code action} when the box is clicked, with a hover highlight and a hand cursor. */
    RoundBox clickable(Runnable action, Color hoverFill, Color hoverLine) {
        this.hoverFill = hoverFill;
        this.hoverLine = hoverLine;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            private boolean pressed;

            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                pressed = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                pressed = SwingUtilities.isLeftMouseButton(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                boolean fire = pressed && contains(e.getPoint());
                pressed = false;
                if (fire) {
                    action.run();
                }
            }
        });
        return this;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            Ui.smooth(g2);
            float half = lineWidth / 2f;
            RoundRectangle2D shape = new RoundRectangle2D.Float(
                    half, half, getWidth() - lineWidth, getHeight() - lineWidth, ARC, ARC);
            Color f = hover && hoverFill != null ? hoverFill : fill;
            Color l = hover && hoverLine != null ? hoverLine : line;
            if (f != null) {
                g2.setColor(f);
                g2.fill(shape);
            }
            if (l != null) {
                g2.setColor(l);
                g2.setStroke(dashed
                        ? new BasicStroke(lineWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                                new float[] {6f, 5f}, 0f)
                        : new BasicStroke(lineWidth));
                g2.draw(shape);
            }
        } finally {
            g2.dispose();
        }
    }
}

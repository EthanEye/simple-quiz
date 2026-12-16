package quizapp;

import java.awt.Dimension;
import java.awt.Rectangle;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;

/** A {@link Column} for use inside a scroll pane: it always matches the viewport's width. */
final class ScrollColumn extends Column implements Scrollable {

    ScrollColumn(int gap) {
        super(gap);
    }

    private int viewportWidth() {
        return getParent() instanceof JViewport vp && vp.getWidth() > 0 ? vp.getWidth() : 760;
    }

    @Override
    public Dimension getPreferredSize() {
        int width = viewportWidth();
        return new Dimension(width, heightForWidth(width));
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 20;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        int size = orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
        return Math.max(20, size - 40);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport vp && vp.getHeight() > heightForWidth(vp.getWidth());
    }
}

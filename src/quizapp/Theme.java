package quizapp;

import java.awt.Color;
import java.awt.Font;
import javax.swing.UIManager;

/** Colors and fonts shared by every screen. */
final class Theme {

    static final Color BACKGROUND = new Color(0xF3F4F6);
    static final Color SURFACE = Color.WHITE;
    static final Color SURFACE_HOVER = new Color(0xF7F9FC);
    static final Color LINE = new Color(0xD9DDE3);
    static final Color LINE_STRONG = new Color(0xAEB6C1);
    static final Color TEXT = new Color(0x1F2328);
    static final Color MUTED = new Color(0x5E6772);
    static final Color FAINT = new Color(0x9BA3AD);
    static final Color BADGE = new Color(0xECEFF3);
    static final Color TRACK = new Color(0xE3E6EA);

    static final Color ACCENT = new Color(0x2563EB);
    static final Color ACCENT_SOFT = new Color(0xEAF1FF);

    static final Color GOOD = new Color(0x1A7F37);
    static final Color GOOD_SOFT = new Color(0xE7F5EC);
    static final Color BAD = new Color(0xCF222E);
    static final Color BAD_SOFT = new Color(0xFDEDED);
    static final Color HINT = new Color(0x8A5A00);
    static final Color HINT_SOFT = new Color(0xFFF7E1);
    static final Color HINT_LINE = new Color(0xEBCD82);

    private static Font base;

    private Theme() {
    }

    /** The platform's UI font (Segoe UI on Windows, the system font on macOS) at the given size. */
    static Font font(float size, int style) {
        if (base == null) {
            Font f = UIManager.getFont("Label.font");
            base = f != null ? f : new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        }
        return base.deriveFont(style, size);
    }
}

package ma.tawkit.ui.user.hadith;
// PEN-V2

import ma.tawkit.ui.theme.ThemeManager;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.geom.Rectangle2D;

public class SelectableText extends JTextPane {

    private static final Color PEN = new Color(255, 196, 0, 120);   // yellow highlighter

    public SelectableText() {
        setEditable(false);
        setOpaque(false);
        setBorder(null);
        setAlignmentX(Component.CENTER_ALIGNMENT);
        setSelectionColor(ThemeManager.getColor("primary"));
        setSelectedTextColor(Color.WHITE);
        // changing the text must not scroll the page
        ((DefaultCaret) getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
    }

    public void setContent(String text, Font f, Color c, boolean rtl, int width) {
        getHighlighter().removeAllHighlights();
        getDocument().putProperty("i18n", Boolean.TRUE);
        setComponentOrientation(rtl ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT);
        setText(text);

        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setAlignment(a, StyleConstants.ALIGN_CENTER);
        StyleConstants.setFontFamily(a, f.getFamily());
        StyleConstants.setFontSize(a, f.getSize());
        StyleConstants.setBold(a, f.isBold());
        StyleConstants.setItalic(a, f.isItalic());
        StyleConstants.setForeground(a, c);
        StyledDocument d = getStyledDocument();
        d.setParagraphAttributes(0, d.getLength(), a, false);
        d.setCharacterAttributes(0, d.getLength(), a, false);

        // compute the wrapped height at a fixed width, then freeze it
        setPreferredSize(null);
        setSize(width, Short.MAX_VALUE);
        Dimension pref = new Dimension(width, getPreferredSize().height);
        setPreferredSize(pref);
        setMaximumSize(pref);
    }

    /** The text exactly as positions are counted (getText() adds extra characters on Windows). */
    String plainText() {
        try {
            return getDocument().getText(0, getDocument().getLength());
        } catch (BadLocationException e) {
            return "";
        }
    }

    /** Position of the character under the mouse, or -1 when the click is not on the text. */
    int positionAt(Point p) {
        int pos = viewToModel2D(p);
        try {
            Rectangle2D r = modelToView2D(pos);
            boolean near = p.y >= r.getY() && p.y <= r.getMaxY() && Math.abs(p.x - r.getX()) < 40;
            return near ? pos : -1;
        } catch (BadLocationException e) {
            return -1;
        }
    }

    /** Letters and the signs attached to them (Arabic vowels included). */
    private static boolean isWordChar(char c) {
        int type = Character.getType(c);
        return Character.isLetter(c) || c == '-'
                || type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK || type == Character.FORMAT;
    }

    /** Widens a selection (one word or a sentence) to whole words: {start, end}, or null. */
    static int[] wordBounds(String text, int start, int end) {
        while (start < end && !isWordChar(text.charAt(start))) start++;
        while (end > start && !isWordChar(text.charAt(end - 1))) end--;
        while (start > 0 && start <= text.length() && isWordChar(text.charAt(start - 1))) start--;
        while (end < text.length() && isWordChar(text.charAt(end))) end++;
        return start < end ? new int[]{start, end} : null;
    }

    /** The highlighted part containing this position: {start, end}, or null. */
    int[] highlightAt(int pos) {
        for (Highlighter.Highlight h : getHighlighter().getHighlights()) {
            if (pos >= h.getStartOffset() && pos < h.getEndOffset()) {
                return new int[]{h.getStartOffset(), h.getEndOffset()};
            }
        }
        return null;
    }

    /** Marks the text with the yellow pen (earlier marks stay) and removes the blue selection. */
    void highlight(int start, int end) {
        try {
            boolean already = false;
            for (Highlighter.Highlight h : getHighlighter().getHighlights()) {
                already |= h.getStartOffset() == start && h.getEndOffset() == end;
            }
            if (!already) {
                getHighlighter().addHighlight(start, end, new DefaultHighlighter.DefaultHighlightPainter(PEN));
            }
        } catch (BadLocationException e) {
            System.err.println("Surlignage impossible : " + e.getMessage());
        }
        select(end, end);
        repaintParent();
    }

    void clearHighlights() {
        getHighlighter().removeAllHighlights();
        repaintParent();
    }

    private void repaintParent() {
        Container parent = getParent();      // transparent component: repaint what is behind too
        if (parent != null) parent.repaint(); else repaint();
    }
}
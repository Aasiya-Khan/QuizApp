package com.quizapp.gui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Font;

// One place for the fonts and spacing used by every screen.
// To make the whole app bigger or smaller, change the numbers here only.
final class Style {

    static final Font TITLE = baseFont().deriveFont(Font.BOLD, 22f);
    static final Font BODY = baseFont().deriveFont(16f);
    static final Font BIG = baseFont().deriveFont(Font.BOLD, 36f);   // the score on the result screen

    // Result screen colours: dark text on a light background of the same colour, easy to read.
    // Colour is never the only signal: right/wrong also get the symbols ✓ and ✗ (for colour-blind students).
    static final Color GREEN = new Color(0x1B7F3B);
    static final Color GREEN_BG = new Color(0xE3F4E8);
    static final Color RED = new Color(0xB3261E);
    static final Color RED_BG = new Color(0xFBE4E2);
    static final Color AMBER = new Color(0xA15C00);

    // S13 host screen: a calm grey page with white cards, one accent colour for the main action.
    static final Color ACCENT = new Color(0x1F4E79);
    static final Color PAGE = new Color(0xF3F5F8);
    static final Color MUTED = new Color(0x5B6670);
    static final Color AMBER_BG = new Color(0xFFF4E0);
    static final Font CAPTION = baseFont().deriveFont(Font.BOLD, 12f);   // small headings above a value
    static final Font SMALL = baseFont().deriveFont(14f);

    private Style() { }

    // A white card with rounded corners. "FlatLaf.style" is FlatLaf's way to style one component
    // (like a tiny CSS): arc = corner radius in pixels.
    static JPanel card() {
        JPanel card = new JPanel();
        card.putClientProperty("FlatLaf.style", "arc: 16; background: #FFFFFF");
        card.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        return card;
    }

    // The one most important button of a screen: filled with the accent colour.
    static JButton primary(String text) {
        JButton b = new JButton(text);
        b.setFont(BODY.deriveFont(Font.BOLD));
        b.putClientProperty("FlatLaf.style", "background: #1F4E79; foreground: #FFFFFF; borderWidth: 0; "
                + "focusedBackground: #2A6399; hoverBackground: #2A6399; arc: 10");
        return b;
    }

    // A normal button; danger = red text and outline for actions that stop or delete something.
    static JButton button(String text, boolean danger) {
        JButton b = new JButton(text);
        b.setFont(BODY);
        b.putClientProperty("FlatLaf.style", danger
                ? "foreground: #B3261E; borderColor: #B3261E; focusedBorderColor: #B3261E; arc: 10"
                : "arc: 10");
        return b;
    }

    // A small grey heading in capitals, e.g. "PHONES".
    static JLabel caption(String text) {
        JLabel l = new JLabel(text.toUpperCase());
        l.setFont(CAPTION);
        l.setForeground(MUTED);
        return l;
    }

    // Empty space around the edge of a screen.
    static Border padding() {
        return BorderFactory.createEmptyBorder(20, 24, 20, 24);
    }

    // Stops text like "List<String>" from being read as HTML tags inside an <html> label.
    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // The font FlatLaf uses, so our sizes match its style.
    private static Font baseFont() {
        return UIManager.getFont("Label.font");
    }
}

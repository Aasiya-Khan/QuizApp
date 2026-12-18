package com.quizapp.gui;

import javax.swing.BorderFactory;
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

    private Style() { }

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

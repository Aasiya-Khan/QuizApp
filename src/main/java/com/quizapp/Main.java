package com.quizapp;

import com.formdev.flatlaf.FlatLightLaf;
import com.quizapp.gui.Logo;
import com.quizapp.gui.QuizFrame;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        // Choose the look of every Swing component before any window is created.
        FlatLightLaf.setup();
        Logo.showInDock();
        // Swing must be started on its own thread (the Event Dispatch Thread).
        SwingUtilities.invokeLater(() -> new QuizFrame().setVisible(true));
    }
}

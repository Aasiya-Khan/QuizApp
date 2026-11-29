package com.quizapp;

import com.quizapp.gui.QuizFrame;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        // Swing must be started on its own thread (the Event Dispatch Thread).
        SwingUtilities.invokeLater(() -> new QuizFrame().setVisible(true));
    }
}

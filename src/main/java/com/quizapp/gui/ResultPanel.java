package com.quizapp.gui;

import com.quizapp.model.QuizResult;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

// Screen 4: the score, then back to the quiz list.
class ResultPanel extends JPanel {

    private final JLabel scoreLabel = new JLabel();
    private final JLabel noteLabel = new JLabel();

    ResultPanel(QuizFrame frame) {
        setLayout(new GridBagLayout());   // keeps everything centred
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(10, 10, 10, 10);
        c.gridx = 0;

        scoreLabel.setFont(scoreLabel.getFont().deriveFont(Font.BOLD, 28f));
        c.gridy = 0; add(scoreLabel, c);
        c.gridy = 1; add(noteLabel, c);

        JButton backButton = new JButton("Back to quizzes");
        c.gridy = 2; add(backButton, c);
        backButton.addActionListener(e -> frame.showQuizList());
    }

    void show(QuizResult result, boolean timeUp) {
        scoreLabel.setText("You scored " + result.getScore() + " / " + result.getTotal());
        noteLabel.setText(timeUp
                ? "Time ran out, so your answers were submitted automatically."
                : "Your answers have been saved.");
    }
}

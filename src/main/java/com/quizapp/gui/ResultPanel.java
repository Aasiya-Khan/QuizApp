package com.quizapp.gui;

import com.quizapp.model.Question;
import com.quizapp.model.QuizResult;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.Map;

// Screen 4: the big score, then the questions to review, then back to the quiz list.
class ResultPanel extends JPanel {

    private final JLabel scoreLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel noteLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel reviewLabel = new JLabel();   // the list of wrong answers (HTML)

    ResultPanel(QuizFrame frame) {
        setLayout(new BorderLayout(12, 12));
        setBorder(Style.padding());

        // Top: score and note, centred, one under the other.
        scoreLabel.setFont(Style.BIG);
        noteLabel.setFont(Style.BODY);
        JPanel top = new JPanel(new GridLayout(2, 1, 4, 4));
        top.add(scoreLabel);
        top.add(noteLabel);
        add(top, BorderLayout.NORTH);

        // Middle: the review list; scrolls if it is long.
        reviewLabel.setFont(Style.BODY);
        reviewLabel.setVerticalAlignment(SwingConstants.TOP);
        reviewLabel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        add(new JScrollPane(reviewLabel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.CENTER);   // long text wraps, never scrolls sideways

        // Bottom: back button.
        JButton backButton = new JButton("Back to quizzes");
        backButton.setFont(Style.BODY);
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(backButton);
        add(bottom, BorderLayout.SOUTH);
        backButton.addActionListener(e -> frame.showQuizList());
    }

    void show(QuizResult result, Map<Integer, Character> answers, boolean timeUp) {
        scoreLabel.setText("You scored " + result.getScore() + " / " + result.getTotal());
        noteLabel.setText(timeUp
                ? "Time ran out, so your answers were submitted automatically."
                : "Your answers have been saved.");

        // Build the review list as simple HTML: one block per wrong question.
        StringBuilder html = new StringBuilder("<html><body style='width:560px'>");
        if (result.getWrongQuestions().isEmpty()) {
            html.append("<b>Every answer was correct. Well done!</b>");
        } else {
            html.append("<b>Questions to review (").append(result.getWrongQuestions().size()).append("):</b><br><br>");
            for (Question q : result.getWrongQuestions()) {
                Character chosen = answers.get(q.getQuestionId());
                html.append("<b>").append(Style.escape(q.getQuestionText())).append("</b><br>");
                html.append("Your answer: ").append(chosen == null ? "<i>not answered</i>" : option(q, chosen)).append("<br>");
                if (result.isAnswersVisible()) {
                    html.append("Correct answer: ").append(option(q, q.getCorrectOption())).append("<br>");
                }
                html.append("<br>");
            }
            if (!result.isAnswersVisible()) {
                html.append("<i>The correct answers will be gone through after the quiz closes.</i>");
            }
        }
        reviewLabel.setText(html.append("</body></html>").toString());
    }

    // "B) const" for letter 'B'.
    private static String option(Question q, char letter) {
        String text;
        switch (Character.toUpperCase(letter)) {
            case 'A': text = q.getOptionA(); break;
            case 'B': text = q.getOptionB(); break;
            case 'C': text = q.getOptionC(); break;
            default:  text = q.getOptionD(); break;
        }
        return Character.toUpperCase(letter) + ") " + Style.escape(text);
    }
}

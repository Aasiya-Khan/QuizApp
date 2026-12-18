package com.quizapp.gui;

import com.quizapp.model.AnswerReview;
import com.quizapp.model.QuizResult;
import com.quizapp.service.QuizRules;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

// Screen 4: the score with a bar that fills up, a message, and a review of every question.
// Everything shown here (score, percent, message, right/wrong) comes ready-made from the Service.
class ResultPanel extends JPanel {

    private static final int ANIMATION_MS = 1000;   // the bar takes about 1 second to fill
    private static final int FRAME_MS = 15;         // redraw about 60 times a second

    private final JLabel scoreLabel = new JLabel();
    private final JProgressBar bar = new JProgressBar(0, 100);
    private final JLabel messageLabel = new JLabel();
    private final JLabel noteLabel = new JLabel();
    private final JLabel answersNoteLabel = new JLabel();   // "Correct answers will be shown after ..."
    private final JPanel reviewList = new JPanel();
    private final JScrollPane reviewScroll = new JScrollPane(reviewList);
    private final Timer animation = new Timer(FRAME_MS, e -> animate());

    private int targetPercent;
    private long animationStart;   // System.nanoTime() when the bar started filling

    ResultPanel(QuizFrame frame) {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(14, 20, 12, 20));

        // Top: score, bar, message, note (one under the other).
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        scoreLabel.setFont(Style.TITLE);
        messageLabel.setFont(Style.TITLE);
        noteLabel.setFont(Style.BODY);
        answersNoteLabel.setFont(Style.BODY.deriveFont(Font.ITALIC));
        bar.setStringPainted(true);          // shows "70%" on the bar
        bar.setFont(Style.BODY.deriveFont(Font.BOLD));
        bar.setBorderPainted(false);         // flat bar, no grey frame (looks the same on macOS and Windows)
        bar.setPreferredSize(new Dimension(400, 26));
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        for (Component c : new Component[]{scoreLabel, bar, messageLabel, noteLabel, answersNoteLabel}) {
            ((javax.swing.JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
            top.add(c);
            top.add(Box.createVerticalStrut(6));
        }
        add(top, BorderLayout.NORTH);

        // Middle: the review, scrollable because a quiz can have many questions.
        reviewList.setLayout(new BoxLayout(reviewList, BoxLayout.Y_AXIS));
        reviewScroll.setBorder(BorderFactory.createTitledBorder("Your answers"));
        reviewScroll.getVerticalScrollBar().setUnitIncrement(16);   // normal scrolling speed
        reviewScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);   // long text wraps instead
        add(reviewScroll, BorderLayout.CENTER);

        JButton backButton = new JButton("Back to quizzes");
        backButton.setFont(Style.BODY);
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(backButton);
        add(bottom, BorderLayout.SOUTH);
        backButton.addActionListener(e -> {
            animation.stop();
            frame.showQuizList();
        });
    }

    void show(QuizResult result, boolean timeUp) {
        scoreLabel.setText("You scored " + result.getScore() + " / " + result.getTotal());
        messageLabel.setText(result.getMessage());
        Color colour = colourFor(result.getMessage());
        messageLabel.setForeground(colour);
        bar.setForeground(colour);
        noteLabel.setText(timeUp
                ? "Time ran out, so your answers were submitted automatically."
                : "Your answers have been saved.");
        // Only shown while the quiz is still open; the Service decides (by server time).
        answersNoteLabel.setText(result.getAnswersNote() == null ? "" : result.getAnswersNote());
        answersNoteLabel.setVisible(result.getAnswersNote() != null);

        reviewList.removeAll();
        for (AnswerReview r : result.getReviews()) {
            reviewList.add(reviewRow(r));
        }
        reviewList.revalidate();
        reviewScroll.getVerticalScrollBar().setValue(0);   // start at question 1

        // Start the bar at 0 and let animate() fill it.
        targetPercent = result.getPercent();
        bar.setValue(0);
        bar.setString("0%");
        animationStart = System.nanoTime();
        animation.restart();
    }

    // Runs every 15 ms: works out how far through the 1 second we are and fills the bar that much.
    // Based on the real time passed (not on counting ticks), so a slow laptop still takes about 1 second.
    private void animate() {
        double progress = Math.min(1.0, (System.nanoTime() - animationStart) / (ANIMATION_MS * 1_000_000.0));
        double eased = 1 - Math.pow(1 - progress, 3);   // "ease out": fast at first, gentle at the end
        int value = (int) Math.round(targetPercent * eased);
        bar.setValue(value);
        bar.setString(value + "%");
        if (progress >= 1.0) {
            animation.stop();
        }
    }

    // One question in the review: "✓ 1. question", the student's answer, the correct answer.
    private JPanel reviewRow(AnswerReview r) {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
        row.setBorder(BorderFactory.createEmptyBorder(8, 6, 10, 6));
        row.setAlignmentX(LEFT_ALIGNMENT);

        String symbol = r.isCorrect() ? "✓" : "✗";
        JLabel question = label(symbol + "  " + r.getNumber() + ". " + r.getQuestionText(),
                r.isCorrect() ? Style.GREEN : Style.RED, null);
        question.setFont(Style.BODY.deriveFont(Font.BOLD));
        row.add(question);

        String yours = r.isAnswered()
                ? "Your answer: " + r.getChosenLetter() + ") " + r.getChosenText()
                : "Your answer: (not answered)";
        // Your answer: green background if right, red if wrong.
        row.add(label(yours + (r.isCorrect() ? "  ✓" : "  ✗"),
                r.isCorrect() ? Style.GREEN : Style.RED,
                r.isCorrect() ? Style.GREEN_BG : Style.RED_BG));
        if (!r.isCorrect() && r.isCorrectAnswerShown()) {
            // The correct answer, highlighted in green: only when the student got it wrong,
            // and only once the quiz has closed (before that the Service doesn't even send it).
            row.add(label("Correct answer: " + r.getCorrectLetter() + ") " + r.getCorrectText() + "  ✓",
                    Style.GREEN, Style.GREEN_BG));
        }
        return row;
    }

    // A wrapping label. background == null means see-through.
    // setOpaque(true) is needed for a background colour to show at all: a JLabel is see-through by
    // default, so without it the colour is ignored (on macOS and everywhere else).
    private static JLabel label(String text, Color foreground, Color background) {
        JLabel l = new JLabel("<html><body style='width:540px'>" + Style.escape(text) + "</body></html>");
        l.setFont(Style.BODY);
        l.setForeground(foreground);
        if (background != null) {
            l.setOpaque(true);
            l.setBackground(background);
            l.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        }
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    // The colour follows the Service's message, so the 80% / 50% rule is written in one place only.
    private static Color colourFor(String message) {
        if (QuizRules.EXCELLENT.equals(message)) {
            return Style.GREEN;
        }
        return QuizRules.GOOD_JOB.equals(message) ? Style.AMBER : Style.RED;
    }
}

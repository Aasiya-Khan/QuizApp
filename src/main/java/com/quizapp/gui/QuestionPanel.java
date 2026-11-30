package com.quizapp.gui;

import com.quizapp.model.Question;
import com.quizapp.model.QuizSession;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.border.Border;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Screen 3: one question at a time, four coloured answer buttons in a 2x2 grid,
// Previous / Next / Submit, and a countdown that submits automatically at 00:00.
class QuestionPanel extends JPanel {

    private static final char[] LETTERS = {'A', 'B', 'C', 'D'};
    private static final String[] SHAPES = {"▲", "◆", "●", "■"};   // shapes help students who can't tell colours apart
    private static final Color[] COLOURS = {
            new Color(0x00796B),   // teal
            new Color(0x6A1B9A),   // purple
            new Color(0xE65100),   // orange
            new Color(0x455A64)};  // slate

    // The chosen answer gets a thick black frame; the others get empty space of the same size.
    private static final Border CHOSEN = BorderFactory.createLineBorder(Color.BLACK, 5);
    private static final Border NOT_CHOSEN = BorderFactory.createEmptyBorder(5, 5, 5, 5);

    private final QuizFrame frame;
    private final JLabel titleLabel = new JLabel();
    private final JLabel timerLabel = new JLabel();
    private final JLabel progressLabel = new JLabel();
    private final JLabel questionLabel = new JLabel();
    private final JButton[] answerButtons = new JButton[4];
    private final JButton prevButton = new JButton("< Previous");
    private final JButton nextButton = new JButton("Next >");
    private final JButton submitButton = new JButton("Submit");
    private final Timer timer = new Timer(1000, e -> tick());   // calls tick() every second

    private QuizSession session;
    private List<Question> questions;
    private int index;                                  // which question is on screen (0 = first)
    private Map<Integer, Character> answers;            // question_id -> chosen letter
    private Duration clockOffset;                       // server time minus this laptop's time

    QuestionPanel(QuizFrame frame) {
        this.frame = frame;
        setLayout(new BorderLayout(12, 12));
        setBorder(Style.padding());

        // Top: quiz title and countdown on one line, then "Question 1 of 10" and the question.
        titleLabel.setFont(Style.TITLE);
        timerLabel.setFont(Style.TITLE);
        progressLabel.setFont(Style.BODY);
        questionLabel.setFont(Style.TITLE);
        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.add(titleLabel, BorderLayout.WEST);
        titleRow.add(timerLabel, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(4, 4));
        top.add(titleRow, BorderLayout.NORTH);
        top.add(progressLabel, BorderLayout.CENTER);
        top.add(questionLabel, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        // Middle: the four answer buttons in a 2x2 grid (GridLayout = equal-sized cells).
        JPanel grid = new JPanel(new GridLayout(2, 2, 12, 12));
        for (int i = 0; i < 4; i++) {
            JButton b = new JButton();
            b.setFont(Style.BODY.deriveFont(Font.BOLD, 18f));
            b.setBackground(COLOURS[i]);
            b.setForeground(Color.WHITE);
            b.setFocusPainted(false);
            final int option = i;                        // the lambda below needs a fixed copy of i
            b.addActionListener(e -> choose(option));
            answerButtons[i] = b;
            grid.add(b);
        }
        add(grid, BorderLayout.CENTER);

        // Bottom: navigation buttons.
        prevButton.setFont(Style.BODY);
        nextButton.setFont(Style.BODY);
        submitButton.setFont(Style.BODY.deriveFont(Font.BOLD));
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(prevButton);
        bottom.add(nextButton);
        bottom.add(submitButton);
        add(bottom, BorderLayout.SOUTH);

        prevButton.addActionListener(e -> move(-1));
        nextButton.addActionListener(e -> move(+1));
        submitButton.addActionListener(e -> confirmSubmit());
    }

    // Called by QuizFrame when a quiz starts (or resumes).
    void start(QuizSession session) {
        this.session = session;
        this.questions = session.getQuestions();
        this.index = 0;
        this.answers = new HashMap<>();
        // The countdown uses the server's clock: work out how far this laptop's clock is off.
        this.clockOffset = Duration.between(LocalDateTime.now(), session.getServerNow());
        titleLabel.setText(session.getQuiz().getTitle());
        showQuestion();
        tick();
        timer.start();
    }

    boolean isRunning() {
        return timer.isRunning();
    }

    // Puts question number 'index' on screen and frames the answer already given (if any).
    private void showQuestion() {
        Question q = questions.get(index);
        progressLabel.setText("Question " + (index + 1) + " of " + questions.size());
        // <html> lets long text wrap onto several lines.
        questionLabel.setText("<html><body style='width:640px; padding:6px 0'>"
                + Style.escape(q.getQuestionText()) + "</body></html>");
        String[] texts = {q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD()};
        for (int i = 0; i < 4; i++) {
            answerButtons[i].setText("<html><center>" + SHAPES[i] + "&nbsp; " + LETTERS[i] + ")&nbsp; "
                    + Style.escape(texts[i]) + "</center></html>");
        }
        showChosen();
        prevButton.setEnabled(index > 0);
        nextButton.setEnabled(index < questions.size() - 1);
    }

    // Answer button 'option' (0-3) was clicked: remember it and show the frame.
    private void choose(int option) {
        answers.put(questions.get(index).getQuestionId(), LETTERS[option]);
        showChosen();
    }

    // Thick frame on the chosen answer, none on the others.
    private void showChosen() {
        Character chosen = answers.get(questions.get(index).getQuestionId());
        for (int i = 0; i < 4; i++) {
            boolean isChosen = chosen != null && chosen == LETTERS[i];
            answerButtons[i].setBorder(isChosen ? CHOSEN : NOT_CHOSEN);
        }
    }

    // Previous (-1) or Next (+1).
    private void move(int step) {
        index += step;
        showQuestion();
    }

    // Runs every second: updates the countdown and submits automatically at 00:00.
    private void tick() {
        LocalDateTime serverNow = LocalDateTime.now().plus(clockOffset);
        long secondsLeft = Duration.between(serverNow, session.getDeadline()).getSeconds();
        if (secondsLeft <= 0) {
            timerLabel.setText("Time left 00:00");
            finish(true);
            return;
        }
        timerLabel.setText(String.format("Time left %02d:%02d", secondsLeft / 60, secondsLeft % 60));
        timerLabel.setForeground(secondsLeft < 5 * 60 ? Color.RED : null);   // red in the last 5 minutes
    }

    private void confirmSubmit() {
        int unanswered = questions.size() - answers.size();
        String message = unanswered == 0
                ? "Submit your answers? You cannot change them afterwards."
                : "You have " + unanswered + " unanswered question(s). Submit anyway?";
        int choice = JOptionPane.showConfirmDialog(frame, message, "Submit quiz",
                JOptionPane.YES_NO_OPTION);
        if (choice == JOptionPane.YES_OPTION) {
            finish(false);
        }
    }

    // Stops the clock first, then sends the answers (before any message box, so it stays within the grace period).
    private void finish(boolean timeUp) {
        if (!timer.isRunning()) {
            return;   // already finished (e.g. the clock hit 0 while the Submit dialog was open)
        }
        timer.stop();
        frame.submit(session, answers, timeUp);
    }
}

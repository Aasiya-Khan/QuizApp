package com.quizapp.gui;

import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Screen 3: one question at a time, four options, Previous / Next / Submit,
// and a countdown that submits automatically when time runs out.
class QuestionPanel extends JPanel {

    private static final char[] LETTERS = {'A', 'B', 'C', 'D'};

    private final QuizFrame frame;
    private final JLabel titleLabel = new JLabel();
    private final JLabel timerLabel = new JLabel();
    private final JLabel progressLabel = new JLabel();
    private final JLabel recordedLabel = new JLabel(" ");   // S12: "Leaving the test is recorded."
    private final Timer recordedTimer = new Timer(6000, e -> recordedLabel.setText(" "));
    private final JLabel questionLabel = new JLabel();
    private final JRadioButton[] options = new JRadioButton[4];
    private final ButtonGroup group = new ButtonGroup();   // only one option can be picked
    private final JButton prevButton = new JButton("< Previous");
    private final JButton nextButton = new JButton("Next >");
    private final JButton submitButton = new JButton("Submit");
    private final Timer timer = new Timer(1000, e -> tick());   // calls tick() every second
    private int ticks;                                          // seconds since the quiz screen opened

    private QuizSession session;
    private List<ShuffledQuestion> questions;          // already shuffled by the Service
    private int index;                                  // which question is on screen (0 = first)
    private Map<Integer, Character> answers;            // question_id -> letter clicked ON SCREEN
    private Duration clockOffset;                       // server time minus this laptop's time

    QuestionPanel(QuizFrame frame) {
        this.frame = frame;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        // Top: quiz title on the left, countdown on the right.
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 18f));
        timerLabel.setFont(timerLabel.getFont().deriveFont(Font.BOLD, 16f));
        JPanel top = new JPanel(new BorderLayout());
        top.add(titleLabel, BorderLayout.WEST);
        top.add(timerLabel, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Middle: "Question 1 of 3", the question, then the four options under each other.
        JPanel middle = new JPanel();
        middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));
        questionLabel.setFont(questionLabel.getFont().deriveFont(16f));
        middle.add(progressLabel);
        middle.add(questionLabel);
        for (int i = 0; i < 4; i++) {
            options[i] = new JRadioButton();
            options[i].setFont(options[i].getFont().deriveFont(15f));
            group.add(options[i]);
            middle.add(options[i]);
            options[i].addActionListener(e -> saveChoice());   // remember the answer as soon as it's clicked
        }
        add(middle, BorderLayout.CENTER);

        // Bottom: the S12 notice on the left, navigation buttons on the right.
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(prevButton);
        buttons.add(nextButton);
        buttons.add(submitButton);
        recordedLabel.setForeground(new Color(0xB00020));
        recordedLabel.setFont(recordedLabel.getFont().deriveFont(Font.BOLD));
        recordedTimer.setRepeats(false);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(recordedLabel, BorderLayout.WEST);
        bottom.add(buttons, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        prevButton.addActionListener(e -> { index--; showQuestion(); });
        nextButton.addActionListener(e -> { index++; showQuestion(); });
        submitButton.addActionListener(e -> confirmSubmit());
    }

    // Called by QuizFrame when a quiz starts (or resumes).
    void start(QuizSession session) {
        this.session = session;
        this.questions = session.getQuestions();
        this.index = 0;
        this.answers = new HashMap<>();
        recordedLabel.setText(" ");
        // The countdown uses the server's clock: work out how far this laptop's clock is off.
        this.clockOffset = Duration.between(LocalDateTime.now(), session.getServerNow());
        titleLabel.setText(session.getQuiz().getTitle());
        showQuestion();
        tick();
        timer.start();
    }

    // S12: shown for 6 seconds when the student is back and the server stored the time away as a flag.
    void showRecordedNotice() {
        recordedLabel.setText("Leaving the test is recorded.");
        recordedTimer.restart();
    }

    boolean isRunning() {
        return timer.isRunning();
    }

    // Puts question number 'index' on screen and re-selects any answer already given.
    private void showQuestion() {
        ShuffledQuestion q = questions.get(index);
        progressLabel.setText("Question " + (index + 1) + " of " + questions.size());
        // <html> lets a long question wrap onto several lines.
        questionLabel.setText("<html><body style='width:560px; padding:8px 0'>"
                + Style.escape(q.getQuestionText()) + "</body></html>");
        group.clearSelection();
        Character chosen = answers.get(q.getQuestionId());
        for (int i = 0; i < 4; i++) {
            options[i].setText(LETTERS[i] + ")  " + q.getOptionText(i));   // option in shuffled place i
            options[i].setSelected(chosen != null && chosen == LETTERS[i]);
        }
        prevButton.setEnabled(index > 0);
        nextButton.setEnabled(index < questions.size() - 1);
    }

    private void saveChoice() {
        for (int i = 0; i < 4; i++) {
            if (options[i].isSelected()) {
                answers.put(questions.get(index).getQuestionId(), LETTERS[i]);
            }
        }
    }

    // Runs every second: updates the countdown and submits automatically at 00:00.
    private void tick() {
        if (++ticks % 10 == 0) {
            frame.heartbeat();   // S11: every 10 s, so the teacher's Live page sees this student is still connected
        }
        LocalDateTime serverNow = LocalDateTime.now().plus(clockOffset);
        long secondsLeft = Duration.between(serverNow, session.getDeadline()).getSeconds();
        if (secondsLeft <= 0) {
            timerLabel.setText("Time left 00:00");
            finish(true);
            return;
        }
        // No time limit: no countdown, until the last hour before the quiz itself closes.
        if (!session.getQuiz().hasTimeLimit() && secondsLeft >= 3600) {
            timerLabel.setText("No time limit");
            timerLabel.setForeground(null);
            return;
        }
        timerLabel.setText(String.format("Time left %02d:%02d", secondsLeft / 60, secondsLeft % 60));
        timerLabel.setForeground(secondsLeft < 60 ? Color.RED : null);   // red in the last minute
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

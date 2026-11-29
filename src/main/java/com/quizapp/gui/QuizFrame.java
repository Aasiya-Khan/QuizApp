package com.quizapp.gui;

import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.Student;
import com.quizapp.service.QuizException;
import com.quizapp.service.QuizService;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.CardLayout;
import java.awt.Cursor;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

// The one window of the app. It holds the four screens like a deck of cards
// (CardLayout) and shows one at a time: login -> quiz list -> questions -> result.
// It is the only GUI class that talks to QuizService when switching screens.
public final class QuizFrame extends JFrame {

    private static final String LOGIN = "login";
    private static final String LIST = "list";
    private static final String QUESTIONS = "questions";
    private static final String RESULT = "result";

    private final QuizService service = new QuizService();
    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);

    private final LoginPanel loginPanel = new LoginPanel(this);
    private final QuizListPanel listPanel = new QuizListPanel(this);
    private final QuestionPanel questionPanel = new QuestionPanel(this);
    private final ResultPanel resultPanel = new ResultPanel(this);

    private Student student;   // who is logged in (null on the login screen)

    public QuizFrame() {
        super("QuizApp");
        deck.add(loginPanel, LOGIN);
        deck.add(listPanel, LIST);
        deck.add(questionPanel, QUESTIONS);
        deck.add(resultPanel, RESULT);
        setContentPane(deck);
        setSize(760, 480);
        setLocationRelativeTo(null);   // centre of the screen

        // Ask before closing during a quiz instead of closing straight away.
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmExit();
            }
        });
    }

    QuizService getService() { return service; }
    Student getStudent() { return student; }

    // ---- screen changes ----

    void showLogin() {
        student = null;
        cards.show(deck, LOGIN);
    }

    void login(String serverIp, String studentId) {
        runBusy(() -> {
            student = service.login(serverIp, studentId);
            showQuizList();
        });
    }

    void showQuizList() {
        listPanel.refresh();
        cards.show(deck, LIST);
    }

    void startQuiz(int quizId) {
        runBusy(() -> {
            QuizSession session = service.startQuiz(student, quizId);
            questionPanel.start(session, service.serverTime());
            cards.show(deck, QUESTIONS);
        });
    }

    void submit(QuizSession session, java.util.Map<Integer, Character> answers, boolean timeUp) {
        runBusy(() -> {
            try {
                QuizResult result = service.submit(session, answers);
                resultPanel.show(result, timeUp);
                cards.show(deck, RESULT);
            } catch (QuizException e) {
                showQuizList();   // e.g. answers arrived too late: back to the list
                throw e;
            }
        });
    }

    // ---- helpers ----

    void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "QuizApp", JOptionPane.WARNING_MESSAGE);
    }

    // Runs one action with a wait cursor; any QuizException is shown as a message box.
    void runBusy(GuiAction action) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            action.run();
        } catch (QuizException e) {
            showError(e.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void confirmExit() {
        if (questionPanel.isRunning()) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "Leave the quiz? Your answers are NOT submitted yet.\n"
                            + "You can log in again and continue until your time runs out.",
                    "Leave quiz?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }
        System.exit(0);
    }

    // A piece of GUI code that may fail with a QuizException.
    interface GuiAction {
        void run() throws QuizException;
    }
}

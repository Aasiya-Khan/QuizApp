package com.quizapp.gui;

import com.quizapp.model.QuizSession;
import com.quizapp.model.Student;
import com.quizapp.service.QuizException;
import com.quizapp.client.ApiClient;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

// The one window of the app. It holds the four screens like a deck of cards
// (CardLayout) and shows one at a time: login -> quiz list -> questions -> result.
// It is the only GUI class that talks to the server (through ApiClient) when switching screens.
public final class QuizFrame extends JFrame {

    private static final String LOGIN = "login";
    private static final String LIST = "list";
    private static final String QUESTIONS = "questions";
    private static final String RESULT = "result";

    private final ApiClient service = new ApiClient();   // v2: talks HTTP to the teacher's server, not MySQL
    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);

    private final LoginPanel loginPanel = new LoginPanel(this);
    private final QuizListPanel listPanel = new QuizListPanel(this);
    private final QuestionPanel questionPanel = new QuestionPanel(this);
    private final ResultPanel resultPanel = new ResultPanel(this);

    private Student student;   // who is logged in (null on the login screen)

    // "Please wait" layer drawn over the whole window while the server is working.
    private final JPanel busyLayer = new JPanel(new GridBagLayout());
    private final JLabel busyLabel = new JLabel();
    private boolean busy;      // true while a server call is running

    public QuizFrame() {
        super("QuizApp");
        deck.add(loginPanel, LOGIN);
        deck.add(listPanel, LIST);
        deck.add(questionPanel, QUESTIONS);
        deck.add(resultPanel, RESULT);
        setContentPane(deck);
        setUpBusyLayer();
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

    ApiClient getService() { return service; }
    Student getStudent() { return student; }

    // ---- screen changes ----
    // Each one runs the Service call in the background, then updates the screen.

    void showLogin() {
        listPanel.stopLiveUpdates();
        student = null;
        loginPanel.clearId();
        cards.show(deck, LOGIN);
    }

    void login(String serverIp, String studentId) {
        runInBackground("Connecting to the server...",
                () -> service.login(serverIp, studentId),
                loggedIn -> {
                    student = loggedIn;
                    showQuizList();
                });
    }

    void showQuizList() {
        cards.show(deck, LIST);
        listPanel.refresh();
    }

    void startQuiz(int quizId) {
        runInBackground("Starting the quiz...",
                () -> service.startQuiz(student, quizId),
                session -> {
                    listPanel.stopLiveUpdates();   // the list is hidden now; stop its countdown
                    questionPanel.start(session);
                    cards.show(deck, QUESTIONS);
                });
    }

    void submit(QuizSession session, Map<Integer, Character> answers, boolean timeUp) {
        runInBackground("Submitting your answers...",
                () -> service.submit(session, answers),
                result -> {
                    resultPanel.show(result, timeUp);
                    cards.show(deck, RESULT);
                },
                this::showQuizList);   // if it fails (e.g. too late): back to the list
    }

    // ---- helpers ----

    void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "QuizApp", JOptionPane.WARNING_MESSAGE);
    }

    <T> void runInBackground(String message, ServerTask<T> task, Consumer<T> onSuccess) {
        runInBackground(message, task, onSuccess, () -> { });
    }

    // Runs a Service call on a background thread so the window never freezes.
    // Swing has one thread that draws the window and handles clicks (the Event Dispatch Thread).
    // If that thread waits for MySQL, the whole window hangs (the spinning wheel on a Mac).
    // SwingWorker: doInBackground() runs on a separate worker thread; done() runs back on the
    // Swing thread, where it is safe to change the screen.
    <T> void runInBackground(String message, ServerTask<T> task, Consumer<T> onSuccess, Runnable onFailure) {
        if (busy) {
            return;   // one server call at a time (e.g. Enter pressed twice)
        }
        showBusy(message);
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.call();                       // worker thread: talks to MySQL
            }

            @Override
            protected void done() {                       // Swing thread again
                hideBusy();
                T result;
                try {
                    result = get();                       // the value doInBackground returned
                } catch (ExecutionException e) {          // doInBackground threw an exception
                    onFailure.run();
                    Throwable cause = e.getCause();
                    showError(cause instanceof QuizException
                            ? cause.getMessage()
                            : "Unexpected error: " + cause);
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                onSuccess.accept(result);
            }
        }.execute();
    }

    // The busy layer is the window's "glass pane": a see-through sheet over everything.
    // While visible it swallows mouse clicks, so nothing can be clicked twice.
    private void setUpBusyLayer() {
        busyLayer.setOpaque(false);
        busyLabel.setFont(busyLabel.getFont().deriveFont(Font.BOLD, 16f));
        busyLabel.setOpaque(true);
        busyLabel.setBackground(new Color(255, 255, 224));
        busyLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.GRAY),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));
        busyLayer.add(busyLabel);
        busyLayer.addMouseListener(new MouseAdapter() { });   // catches clicks so they don't reach the buttons
        setGlassPane(busyLayer);
    }

    private void showBusy(String message) {
        busy = true;
        busyLabel.setText(message);
        busyLayer.setVisible(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    private void hideBusy() {
        busy = false;
        busyLayer.setVisible(false);
        setCursor(Cursor.getDefaultCursor());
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
        listPanel.stopLiveUpdates();   // stop the quiz list's one-second timer before closing
        System.exit(0);
    }

    // A Service call that returns a value or fails with a QuizException.
    interface ServerTask<T> {
        T call() throws QuizException;
    }
}

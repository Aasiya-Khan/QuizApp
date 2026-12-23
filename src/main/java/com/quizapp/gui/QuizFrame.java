package com.quizapp.gui;

import com.quizapp.model.QuizSession;
import com.quizapp.model.Student;
import com.quizapp.service.QuizException;
import com.quizapp.client.ApiClient;
import com.quizapp.api.HostServer;
import com.quizapp.service.TeacherAccount;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GraphicsDevice;
import java.awt.GridLayout;
import java.awt.GridBagLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

// The one window of the app. It holds the screens like a deck of cards (CardLayout) and shows one at a time:
//   start -> Join a class: login -> quiz list -> questions -> result
//   start -> Host a class: teacher password -> host screen (the server runs inside this app)
// It is the only GUI class that talks to the server (through ApiClient) when switching screens.
public final class QuizFrame extends JFrame {

    private static final String START = "start";
    private static final String HOST = "host";
    private static final String LOGIN = "login";
    private static final String LIST = "list";
    private static final String QUESTIONS = "questions";
    private static final String RESULT = "result";

    private final ApiClient service = new ApiClient();   // v2: talks HTTP to the teacher's server, not MySQL
    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);

    private final StartPanel startPanel = new StartPanel(this);
    private final HostPanel hostPanel = new HostPanel(this);
    private final LoginPanel loginPanel = new LoginPanel(this);
    private final QuizListPanel listPanel = new QuizListPanel(this);
    private final QuestionPanel questionPanel = new QuestionPanel(this);
    private final ResultPanel resultPanel = new ResultPanel(this);

    private Student student;   // who is logged in (null on the login screen)

    // S12: watches for "left the test window"; reports go out one after the other on one background thread.
    private final FocusWatcher focusWatcher = new FocusWatcher(this, this::reportAway);
    private final ExecutorService focusSender = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "focus-events");
        t.setDaemon(true);
        return t;
    });
    private volatile QuizSession currentSession;   // the test on screen, for the focus reports

    // S7 host mode: the API server inside this app, and the teacher password rules.
    private final HostServer hostServer = new HostServer();
    private final TeacherAccount teacher = new TeacherAccount();

    // "Please wait" layer drawn over the whole window while the server is working.
    private final JPanel busyLayer = new JPanel(new GridBagLayout());
    private final JLabel busyLabel = new JLabel();
    private boolean busy;      // true while a server call is running

    public QuizFrame() {
        super("LANtern");
        setIconImages(Logo.windowImages());   // title bar and Windows taskbar
        deck.add(startPanel, START);   // the first card added is shown first
        deck.add(hostPanel, HOST);
        deck.add(loginPanel, LOGIN);
        deck.add(listPanel, LIST);
        deck.add(questionPanel, QUESTIONS);
        deck.add(resultPanel, RESULT);
        setContentPane(deck);
        setUpBusyLayer();
        setSize(820, 520);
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
    HostServer getHostServer() { return hostServer; }
    Student getStudent() { return student; }

    // ---- screen changes ----
    // Each one runs the Service call in the background, then updates the screen.

    void showStart() {
        loginPanel.stopSearching();
        cards.show(deck, hostServer.isRunning() ? HOST : START);
    }

    // Host a class: (1) the teacher password, chosen on the first run and typed on later runs,
    // (2) open the database and start the API server, (3) show the host screen with the IP.
    void hostClass() {
        if (hostServer.isRunning()) {
            cards.show(deck, HOST);
            return;
        }
        runInBackground("Opening LANtern's data...", teacher::needsPassword, firstRun -> {
            char[][] typed = askPassword(firstRun);
            if (typed == null) {
                return;   // Cancel
            }
            runInBackground(firstRun ? "Saving your password and starting the server..." : "Starting the server...",
                    () -> {
                        try {
                            if (firstRun) {
                                teacher.setPassword(typed[0], typed[1]);
                            } else {
                                teacher.checkPassword(typed[0]);
                            }
                        } finally {
                            for (char[] pw : typed) {
                                Arrays.fill(pw, '\0');   // wipe the typed password from memory
                            }
                        }
                        hostServer.start();
                        return true;
                    },
                    started -> {
                        setTitle("LANtern: hosting a class");
                        if (getWidth() < 940) {   // S13: the host screen needs a little more room than the student screens
                            setSize(940, 620);
                            setLocationRelativeTo(null);
                        }
                        hostPanel.showHosting();
                        cards.show(deck, HOST);
                    });
        });
    }

    void stopHosting() {
        int choice = JOptionPane.showConfirmDialog(this,
                "Stop hosting? Students will not be able to start or submit tests until you host again.",
                "Stop hosting?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            hostServer.stop();
            setTitle("LANtern");
            cards.show(deck, START);
        }
    }

    // First run: password + repeat. Later: just the password. Returns null on Cancel.
    private char[][] askPassword(boolean firstRun) {
        JPasswordField first = new JPasswordField(16);
        JPasswordField repeat = new JPasswordField(16);
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        if (firstRun) {
            form.add(new JLabel("First time hosting: choose a teacher password (at least "
                    + TeacherAccount.MIN_LENGTH + " characters)."));
            form.add(first);
            form.add(new JLabel("Type it again:"));
            form.add(repeat);
        } else {
            form.add(new JLabel("Teacher password:"));
            form.add(first);
        }
        int choice = JOptionPane.showConfirmDialog(this, form, "Host a class",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return null;
        }
        return firstRun ? new char[][] {first.getPassword(), repeat.getPassword()} : new char[][] {first.getPassword()};
    }

    void showLogin() {
        listPanel.stopLiveUpdates();
        student = null;
        loginPanel.clearId();
        loginPanel.startSearching();   // S8: look for classes on the network
        cards.show(deck, LOGIN);
    }

    void login(String serverIp, String studentId) {
        runInBackground("Connecting to the server...",
                () -> service.login(serverIp, studentId),
                loggedIn -> {
                    loginPanel.stopSearching();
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
                    currentSession = session;
                    enterFullScreen();             // S12: the test fills the screen
                    questionPanel.start(session);
                    cards.show(deck, QUESTIONS);
                    focusWatcher.start();
                });
    }

    void submit(QuizSession session, Map<Integer, Character> answers, boolean timeUp) {
        focusWatcher.stop();   // S12: still away (time ran out)? That is reported now, BEFORE the submit
        runInBackground("Submitting your answers...",
                () -> {
                    waitForFocusReports();
                    return service.submit(session, answers);
                },
                result -> {
                    leaveFullScreen();
                    resultPanel.show(result, timeUp);
                    cards.show(deck, RESULT);
                },
                () -> {
                    leaveFullScreen();
                    showQuizList();   // if it fails (e.g. too late): back to the list
                });
    }

    // ---- S12: exam integrity ----

    // Called by the FocusWatcher (Swing thread) when the student is back. Sent in the background; if the server
    // stored it as a flag, the student sees "Leaving the test is recorded." Nothing is blocked or submitted.
    private void reportAway(long leftAt, long backAt) {
        QuizSession session = currentSession;
        if (session == null) {
            return;
        }
        focusSender.execute(() -> {
            if (service.sendFocusEvent(session.getAttemptId(), leftAt, backAt)) {
                SwingUtilities.invokeLater(questionPanel::showRecordedNotice);
            }
        });
    }

    // Reports still on their way must reach the server before the submit (after it, they would be ignored).
    // The sender runs tasks one after the other, so an empty task finishes only after all earlier reports.
    private void waitForFocusReports() {
        try {
            focusSender.submit(() -> { }).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            // slow network: submit anyway, the answers matter more
        }
    }

    // Full screen if this computer supports it (otherwise as big as possible). Java can't stop Alt-Tab / Cmd-Tab,
    // so this only makes leaving a deliberate action; the FocusWatcher records it.
    private void enterFullScreen() {
        GraphicsDevice screen = getGraphicsConfiguration().getDevice();
        if (screen.isFullScreenSupported()) {
            screen.setFullScreenWindow(this);
        } else {
            setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
    }

    private void leaveFullScreen() {
        currentSession = null;
        GraphicsDevice screen = getGraphicsConfiguration().getDevice();
        if (screen.getFullScreenWindow() == this) {
            screen.setFullScreenWindow(null);
        }
        setExtendedState(JFrame.NORMAL);
    }

    // S11: tells the server "still here" on a background thread (never makes the window wait).
    void heartbeat() {
        Thread t = new Thread(service::heartbeat, "heartbeat");
        t.setDaemon(true);
        t.start();
    }

    // ---- helpers ----

    void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "LANtern", JOptionPane.WARNING_MESSAGE);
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
        if (hostServer.isRunning()) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "You are hosting a class. Quit and stop the server for all students?",
                    "Stop hosting and quit?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
            hostServer.stop();
        }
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

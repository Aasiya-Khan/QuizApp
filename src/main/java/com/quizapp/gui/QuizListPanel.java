package com.quizapp.gui;

import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;
import com.quizapp.model.Student;
import com.quizapp.service.QuizException;
import com.quizapp.service.QuizRules;
import com.quizapp.service.ServerClock;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Screen 2: a table of all quizzes with a live status; the student picks one and presses Start.
// The Status column counts down by itself every second ("Opens in 01:59" -> "Open, closes in ...")
// and the Start button switches on and off by itself.
class QuizListPanel extends JPanel {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMM HH:mm");
    private static final String[] COLUMNS = {"Quiz", "Topic", "Opens", "Closes", "Minutes", "Status"};
    private static final int STATUS_COLUMN = 5;
    private static final int SYNC_EVERY_SECONDS = 60;   // ask MySQL for the time again this often

    private final QuizFrame frame;
    private final JLabel welcome = new JLabel();
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;   // the table is for reading only
        }
    };
    private final JTable table = new JTable(model);
    private final JButton startButton = new JButton("Start selected quiz");
    private final Timer ticker = new Timer(1000, e -> tick());   // calls tick() every second

    private List<Quiz> quizzes = new ArrayList<>();   // row i of the table = quizzes.get(i)
    private ServerClock clock;                        // server time, counted on this laptop
    private int secondsSinceSync;
    private boolean syncing;                          // true while a re-sync is running

    QuizListPanel(QuizFrame frame) {
        this.frame = frame;
        setLayout(new BorderLayout(12, 12));
        setBorder(Style.padding());

        welcome.setFont(Style.TITLE);
        add(welcome, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFont(Style.BODY);
        table.getTableHeader().setFont(Style.BODY.deriveFont(Font.BOLD));
        table.setRowHeight(32);
        table.getColumnModel().getColumn(STATUS_COLUMN).setPreferredWidth(190);   // room for the countdown
        add(new JScrollPane(table), BorderLayout.CENTER);

        JButton refreshButton = new JButton("Refresh");
        JButton logoutButton = new JButton("Log out");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(logoutButton);
        buttons.add(refreshButton);
        buttons.add(startButton);
        logoutButton.setFont(Style.BODY);
        refreshButton.setFont(Style.BODY);
        startButton.setFont(Style.BODY.deriveFont(Font.BOLD));   // the main action stands out
        startButton.setEnabled(false);                           // until an open quiz is selected
        add(buttons, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> refresh());
        logoutButton.addActionListener(e -> frame.showLogin());
        startButton.addActionListener(e -> startSelected());
        // Clicking another row may switch the Start button on or off.
        table.getSelectionModel().addListSelectionListener(e -> updateStartButton());
    }

    // Reloads the quizzes AND the server time (in the background), fills the table,
    // then starts the one-second countdown.
    void refresh() {
        stopLiveUpdates();   // old rows are about to disappear; don't tick on them
        Student s = frame.getStudent();
        welcome.setText("Hello, " + s.getName() + " (" + s.getStudentId() + ")");
        model.setRowCount(0);
        startButton.setEnabled(false);
        frame.runInBackground("Loading quizzes...",
                () -> new QuizRows(frame.getService().listQuizzes(), frame.getService().serverClock()),
                rows -> {
                    quizzes = rows.quizzes;
                    clock = rows.clock;
                    for (Quiz q : quizzes) {
                        model.addRow(new Object[]{
                                q.getTitle(), q.getTopic(),
                                q.getOpensAt().format(TIME), q.getClosesAt().format(TIME),
                                q.hasTimeLimit() ? q.getDurationMinutes() : "No limit", QuizRules.statusText(q, clock.now())});
                    }
                    secondsSinceSync = 0;
                    ticker.start();
                });
    }

    // Called when this screen is left (quiz started, log out, window closed).
    void stopLiveUpdates() {
        ticker.stop();
    }

    // Runs every second: new status text for every row, Start button on/off,
    // and once a minute a quiet re-sync with the server's clock.
    private void tick() {
        for (int row = 0; row < quizzes.size() && row < model.getRowCount(); row++) {
            String text = QuizRules.statusText(quizzes.get(row), clock.now());
            if (!text.equals(model.getValueAt(row, STATUS_COLUMN))) {
                model.setValueAt(text, row, STATUS_COLUMN);   // only repaint what changed
            }
        }
        updateStartButton();
        secondsSinceSync++;
        if (secondsSinceSync >= SYNC_EVERY_SECONDS) {
            resyncClock();
        }
    }

    // Start is only clickable when the selected quiz is open right now (by the server's clock).
    // The Service still checks again when Start is pressed; this is just a friendly hint.
    private void updateStartButton() {
        int row = table.getSelectedRow();
        boolean open = clock != null && row >= 0 && row < quizzes.size()
                && QuizRules.status(quizzes.get(row), clock.now()) == QuizStatus.OPEN;
        startButton.setEnabled(open);
    }

    // Asks MySQL for the time again, without the "please wait" box (the student shouldn't notice).
    // If the server can't be reached, we simply keep counting with the old clock and try again later.
    private void resyncClock() {
        secondsSinceSync = 0;
        if (syncing) {
            return;
        }
        syncing = true;
        new SwingWorker<ServerClock, Void>() {
            @Override
            protected ServerClock doInBackground() throws QuizException {
                return frame.getService().serverClock();   // worker thread: asks the server
            }

            @Override
            protected void done() {                        // Swing thread again
                syncing = false;
                try {
                    clock = get();
                } catch (Exception e) {
                    // keep the old clock; it is still a good guess
                }
            }
        }.execute();
    }

    private void startSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            frame.showError("Select a quiz in the table first.");
            return;
        }
        frame.startQuiz(quizzes.get(row).getQuizId());
    }

    // The quizzes and the server clock, loaded together in the background.
    private static class QuizRows {
        final List<Quiz> quizzes;
        final ServerClock clock;

        QuizRows(List<Quiz> quizzes, ServerClock clock) {
            this.quizzes = quizzes;
            this.clock = clock;
        }
    }
}

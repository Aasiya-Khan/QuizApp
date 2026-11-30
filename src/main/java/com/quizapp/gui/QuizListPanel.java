package com.quizapp.gui;

import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;
import com.quizapp.model.Student;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Screen 2: a table of all quizzes with their status; the student picks one and presses Start.
class QuizListPanel extends JPanel {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMM HH:mm");
    private static final String[] COLUMNS = {"Quiz", "Topic", "Opens", "Closes", "Minutes", "Status"};

    private final QuizFrame frame;
    private final JLabel welcome = new JLabel();
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;   // the table is for reading only
        }
    };
    private final JTable table = new JTable(model);
    private List<Quiz> quizzes = new ArrayList<>();   // row i of the table = quizzes.get(i)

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
        add(new JScrollPane(table), BorderLayout.CENTER);

        JButton refreshButton = new JButton("Refresh");
        JButton startButton = new JButton("Start selected quiz");
        JButton logoutButton = new JButton("Log out");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(logoutButton);
        buttons.add(refreshButton);
        buttons.add(startButton);
        logoutButton.setFont(Style.BODY);
        refreshButton.setFont(Style.BODY);
        startButton.setFont(Style.BODY.deriveFont(Font.BOLD));   // the main action stands out
        add(buttons, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> refresh());
        logoutButton.addActionListener(e -> frame.showLogin());
        startButton.addActionListener(e -> startSelected());
    }

    // Reloads the quizzes from the server (in the background) and fills the table.
    void refresh() {
        Student s = frame.getStudent();
        welcome.setText("Hello, " + s.getName() + " (" + s.getStudentId() + ")");
        model.setRowCount(0);
        frame.runInBackground("Loading quizzes...",
                () -> {
                    List<Quiz> list = frame.getService().listQuizzes();
                    return new QuizRows(list, frame.getService().statusesOf(list));
                },
                rows -> {
                    quizzes = rows.quizzes;
                    for (int i = 0; i < quizzes.size(); i++) {
                        Quiz q = quizzes.get(i);
                        model.addRow(new Object[]{
                                q.getTitle(), q.getTopic(),
                                q.getOpensAt().format(TIME), q.getClosesAt().format(TIME),
                                q.getDurationMinutes(), label(rows.statuses.get(i))});
                    }
                });
    }

    private void startSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            frame.showError("Select a quiz in the table first.");
            return;
        }
        frame.startQuiz(quizzes.get(row).getQuizId());
    }

    // The quizzes and their statuses, loaded together in the background.
    private static class QuizRows {
        final List<Quiz> quizzes;
        final List<QuizStatus> statuses;

        QuizRows(List<Quiz> quizzes, List<QuizStatus> statuses) {
            this.quizzes = quizzes;
            this.statuses = statuses;
        }
    }

    private static String label(QuizStatus status) {
        switch (status) {
            case OPEN:         return "Open";
            case NOT_OPEN_YET: return "Not open yet";
            default:           return "Closed";
        }
    }
}

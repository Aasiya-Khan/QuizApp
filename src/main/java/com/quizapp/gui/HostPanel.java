package com.quizapp.gui;

import com.quizapp.api.HostServer;
import com.quizapp.service.ImportService;
import com.quizapp.net.QrCode;
import com.quizapp.util.DBConnection;
import com.quizapp.util.Firewall;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

// S7 host screen (teacher): shows the address students must type, in large text, and lets the teacher
// import the class list and tests from CSV files. All checking and saving is done by ImportService.
class HostPanel extends JPanel {

    private final QuizFrame frame;
    private final ImportService imports = new ImportService();

    private final JTextField nameField = new JTextField(16);
    private final JLabel qrLabel = new JLabel();
    private final JLabel addressLabel = new JLabel();     // S10: the phone URL, in big text (a QR code comes in S8)
    private final JLabel desktopLabel = new JLabel();     // the Server IP for laptops with the QuizApp app
    private final JLabel otherAddresses = new JLabel();
    private final JLabel databaseLabel = new JLabel();
    private final JLabel summaryLabel = new JLabel();
    private final JLabel firewallLabel = new JLabel();

    // The "Import a test" form keeps what was typed, so after an error the teacher only fixes the mistake.
    private final JTextField titleField = new JTextField(24);
    private final JTextField topicField = new JTextField(24);
    private final JTextField opensField = new JTextField(16);
    private final JTextField closesField = new JTextField(16);
    private final JTextField durationField = new JTextField("30", 6);
    private File testFile;

    HostPanel(QuizFrame frame) {
        this.frame = frame;
        setLayout(new BorderLayout(0, 12));
        setBorder(Style.padding());

        JLabel title = new JLabel("Hosting your class");
        title.setFont(Style.TITLE);
        // S8: the class name students see in "Join a class" on their laptops.
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JLabel nameLabel = new JLabel("   Class name:");
        nameLabel.setFont(Style.BODY);
        nameField.setFont(Style.BODY);
        JButton renameButton = new JButton("Rename");
        top.add(title);
        top.add(nameLabel);
        top.add(nameField);
        top.add(renameButton);
        ActionListener rename = e -> frame.runInBackground("Renaming the class...",
                () -> frame.getHostServer().rename(nameField.getText()), nameField::setText);
        renameButton.addActionListener(rename);
        nameField.addActionListener(rename);
        add(top, BorderLayout.NORTH);

        JPanel middle = new JPanel();
        middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));
        JLabel tell = new JLabel("Students on phones: open this address in the browser (Safari, Chrome):");
        addressLabel.setFont(Style.BIG.deriveFont(40f));
        for (JLabel l : List.of(tell, desktopLabel, otherAddresses, databaseLabel, summaryLabel)) {
            l.setFont(Style.BODY);
        }
        firewallLabel.setFont(Style.BODY.deriveFont(Font.PLAIN, 14f));
        firewallLabel.setForeground(Style.AMBER);
        for (JLabel l : List.of(tell, addressLabel, desktopLabel, otherAddresses, summaryLabel, databaseLabel,
                firewallLabel)) {
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            middle.add(l);
            middle.add(Box.createVerticalStrut(6));
        }
        add(middle, BorderLayout.CENTER);

        // S8: the QR code for phones, with a caption under it.
        JPanel qr = new JPanel(new BorderLayout(0, 4));
        qrLabel.setHorizontalAlignment(JLabel.CENTER);
        JLabel qrCaption = new JLabel("Phones: scan with the camera", JLabel.CENTER);
        qrCaption.setFont(Style.BODY.deriveFont(14f));
        qr.add(qrLabel, BorderLayout.CENTER);
        qr.add(qrCaption, BorderLayout.SOUTH);
        JPanel qrTop = new JPanel(new BorderLayout());   // keeps the QR and its caption together at the top
        qrTop.add(qr, BorderLayout.NORTH);
        add(qrTop, BorderLayout.EAST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JButton classButton = new JButton("Import class list (CSV)…");
        JButton testButton = new JButton("Import a test (CSV)…");
        JButton dashboardButton = new JButton("Open teacher dashboard");   // S9: results, tests, class in the browser
        JButton stopButton = new JButton("Stop hosting");
        for (JButton b : List.of(dashboardButton, classButton, testButton, stopButton)) {
            b.setFont(Style.BODY);
            buttons.add(b);
            buttons.add(Box.createHorizontalStrut(10));
        }
        add(buttons, BorderLayout.SOUTH);

        classButton.addActionListener(e -> importClassList());
        testButton.addActionListener(e -> importTest());
        stopButton.addActionListener(e -> frame.stopHosting());
        dashboardButton.addActionListener(e -> openDashboard());
    }

    // Called when hosting starts: fills in the addresses, database and hint.
    void showHosting() {
        nameField.setText(frame.getHostServer().className());
        List<String> ips = HostServer.addresses();
        if (ips.isEmpty()) {
            addressLabel.setText("No network");
            qrLabel.setIcon(null);
            desktopLabel.setText(" ");
            otherAddresses.setText("Turn on Wi-Fi or the hotspot, then press Stop hosting and Host a class again.");
        } else {
            addressLabel.setText(HostServer.phoneUrl(ips.get(0)));
            qrLabel.setIcon(new ImageIcon(QrCode.image(HostServer.phoneUrl(ips.get(0)), 200)));
            desktopLabel.setText("Laptops with the QuizApp app: Join a class → Server IP " + ips.get(0));
            otherAddresses.setText(ips.size() > 1
                    ? "On another network of this computer: "
                      + String.join(", ", ips.subList(1, ips.size()).stream().map(HostServer::phoneUrl).toList())
                    : " ");
        }
        databaseLabel.setText("Database: " + DBConnection.describe());
        String hint = Firewall.hint();
        firewallLabel.setText(hint == null ? " " : "<html><body style='width:440px'>⚠ " + Style.escape(hint) + "</body></html>");
        if (opensField.getText().isBlank()) {
            LocalDateTime nextHour = LocalDateTime.now().withMinute(0).withSecond(0).withNano(0).plusHours(1);
            opensField.setText(nextHour.format(ImportService.WHEN));
            closesField.setText(nextHour.plusHours(2).format(ImportService.WHEN));
        }
        refreshSummary();
    }

    private void refreshSummary() {
        frame.runInBackground("Reading the class list...", imports::classSummary,
                summary -> summaryLabel.setText("In the database: " + summary));
    }

    private void importClassList() {
        File file = chooseCsv("Choose the class list (columns: " + ImportService.CLASS_HEADER + ")");
        if (file == null) {
            return;
        }
        frame.runInBackground("Importing the class list...",
                () -> imports.importClassList(ImportService.readFile(file.toPath())),
                message -> {
                    JOptionPane.showMessageDialog(this, message, "Class list imported", JOptionPane.INFORMATION_MESSAGE);
                    refreshSummary();
                });
    }

    private void importTest() {
        JButton fileButton = new JButton(testFile == null ? "Choose CSV file…" : testFile.getName());
        fileButton.addActionListener(e -> {
            File chosen = chooseCsv("Choose the questions (columns: " + ImportService.QUESTION_HEADER + ")");
            if (chosen != null) {
                testFile = chosen;
                fileButton.setText(chosen.getName());
            }
        });
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        Object[][] rows = {
            {"Title:", titleField}, {"Topic:", topicField},
            {"Opens (yyyy-MM-dd HH:mm):", opensField}, {"Closes (yyyy-MM-dd HH:mm):", closesField},
            {"Duration (minutes, 999999 = no limit):", durationField}, {"Questions:", fileButton}
        };
        for (int i = 0; i < rows.length; i++) {
            c.gridy = i;
            c.gridx = 0; form.add(new JLabel((String) rows[i][0]), c);
            c.gridx = 1; form.add((Component) rows[i][1], c);
        }
        int choice = JOptionPane.showConfirmDialog(this, form, "Import a test",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        if (testFile == null) {
            frame.showError("Please choose the CSV file with the questions.");
            importTest();   // open the form again, with what was typed
            return;
        }
        Path csv = testFile.toPath();
        frame.runInBackground("Checking and saving the test...",
                () -> imports.importTest(titleField.getText(), topicField.getText(), opensField.getText(),
                        closesField.getText(), durationField.getText(), ImportService.readFile(csv)),
                quizId -> {
                    JOptionPane.showMessageDialog(this, "Test \"" + titleField.getText().trim() + "\" saved (quiz "
                            + quizId + ").", "Test imported", JOptionPane.INFORMATION_MESSAGE);
                    titleField.setText("");
                    topicField.setText("");
                    testFile = null;
                    refreshSummary();
                });
    }

    // Opens http://localhost:8080/teacher/ in the computer's normal web browser.
    private void openDashboard() {
        String url = "http://localhost:" + HostServer.PORT + "/teacher/";
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception e) {
            frame.showError("Please open " + url + " in your web browser.");
        }
    }

    private File chooseCsv(String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        return chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
    }
}

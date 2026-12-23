package com.quizapp.gui;

import com.quizapp.api.HostServer;
import com.quizapp.service.ImportService;
import com.quizapp.net.QrCode;
import com.quizapp.util.DBConnection;
import com.quizapp.util.Firewall;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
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
    private final JLabel desktopLabel = new JLabel();     // the Server IP for laptops with the LANtern app
    private final JLabel otherAddresses = new JLabel();
    private final JLabel databaseLabel = new JLabel();
    private final JLabel summaryLabel = new JLabel();
    private final JLabel firewallLabel = new JLabel();
    private final JPanel firewallBanner = new JPanel();   // S13: amber strip, hidden if no firewall tip
    private final JButton dashboardButton = Style.primary("Open teacher dashboard");   // S9: results, tests, class

    // The "Import a test" form keeps what was typed, so after an error the teacher only fixes the mistake.
    private final JTextField titleField = new JTextField(24);
    private final JTextField topicField = new JTextField(24);
    private final JTextField opensField = new JTextField(16);
    private final JTextField closesField = new JTextField(16);
    private final JTextField durationField = new JTextField("30", 6);
    private File testFile;

    HostPanel(QuizFrame frame) {
        this.frame = frame;
        setLayout(new BorderLayout(0, 14));
        setBorder(Style.padding());
        setBackground(Style.PAGE);

        add(header(), BorderLayout.NORTH);
        add(cards(), BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);
    }

    // ---- S13 layout: header / two cards / status + firewall + buttons ----

    // Left: title and "● Hosting". Right: the class name students see in "Join a class" (S8).
    private JPanel header() {
        JLabel title = new JLabel("Hosting your class");
        title.setFont(Style.TITLE.deriveFont(24f));
        JLabel live = new JLabel("● Hosting: students can join now");
        live.setFont(Style.SMALL.deriveFont(Font.BOLD));
        live.setForeground(Style.GREEN);
        JPanel left = column(title, live);

        JLabel nameLabel = new JLabel("Class name");
        nameLabel.setFont(Style.SMALL);
        nameLabel.setForeground(Style.MUTED);
        nameField.setFont(Style.BODY);
        nameField.setToolTipText("The name students see in their class list");
        JButton renameButton = Style.button("Rename", false);
        ActionListener rename = e -> frame.runInBackground("Renaming the class...",
                () -> frame.getHostServer().rename(nameField.getText()), nameField::setText);
        renameButton.addActionListener(rename);
        nameField.addActionListener(rename);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(nameLabel);
        right.add(nameField);
        right.add(renameButton);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(left, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    // The phone address card (most important, so the biggest) and the QR code card.
    private JPanel cards() {
        addressLabel.setFont(Style.BIG.deriveFont(34f));
        addressLabel.setForeground(Style.ACCENT);
        desktopLabel.setFont(Style.BODY);
        otherAddresses.setFont(Style.SMALL);
        otherAddresses.setForeground(Style.MUTED);
        JButton copyButton = Style.button("Copy link", false);
        copyButton.addActionListener(e -> copyAddress(copyButton));
        // BoxLayout would stretch a panel to any height; this one is never bigger than its contents.
        JPanel addressRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)) {
            @Override
            public Dimension getMaximumSize() {
                return getPreferredSize();
            }
        };
        addressRow.setOpaque(false);
        addressRow.add(addressLabel);
        addressRow.add(Box.createHorizontalStrut(14));
        addressRow.add(copyButton);

        // The glue above and below centres the text vertically next to the QR code.
        JPanel join = Style.card();
        join.setLayout(new BoxLayout(join, BoxLayout.Y_AXIS));
        for (Component c : List.of(Box.createVerticalGlue(),
                Style.caption("Phones · open in Safari or Chrome"), Box.createVerticalStrut(6),
                addressRow, Box.createVerticalStrut(4), otherAddresses, Box.createVerticalStrut(28),
                Style.caption("Laptops with the LANtern app"), Box.createVerticalStrut(6), desktopLabel,
                Box.createVerticalGlue())) {
            ((javax.swing.JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
            join.add(c);
        }

        JPanel qr = Style.card();
        qr.setLayout(new BorderLayout(0, 8));
        qrLabel.setHorizontalAlignment(JLabel.CENTER);
        JLabel qrCaption = new JLabel("Scan with the phone camera", JLabel.CENTER);
        qrCaption.setFont(Style.SMALL);
        qrCaption.setForeground(Style.MUTED);
        qr.add(qrLabel, BorderLayout.CENTER);
        qr.add(qrCaption, BorderLayout.SOUTH);

        JPanel cards = new JPanel(new GridBagLayout());
        cards.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 0, 14);
        cards.add(join, c);
        c.weightx = 0;
        c.insets = new Insets(0, 0, 0, 0);
        cards.add(qr, c);
        return cards;
    }

    // A quiet status line, the firewall tip (only if needed) and the buttons: one main action on the left,
    // "Stop hosting" alone on the right so it isn't clicked by mistake.
    private JPanel footer() {
        summaryLabel.setFont(Style.SMALL);
        summaryLabel.setForeground(Style.MUTED);
        databaseLabel.setFont(Style.SMALL);
        databaseLabel.setForeground(Style.MUTED);
        JPanel status = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        status.setOpaque(false);
        status.add(summaryLabel);
        status.add(databaseLabel);

        firewallLabel.setFont(Style.SMALL);
        firewallLabel.setForeground(Style.AMBER);
        JButton firewallHelp = Style.button("Students can't connect?", false);
        firewallHelp.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "<html><body style='width:420px'>" + Style.escape(Firewall.hint()) + "</body></html>",
                "Firewall", JOptionPane.INFORMATION_MESSAGE));
        firewallBanner.setLayout(new BorderLayout(12, 0));
        firewallBanner.putClientProperty("FlatLaf.style", "arc: 12; background: #FFF4E0");
        firewallBanner.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 8));
        firewallBanner.add(firewallLabel, BorderLayout.CENTER);
        firewallBanner.add(firewallHelp, BorderLayout.EAST);

        JButton classButton = Style.button("Import class list…", false);
        JButton testButton = Style.button("Import a test…", false);
        JButton stopButton = Style.button("Stop hosting", true);
        classButton.setToolTipText("CSV with the columns " + ImportService.CLASS_HEADER);
        testButton.setToolTipText("CSV with the columns " + ImportService.QUESTION_HEADER);
        dashboardButton.addActionListener(e -> openDashboard());
        classButton.addActionListener(e -> importClassList());
        testButton.addActionListener(e -> importTest());
        stopButton.addActionListener(e -> frame.stopHosting());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);
        actions.add(dashboardButton);
        actions.add(classButton);
        actions.add(testButton);
        JPanel buttons = new JPanel(new BorderLayout());
        buttons.setOpaque(false);
        buttons.add(actions, BorderLayout.WEST);
        buttons.add(stopButton, BorderLayout.EAST);

        JPanel footer = column(status, Box.createVerticalStrut(10), firewallBanner, Box.createVerticalStrut(14), buttons);
        return footer;
    }

    // Components under each other, left-aligned, on the grey page (not opaque).
    private static JPanel column(Component... parts) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        for (Component c : parts) {
            ((javax.swing.JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
            p.add(c);
        }
        return p;
    }

    // "Copy link": puts the phone address on the clipboard (e.g. to paste it into a class chat).
    private void copyAddress(JButton button) {
        String url = addressLabel.getText();
        if (!url.startsWith("http")) {
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
        button.setText("Copied ✓");
        javax.swing.Timer back = new javax.swing.Timer(2000, e -> button.setText("Copy link"));
        back.setRepeats(false);
        back.start();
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
            qrLabel.setIcon(new ImageIcon(QrCode.image(HostServer.phoneUrl(ips.get(0)), 190)));
            desktopLabel.setText("Join a class → Server IP  " + ips.get(0));
            otherAddresses.setText(ips.size() > 1
                    ? "Also: " + String.join(", ", ips.subList(1, ips.size()).stream().map(HostServer::phoneUrl).toList())
                    : " ");
        }
        databaseLabel.setText("  ·  Database: " + DBConnection.describe());
        String hint = Firewall.hint();
        firewallBanner.setVisible(hint != null);
        if (hint != null) {
            firewallLabel.setText("⚠ " + firstSentence(hint));
        }
        if (opensField.getText().isBlank()) {
            LocalDateTime nextHour = LocalDateTime.now().withMinute(0).withSecond(0).withNano(0).plusHours(1);
            opensField.setText(nextHour.format(ImportService.WHEN));
            closesField.setText(nextHour.plusHours(2).format(ImportService.WHEN));
        }
        refreshSummary();
        SwingUtilities.invokeLater(dashboardButton::requestFocusInWindow);   // the main action, not the name field
    }

    // The banner shows only the first step ("click Allow"); the full steps are behind "Students can't connect?".
    static String firstSentence(String hint) {
        int fix = hint.indexOf("If students can't connect");
        String first = fix > 0 ? hint.substring(0, fix).trim() : hint;
        return fix == 0 ? "The firewall may block students." : first;
    }

    private void refreshSummary() {
        frame.runInBackground("Reading the class list...", imports::classSummary,
                summary -> summaryLabel.setText(summary));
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

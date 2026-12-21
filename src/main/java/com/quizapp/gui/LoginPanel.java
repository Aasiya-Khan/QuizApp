package com.quizapp.gui;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionListener;

// Screen 1: the student types the teacher's server IP and their student ID.
class LoginPanel extends JPanel {

    private final JTextField serverField = new JTextField(16);
    private final JTextField idField = new JTextField(16);

    LoginPanel(QuizFrame frame) {
        setLayout(new GridBagLayout());   // a simple grid: labels on the left, boxes on the right
        setBorder(Style.padding());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(10, 10, 10, 10);
        c.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("QuizApp: Student Login");
        title.setFont(Style.TITLE);
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        add(title, c);

        c.gridwidth = 1;
        JLabel serverLabel = new JLabel("Server IP:");
        JLabel idLabel = new JLabel("Student ID:");
        c.gridx = 0; c.gridy = 1; add(serverLabel, c);
        c.gridx = 1;              add(serverField, c);
        c.gridx = 0; c.gridy = 2; add(idLabel, c);
        c.gridx = 1;              add(idField, c);

        JButton loginButton = new JButton("Log in");
        c.gridx = 1; c.gridy = 3;
        add(loginButton, c);
        JButton backButton = new JButton("← Back");   // S7: back to Host / Join
        c.gridx = 0;
        add(backButton, c);
        backButton.setFont(Style.BODY);
        backButton.addActionListener(e -> frame.showStart());

        JLabel hint = new JLabel("Ask your teacher for the server IP (it looks like 192.168.x.x or 10.x.x.x).");
        c.gridx = 0; c.gridy = 4; c.gridwidth = 2;
        add(hint, c);

        // Same body font for everything except the title.
        serverLabel.setFont(Style.BODY);
        idLabel.setFont(Style.BODY);
        serverField.setFont(Style.BODY);
        idField.setFont(Style.BODY);
        loginButton.setFont(Style.BODY);
        hint.setFont(Style.BODY);

        // Pre-fill the server box ("localhost"); a port may be added, e.g. 10.0.0.5:8080.
        serverField.setText(frame.getService().defaultServer());

        ActionListener doLogin = e -> frame.login(serverField.getText(), idField.getText());
        loginButton.addActionListener(doLogin);
        idField.addActionListener(doLogin);   // pressing Enter in the ID box also logs in
    }

    // Empties the ID box on log out, so the next student on this laptop starts fresh.
    void clearId() {
        idField.setText("");
    }
}

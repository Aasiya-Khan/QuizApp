package com.quizapp.gui;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

// S7 first screen: the same app is the teacher's server ("Host a class") and the student's app ("Join a class").
class StartPanel extends JPanel {

    StartPanel(QuizFrame frame) {
        setLayout(new GridBagLayout());
        setBorder(Style.padding());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(12, 12, 12, 12);
        c.gridx = 0;

        JLabel title = new JLabel("LANtern");
        title.setFont(Style.BIG);
        title.setIcon(Logo.icon(128));
        title.setIconTextGap(20);
        c.gridy = 0; c.gridwidth = 2;
        add(title, c);

        JLabel subtitle = new JLabel("What would you like to do?");
        subtitle.setFont(Style.BODY);
        c.gridy = 1;
        add(subtitle, c);

        c.gridwidth = 1; c.gridy = 2;
        JButton host = bigButton("Host a class", "Teacher: run the class's quiz server on this computer");
        JButton join = bigButton("Join a class", "Student: connect to the teacher's computer");
        c.gridx = 0; add(host, c);
        c.gridx = 1; add(join, c);

        host.addActionListener(e -> frame.hostClass());
        join.addActionListener(e -> frame.showLogin());
    }

    private static JButton bigButton(String text, String tip) {
        JButton b = new JButton(text);
        b.setFont(Style.TITLE);
        b.setToolTipText(tip);
        b.setPreferredSize(new Dimension(240, 90));
        return b;
    }
}

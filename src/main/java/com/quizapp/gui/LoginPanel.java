package com.quizapp.gui;

import com.quizapp.net.ClassFinder;
import com.quizapp.net.DiscoveryMessage;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.SocketException;
import java.util.List;

// Screen "Join a class": pick the teacher's class from the list (S8: found on the network automatically),
// or type the server IP by hand as before; then the student ID.
class LoginPanel extends JPanel {

    private final JTextField serverField = new JTextField(16);
    private final JTextField idField = new JTextField(16);

    // S8: classes heard on the network, refreshed every second while this screen is shown.
    private final ClassFinder finder = new ClassFinder();
    private final DefaultListModel<DiscoveryMessage> found = new DefaultListModel<>();
    private final JList<DiscoveryMessage> classList = new JList<>(found);
    private final JLabel searchLabel = new JLabel();
    private final Timer refresh = new Timer(1000, e -> refreshList());

    LoginPanel(QuizFrame frame) {
        setLayout(new GridBagLayout());   // a simple grid: labels on the left, boxes on the right
        setBorder(Style.padding());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 10, 6, 10);
        c.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("LANtern: Join a class");
        title.setFont(Style.TITLE);
        title.setIcon(Logo.icon(32));
        title.setIconTextGap(10);
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        add(title, c);

        c.gridy = 1;
        add(searchLabel, c);
        classList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        classList.setVisibleRowCount(4);
        classList.setCellRenderer((list, m, index, selected, focus) -> {
            JLabel l = new JLabel(m.className() + "   (" + m.serverAddress() + ")");
            l.setFont(Style.BODY);
            l.setOpaque(true);
            l.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            l.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
            return l;
        });
        JScrollPane scroll = new JScrollPane(classList);
        scroll.setPreferredSize(new Dimension(460, 110));
        c.gridy = 2; c.fill = GridBagConstraints.HORIZONTAL;
        add(scroll, c);
        c.fill = GridBagConstraints.NONE;

        c.gridwidth = 1;
        JLabel serverLabel = new JLabel("Or enter the Server IP:");
        JLabel idLabel = new JLabel("Student ID:");
        c.gridx = 0; c.gridy = 3; add(serverLabel, c);
        c.gridx = 1;              add(serverField, c);
        c.gridx = 0; c.gridy = 4; add(idLabel, c);
        c.gridx = 1;              add(idField, c);

        JButton loginButton = new JButton("Log in");
        c.gridx = 1; c.gridy = 5;
        add(loginButton, c);
        JButton backButton = new JButton("← Back");   // S7: back to Host / Join
        c.gridx = 0;
        add(backButton, c);
        backButton.addActionListener(e -> frame.showStart());

        // Same body font for everything except the title.
        for (JLabel l : List.of(searchLabel, serverLabel, idLabel)) {
            l.setFont(Style.BODY);
        }
        serverField.setFont(Style.BODY);
        idField.setFont(Style.BODY);
        loginButton.setFont(Style.BODY);
        backButton.setFont(Style.BODY);

        // Pre-fill the server box ("localhost"); a port may be added, e.g. 10.0.0.5:8080.
        serverField.setText(frame.getService().defaultServer());

        // Choosing a class fills in its address; a double-click also jumps to the student ID box.
        classList.addListSelectionListener(e -> {
            DiscoveryMessage m = classList.getSelectedValue();
            if (m != null) {
                serverField.setText(m.serverAddress());
            }
        });
        classList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && classList.getSelectedValue() != null) {
                    idField.requestFocusInWindow();
                }
            }
        });

        ActionListener doLogin = e -> frame.login(serverField.getText(), idField.getText());
        loginButton.addActionListener(doLogin);
        idField.addActionListener(doLogin);   // pressing Enter in the ID box also logs in
    }

    // Called when the screen is shown: listen for classes on the network.
    void startSearching() {
        try {
            finder.start();
            searchLabel.setText("Classes on this network (searching…):");
        } catch (SocketException e) {
            searchLabel.setText("Can't search the network here: please enter the Server IP your teacher shows.");
        }
        refresh.start();
        refreshList();
    }

    // Called when leaving the screen (logged in, or Back).
    void stopSearching() {
        refresh.stop();
        finder.stop();
    }

    private void refreshList() {
        DiscoveryMessage selected = classList.getSelectedValue();
        List<DiscoveryMessage> now = finder.classes();
        if (!now.equals(java.util.Collections.list(found.elements()))) {
            found.clear();
            now.forEach(found::addElement);
            if (selected != null && now.contains(selected)) {
                classList.setSelectedValue(selected, false);
            }
        }
        if (!searchLabel.getText().startsWith("Can't")) {
            searchLabel.setText(now.isEmpty()
                    ? "Classes on this network (searching…). None yet? Enter the Server IP below."
                    : "Classes on this network: choose yours (or double-click):");
        }
    }

    // Empties the ID box on log out, so the next student on this laptop starts fresh.
    void clearId() {
        idField.setText("");
    }
}

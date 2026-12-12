package ua.kpi.browser.ui;

import ua.kpi.browser.p2p.PeerNode;
import ua.kpi.browser.storage.PeerAddress;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/** Керування P2P-вузлом: запуск, список сусідів, підключення до нового вузла, журнал. */
class PeerDialog extends JDialog {

    private final PeerNode node;
    private final DefaultListModel<PeerAddress> peersModel = new DefaultListModel<>();
    private final JLabel state = new JLabel();
    private final JButton startStop = new JButton();
    private final JTextField portField = new JTextField("9001", 6);

    PeerDialog(BrowserFrame owner, PeerNode node, JTextArea log) {
        super(owner, "P2P: вузол і сусіди", false);
        this.node = node;

        // Власний вузол
        JPanel own = new JPanel(new FlowLayout(FlowLayout.LEFT));
        own.setBorder(BorderFactory.createTitledBorder("Цей вузол"));
        own.add(new JLabel("Порт:"));
        own.add(portField);
        own.add(startStop);
        own.add(state);
        startStop.addActionListener(e -> toggleNode());

        // Сусіди
        JList<PeerAddress> peersList = new JList<>(peersModel);
        JTextField hostField = new JTextField("localhost", 12);
        JTextField peerPortField = new JTextField("9002", 6);
        JButton connect = new JButton("Підключитися");
        JButton remove = new JButton("Забути вибраний");
        connect.addActionListener(e -> connect(hostField.getText().trim(), peerPortField.getText().trim()));
        remove.addActionListener(e -> {
            PeerAddress selected = peersList.getSelectedValue();
            if (selected != null) {
                node.forget(selected);
                refresh();
            }
        });
        JPanel addPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addPanel.add(new JLabel("Адреса:"));
        addPanel.add(hostField);
        addPanel.add(new JLabel("порт:"));
        addPanel.add(peerPortField);
        addPanel.add(connect);
        addPanel.add(remove);
        JPanel peers = new JPanel(new BorderLayout());
        peers.setBorder(BorderFactory.createTitledBorder("Відомі вузли"));
        peers.add(new JScrollPane(peersList), BorderLayout.CENTER);
        peers.add(addPanel, BorderLayout.SOUTH);

        JScrollPane logPane = new JScrollPane(log);
        logPane.setBorder(BorderFactory.createTitledBorder("Журнал вузла"));

        JPanel center = new JPanel(new GridLayout(2, 1));
        center.add(peers);
        center.add(logPane);
        add(own, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        refresh();
        setSize(620, 520);
        setLocationRelativeTo(owner);
    }

    private void toggleNode() {
        try {
            if (node.isRunning()) {
                node.stop();
            } else {
                node.start(Integer.parseInt(portField.getText().trim()));
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Не вдалося запустити вузол: " + e.getMessage(),
                    "Помилка", JOptionPane.ERROR_MESSAGE);
        }
        refresh();
    }

    /** Підключення виконується у фоні: недосяжний вузол не повинен «підвішувати» вікно. */
    private void connect(String host, String portText) {
        int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Порт має бути числом.");
            return;
        }
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                node.connect(host, port);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    JOptionPane.showMessageDialog(PeerDialog.this,
                            "Не вдалося підключитися до " + host + ":" + port + "\n" + cause.getMessage(),
                            "Помилка", JOptionPane.ERROR_MESSAGE);
                }
                refresh();
            }
        }.execute();
    }

    private void refresh() {
        if (node.isRunning()) {
            portField.setText(String.valueOf(node.getPort()));
        }
        portField.setEnabled(!node.isRunning());
        startStop.setText(node.isRunning() ? "Зупинити" : "Запустити");
        state.setText(node.isRunning() ? "працює, приймає запити сусідів" : "зупинено");
        peersModel.clear();
        node.getPeers().forEach(peersModel::addElement);
    }
}

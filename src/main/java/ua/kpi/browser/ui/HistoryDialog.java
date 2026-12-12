package ua.kpi.browser.ui;

import ua.kpi.browser.storage.HistoryEntry;
import ua.kpi.browser.storage.Storage;
import ua.kpi.browser.util.HttpStatus;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/** Журнал відвідувань із бази даних. Подвійне клацання відкриває сторінку. */
class HistoryDialog extends JDialog {

    private final Storage storage;
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Час", "Заголовок", "Адреса", "Відповідь", "Ресурсів"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    HistoryDialog(BrowserFrame owner, Storage storage) {
        super(owner, "Журнал відвідувань", true);
        this.storage = storage;

        JTable table = new JTable(model);
        table.getColumnModel().getColumn(1).setPreferredWidth(220);
        table.getColumnModel().getColumn(2).setPreferredWidth(320);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    String url = (String) model.getValueAt(table.getSelectedRow(), 2);
                    dispose();
                    owner.navigate(url, true, false);
                }
            }
        });

        JButton clear = new JButton("Очистити журнал");
        clear.addActionListener(e -> {
            storage.clearHistory();
            reload();
        });
        JButton close = new JButton("Закрити");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(clear);
        buttons.add(close);

        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        reload();
        setSize(860, 460);
        setLocationRelativeTo(owner);
    }

    private void reload() {
        model.setRowCount(0);
        SimpleDateFormat format = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss");
        List<HistoryEntry> entries = storage.history(500);
        for (HistoryEntry entry : entries) {
            model.addRow(new Object[]{format.format(new Date(entry.visitedAt())), entry.title(), entry.url(),
                    HttpStatus.describe(entry.statusCode()), entry.resourceCount()});
        }
    }
}

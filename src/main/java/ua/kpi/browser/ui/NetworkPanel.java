package ua.kpi.browser.ui;

import ua.kpi.browser.core.NetworkLogEntry;
import ua.kpi.browser.util.HttpStatus;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Вкладка «Мережа»: усі запити, виконані під час відкриття сторінки. */
class NetworkPanel extends JPanel {

    private static final String[] COLUMNS = {"Час", "Адреса", "Відповідь", "Тип вмісту", "Розмір, байт", "Джерело", "Примітка"};

    private final List<NetworkLogEntry> entries = new ArrayList<>();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss.SSS");
    private final JLabel redirects = new JLabel(" ");
    private final AbstractTableModel model = new AbstractTableModel() {
        @Override
        public int getRowCount() {
            return entries.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int row, int column) {
            NetworkLogEntry e = entries.get(row);
            return switch (column) {
                case 0 -> timeFormat.format(new Date(e.time()));
                case 1 -> e.url();
                case 2 -> HttpStatus.describe(e.status());
                case 3 -> e.contentType();
                case 4 -> e.size();
                case 5 -> e.status() == 0 ? "—" : e.source().title();
                default -> e.note();
            };
        }
    };

    NetworkPanel() {
        super(new BorderLayout());
        JTable table = new JTable(model);
        table.getColumnModel().getColumn(1).setPreferredWidth(320);
        table.getColumnModel().getColumn(2).setPreferredWidth(150);
        table.getColumnModel().getColumn(6).setPreferredWidth(300);
        redirects.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(redirects, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    void setLog(List<NetworkLogEntry> log, List<String> hops) {
        entries.clear();
        entries.addAll(log);
        model.fireTableDataChanged();
        redirects.setText(hops.isEmpty() ? "Перенаправлень не було"
                : "<html><b>Перенаправлення (" + hops.size() + "):</b> " + String.join(";&nbsp; ", hops) + "</html>");
    }
}

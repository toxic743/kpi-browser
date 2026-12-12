package ua.kpi.browser.ui;

import ua.kpi.browser.resource.ImageResource;
import ua.kpi.browser.resource.Resource;

import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Вкладка «Ресурси»: таблиця всіх підключених ресурсів і попередній перегляд зображень. */
class ResourcesPanel extends JPanel {

    private static final String[] COLUMNS = {"Тип", "Адреса", "Код", "Тип вмісту", "Розмір, байт", "Джерело", "Розміри"};
    private static final int PREVIEW_MAX = 360;

    private final List<Resource> resources = new ArrayList<>();
    private final JLabel preview = new JLabel("", SwingConstants.CENTER);
    private final AbstractTableModel model = new AbstractTableModel() {
        @Override
        public int getRowCount() {
            return resources.size();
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
            Resource r = resources.get(row);
            return switch (column) {
                case 0 -> r.getType().title();
                case 1 -> r.getLabel();
                case 2 -> r.getStatusCode() == 0 ? "помилка" : r.getStatusCode();
                case 3 -> r.getContentType();
                case 4 -> r.getSize();
                case 5 -> r.getStatusCode() == 0 ? r.getError() : r.getSource().title();
                default -> r instanceof ImageResource image ? image.dimensions() : "";
            };
        }
    };
    private final JTable table = new JTable(model);

    ResourcesPanel() {
        super(new BorderLayout());
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getColumnModel().getColumn(1).setPreferredWidth(420);
        table.getSelectionModel().addListSelectionListener(e -> showPreview());

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), new JScrollPane(preview));
        split.setResizeWeight(0.55);
        add(split, BorderLayout.CENTER);
    }

    void setResources(List<Resource> newResources) {
        resources.clear();
        resources.addAll(newResources);
        model.fireTableDataChanged();
        preview.setIcon(null);
        preview.setText(resources.isEmpty() ? "Сторінка не підключає ресурсів"
                : "Виберіть зображення в таблиці, щоб побачити його");
    }

    private void showPreview() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        Resource resource = resources.get(table.convertRowIndexToModel(row));
        preview.setIcon(null);
        if (resource instanceof ImageResource image && image.getImage() != null) {
            preview.setText("");
            preview.setIcon(new ImageIcon(scale(image.getImage())));
        } else if (resource instanceof ImageResource) {
            preview.setText(resource.isOk() ? "Формат зображення не підтримується для перегляду"
                    : "Зображення не завантажено");
        } else {
            preview.setText("Вміст цього ресурсу показано на вкладці «" + resource.getType().title() + "»");
        }
    }

    private static Image scale(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        if (w <= PREVIEW_MAX && h <= PREVIEW_MAX) {
            return image;
        }
        double k = Math.min((double) PREVIEW_MAX / w, (double) PREVIEW_MAX / h);
        return image.getScaledInstance(Math.max(1, (int) (w * k)), Math.max(1, (int) (h * k)), Image.SCALE_SMOOTH);
    }
}

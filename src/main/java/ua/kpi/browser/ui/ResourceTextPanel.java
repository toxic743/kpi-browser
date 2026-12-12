package ua.kpi.browser.ui;

import ua.kpi.browser.resource.Resource;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.util.List;

/** Вкладка зі списком текстових ресурсів (CSS або JavaScript) і вмістом вибраного. */
class ResourceTextPanel extends JPanel {

    private final DefaultListModel<Resource> model = new DefaultListModel<>();
    private final JList<Resource> list = new JList<>(model);
    private final JTextArea content = new JTextArea();
    private final String emptyMessage;

    ResourceTextPanel(String emptyMessage) {
        super(new BorderLayout());
        this.emptyMessage = emptyMessage;

        content.setEditable(false);
        content.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                          boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(l, value, index, selected, focus);
                label.putClientProperty("html.disable", Boolean.TRUE);
                Resource resource = (Resource) value;
                String code = resource.getStatusCode() == 0 ? "помилка" : String.valueOf(resource.getStatusCode());
                label.setText("[" + code + "]  " + resource.getLabel());
                if (!resource.isOk() && !selected) {
                    label.setForeground(new Color(0xB00020));
                }
                return label;
            }
        });
        list.addListSelectionListener(e -> showSelected());

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(list), new JScrollPane(content));
        split.setDividerLocation(120);
        add(split, BorderLayout.CENTER);
    }

    void setResources(List<Resource> resources) {
        model.clear();
        resources.forEach(model::addElement);
        if (model.isEmpty()) {
            content.setText(emptyMessage);
        } else {
            list.setSelectedIndex(0);
        }
    }

    private void showSelected() {
        Resource resource = list.getSelectedValue();
        if (resource == null) {
            return;
        }
        if (resource.isOk()) {
            content.setText(resource.getText());
        } else if (resource.getStatusCode() == 0) {
            content.setText("Ресурс не завантажено: " + resource.getError());
        } else {
            content.setText("Сервер відповів кодом " + resource.getStatusCode() + ", вміст недоступний.");
        }
        content.setCaretPosition(0);
    }
}

package ua.kpi.browser.ui;

import ua.kpi.browser.storage.Bookmark;
import ua.kpi.browser.storage.Storage;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Список закладок із бази даних. */
class BookmarksDialog extends JDialog {

    private final Storage storage;
    private final DefaultListModel<Bookmark> model = new DefaultListModel<>();

    BookmarksDialog(BrowserFrame owner, Storage storage) {
        super(owner, "Закладки", true);
        this.storage = storage;

        JList<Bookmark> list = new JList<>(model);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                          boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(l, value, index, selected, focus);
                Bookmark bookmark = (Bookmark) value;
                label.setText(bookmark.title() + "   —   " + bookmark.url());
                return label;
            }
        });

        Runnable open = () -> {
            Bookmark selected = list.getSelectedValue();
            if (selected != null) {
                dispose();
                owner.navigate(selected.url(), true, false);
            }
        };
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    open.run();
                }
            }
        });

        JButton openButton = new JButton("Відкрити");
        openButton.addActionListener(e -> open.run());
        JButton removeButton = new JButton("Видалити");
        removeButton.addActionListener(e -> {
            Bookmark selected = list.getSelectedValue();
            if (selected != null) {
                storage.removeBookmark(selected.url());
                reload();
            }
        });
        JButton close = new JButton("Закрити");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(openButton);
        buttons.add(removeButton);
        buttons.add(close);

        add(new JScrollPane(list), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        reload();
        setSize(640, 380);
        setLocationRelativeTo(owner);
    }

    private void reload() {
        model.clear();
        storage.bookmarks().forEach(model::addElement);
    }
}

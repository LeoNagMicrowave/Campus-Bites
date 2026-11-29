package com.campusbites.ui;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

/**
 * Shared admin layout from the "Seller applications" design: search and filter chips on top, a table
 * card on the left with a count line, and the selected record's details with its actions on the right.
 * Subclasses supply the records, columns, filters, details and actions.
 */
abstract class AdminReviewPanel<T> extends JPanel implements Tasks.FailureFeedback {
    protected final AppWindow app;
    protected final long actor, screen;
    private final JTextField search = new JTextField();
    private final JPanel chips = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    protected final JTable table = new JTable();
    private final JLabel footer = Theme.muted("Loading…");
    private final JPanel details = new JPanel(new BorderLayout());
    private List<T> all = List.of(), shown = List.of();
    private String filter;
    protected boolean busy;
    private boolean refreshAfterFailure;
    private long request;

    /** A filter chip: its label and which records it keeps. */
    protected record Chip<T>(String name, Predicate<T> keeps) {}

    /** One table column: heading, preferred width, value for the model, and an optional custom renderer. */
    protected record Column<T>(String heading, int width, java.util.function.Function<T, Object> value, TableCellRenderer renderer) {
        Column(String heading, int width, java.util.function.Function<T, Object> value) { this(heading, width, value, null); }
    }

    @Override public void failed(String message) { refreshAfterFailure = busy; }

    protected AdminReviewPanel(AppWindow app, String searchHint, int rowHeight) {
        super(new BorderLayout(0, 20));
        setOpaque(false);
        this.app = app; actor = app.user().id(); screen = app.screenVersion();

        JPanel top = new JPanel(new BorderLayout(16, 0)); top.setOpaque(false);
        search.putClientProperty("JTextField.placeholderText", searchHint);
        search.getAccessibleContext().setAccessibleName(searchHint);
        Theme.searchField(search);
        search.setPreferredSize(new Dimension(386, 42));
        JPanel searchHolder = new JPanel(new BorderLayout()); searchHolder.setOpaque(false); searchHolder.add(search, BorderLayout.WEST);
        top.add(searchHolder, BorderLayout.WEST);
        chips.setOpaque(false); chips.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -8));
        top.add(chips, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        Theme.table(table);
        table.setRowHeight(rowHeight);
        table.setAutoCreateRowSorter(false); table.setRowSorter(null); // fixed order, newest first
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showSelection(); });
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.getViewport().setBackground(Theme.WHITE);
        Theme.Card listCard = new Theme.Card(new BorderLayout(), Theme.WHITE);
        listCard.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
        listCard.add(scroll);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)));
        footer.setFont(Theme.BODY.deriveFont(12.5f));
        listCard.add(footer, BorderLayout.SOUTH);

        details.setOpaque(false);
        details.setPreferredSize(new Dimension(380, 200));
        details.setMinimumSize(new Dimension(300, 200));
        JPanel body = new JPanel(new BorderLayout(16, 0)); body.setOpaque(false);
        body.add(listCard); body.add(details, BorderLayout.EAST);
        add(body);

        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { applyFilter(); } public void removeUpdate(DocumentEvent e) { applyFilter(); } public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
    }

    /** Call at the end of the subclass constructor. */
    protected final void start() { showSelection(); refresh(); }

    // What a screen supplies ------------------------------------------------------------------
    protected abstract List<T> load() throws Exception;          // runs off the event thread
    protected abstract List<Chip<T>> chips();                     // first chip is "All"
    protected abstract List<Column<T>> columns();
    protected abstract String searchable(T record);
    protected abstract long idOf(T record);
    protected abstract String noun();                             // "listings", "orders", "entries"
    protected abstract void details(T record, JPanel content, JPanel actions);
    protected String emptyTitle() { return "Nothing here yet"; }
    protected String emptyText() { return "Records appear here as students use Campus Bites."; }

    protected boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }

    protected final void refresh() {
        if (!current()) return;
        long token = ++request;
        Tasks.run(this, this::load, found -> {
            if (!current() || token != request) return;
            all = found; rebuildChips(); applyFilter();
        });
    }

    private void rebuildChips() {
        chips.removeAll();
        ButtonGroup group = new ButtonGroup();
        List<Chip<T>> list = chips();
        if (filter == null) filter = list.get(0).name();
        for (Chip<T> chip : list) {
            long n = all.stream().filter(chip.keeps()).count();
            JToggleButton button = Theme.chip(chip.name() + "  " + n);
            button.getAccessibleContext().setAccessibleName(chip.name() + ", " + n);
            button.setSelected(chip.name().equals(filter));
            button.addActionListener(e -> { filter = chip.name(); applyFilter(); });
            group.add(button); chips.add(button);
        }
        chips.revalidate(); chips.repaint();
    }

    private void applyFilter() {
        T keep = selected();
        String needle = search.getText().strip().toLowerCase(Locale.ROOT);
        Predicate<T> chip = chips().stream().filter(c -> c.name().equals(filter)).map(Chip::keeps).findFirst().orElse(r -> true);
        shown = all.stream().filter(chip)
                .filter(r -> needle.isEmpty() || searchable(r).toLowerCase(Locale.ROOT).contains(needle)).toList();
        List<Column<T>> cols = columns();
        DefaultTableModel model = new DefaultTableModel(cols.stream().map(Column::heading).toArray(), 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        for (T r : shown) model.addRow(cols.stream().map(c -> c.value().apply(r)).toArray());
        table.setModel(model);
        for (int i = 0; i < cols.size(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(cols.get(i).width());
            if (cols.get(i).renderer() != null) table.getColumnModel().getColumn(i).setCellRenderer(cols.get(i).renderer());
        }
        footer.setText(shown.size() + " of " + all.size() + " " + noun() + " · newest first");
        int index = 0;
        if (keep != null) for (int i = 0; i < shown.size(); i++) if (idOf(shown.get(i)) == idOf(keep)) { index = i; break; }
        if (!shown.isEmpty()) table.setRowSelectionInterval(index, index); else showSelection();
    }

    protected final T selected() {
        int row = table.getSelectedRow();
        return row < 0 || row >= shown.size() ? null : shown.get(row);
    }

    /** The record behind a table row (for renderers). */
    protected final T recordAt(int row) { return row >= 0 && row < shown.size() ? shown.get(row) : null; }

    protected final void showSelection() {
        details.removeAll();
        T record = selected();
        Theme.Card card = new Theme.Card(new BorderLayout(), Theme.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
        if (record == null) {
            JPanel empty = Theme.column(); empty.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
            empty.add(Theme.heading(all.isEmpty() ? emptyTitle() : "Nothing matches", 20));
            empty.add(Box.createVerticalStrut(6));
            JTextArea note = Theme.prose(all.isEmpty() ? emptyText() : "Clear the search or pick another filter.");
            note.setForeground(Theme.MUTED); empty.add(note);
            card.add(empty, BorderLayout.NORTH);
        } else {
            JPanel content = Theme.column();
            content.setBorder(BorderFactory.createEmptyBorder(24, 24, 20, 24));
            JPanel actions = new JPanel(new BorderLayout(10, 0)); actions.setOpaque(false);
            details(record, content, actions);
            JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false); top.add(content, BorderLayout.NORTH);
            card.add(Theme.scroll(top));
            if (actions.getComponentCount() > 0) {
                actions.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                        BorderFactory.createEmptyBorder(16, 24, 16, 24)));
                card.add(actions, BorderLayout.SOUTH);
            }
        }
        details.add(card);
        details.revalidate(); details.repaint();
    }

    // Building blocks for details --------------------------------------------------------------

    protected static String stamp(String utc) {
        String day = When.day(utc), clock = When.clock(utc);
        return day.isEmpty() ? (utc == null ? "" : utc) : day + ", " + clock;
    }

    /** "Listing #5" line with a status pill on the right. */
    protected static JComponent eyebrow(String text, String status) {
        JPanel line = new JPanel(new BorderLayout()); line.setOpaque(false);
        line.add(Theme.muted(text), BorderLayout.WEST);
        if (status != null) { JPanel tag = new JPanel(new GridBagLayout()); tag.setOpaque(false); tag.add(Theme.status(status)); line.add(tag, BorderLayout.EAST); }
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        return line;
    }

    protected static JComponent title(String text) {
        JTextArea title = Theme.prose(text); title.setFont(Theme.DISPLAY.deriveFont(26f)); return title;
    }

    /** Avatar with a name and a muted second line. */
    protected static JComponent person(Long userId, String name, String detail, int size) {
        JPanel who = new JPanel(new BorderLayout(12, 0)); who.setOpaque(false);
        who.add(Avatars.of(userId, name, size, true), BorderLayout.WEST);
        JPanel names = new JPanel(new GridLayout(detail == null ? 1 : 2, 1, 0, 1)); names.setOpaque(false);
        JLabel n = Theme.label(name); n.setFont(Theme.BOLD.deriveFont(15f)); names.add(n);
        if (detail != null) names.add(Theme.muted(detail));
        JPanel holder = new JPanel(new GridBagLayout()); holder.setOpaque(false);
        GridBagConstraints at = new GridBagConstraints(); at.anchor = GridBagConstraints.WEST; at.weightx = 1; at.fill = GridBagConstraints.HORIZONTAL;
        holder.add(names, at);
        who.add(holder); who.setMaximumSize(new Dimension(Integer.MAX_VALUE, size + 2));
        return who;
    }

    /** Two-column grid of caption/value facts. */
    protected static JComponent facts(JComponent... cells) {
        JPanel grid = new JPanel(new GridLayout(0, 2, 16, 14)); grid.setOpaque(false);
        for (JComponent c : cells) grid.add(c);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, grid.getPreferredSize().height + 4));
        return grid;
    }

    protected static JComponent fact(String caption, String value) { return fact(caption, valueLabel(value)); }

    protected static JComponent fact(String caption, JComponent value) {
        JPanel box = Theme.column();
        box.add(Theme.caption(caption)); box.add(Box.createVerticalStrut(5)); box.add(value);
        return box;
    }

    protected static JLabel valueLabel(String text) {
        JLabel label = Theme.label(text); label.setFont(Theme.BODY.deriveFont(14.5f)); return label;
    }

    /** Rounded tinted text block ("Why they want to sell", reasons, descriptions). */
    protected static JComponent quote(String text, Color fill, Color ink) {
        JPanel box = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(fill); g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); g.dispose();
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        box.setOpaque(false); box.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JTextArea body = Theme.prose(text == null || text.isBlank() ? "—" : text);
        body.setFont(Theme.BODY.deriveFont(15f)); body.setForeground(ink);
        box.add(body);
        return box;
    }

    protected static void section(JPanel content, String caption, JComponent block) {
        content.add(Box.createVerticalStrut(20)); content.add(Theme.caption(caption)); content.add(Box.createVerticalStrut(8)); content.add(block);
    }

    /** Table cell with a small round picture (avatar or food) and text, vertically centred. */
    protected final TableCellRenderer pictureCell(java.util.function.BiFunction<T, Integer, JComponent> picture, boolean strong) {
        return new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable grid, Object value, boolean isSelected, boolean focus, int row, int column) {
                T r = recordAt(row);
                int size = 26;
                // BorderLayout, not FlowLayout: long text is shortened with "…" instead of wrapping out of sight.
                JPanel cell = new JPanel(new BorderLayout(10, 0));
                cell.setBackground(isSelected ? Theme.SURFACE : Theme.WHITE);
                cell.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 8));
                if (r != null) {
                    JPanel holder = new JPanel(new GridBagLayout()); holder.setOpaque(false);
                    holder.add(picture.apply(r, size)); cell.add(holder, BorderLayout.WEST);
                }
                JLabel text = Theme.label(value == null ? "" : value.toString());
                text.setFont(Theme.BODY.deriveFont(14f)); text.setForeground(strong ? Theme.INK : Theme.MUTED);
                cell.add(text);
                cell.setToolTipText(value == null ? null : value.toString());
                return cell;
            }
        };
    }

    // Decisions -------------------------------------------------------------------------------

    /** Confirmation with a reason box; required reasons are shown to the affected student. */
    protected final String reason(String title, boolean required) {
        JTextArea reason = new JTextArea(4, 30); reason.setLineWrap(true); reason.setWrapStyleWord(true);
        reason.setFont(Theme.BODY.deriveFont(14f)); reason.setMargin(new Insets(8, 10, 8, 10));
        JPanel form = new JPanel(new BorderLayout(8, 8)); form.setOpaque(false);
        JPanel heading = Theme.column();
        JLabel question = Theme.label(title); question.setFont(Theme.BOLD.deriveFont(15f)); heading.add(question);
        heading.add(Box.createVerticalStrut(6));
        heading.add(Theme.muted(required ? "Reason (the student will see this):" : "Optional note for the activity log:"));
        form.add(heading, BorderLayout.NORTH);
        JScrollPane box = new JScrollPane(reason); box.setBorder(new Theme.RoundBorder(Theme.LINE_STRONG, 10));
        form.add(box);
        while (JOptionPane.showConfirmDialog(this, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            String value = reason.getText().strip();
            if ((!required || !value.isBlank()) && value.length() <= 2000) return value;
            JOptionPane.showMessageDialog(this, required && value.isBlank() ? "Please enter a reason." : "Keep the reason within 2,000 characters.");
        }
        return null;
    }

    protected final void mutate(Callable<Boolean> work) {
        if (busy || !current()) return;
        busy = true; showSelection();
        Tasks.run(this, work, saved -> {
            if (current()) { busy = false; refresh(); }
        }, () -> {
            busy = false;
            if (current()) { if (refreshAfterFailure) { refreshAfterFailure = false; refresh(); } else showSelection(); }
        });
    }
}

package com.campusbites.ui;

import com.campusbites.model.SellerApplication;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * Admin review of seller applications, from the design: search and status chips on top, a table of
 * applications on the left, and the selected application's details with Approve and Reject on the right.
 */
public final class AdminApplicationsPanel extends JPanel implements Tasks.FailureFeedback {
    private final AppWindow app;
    private final long actor, screen;
    private final JTextField search = new JTextField();
    private final JPanel chips = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    private final JTable table = new JTable();
    private final JLabel footer = Theme.muted("Loading applications…");
    private final JPanel details = new JPanel(new BorderLayout());
    private List<SellerApplication> all = List.of(), shown = List.of();
    private String filter = "ALL";
    private boolean busy, refreshAfterFailure;
    private long request;

    @Override public void failed(String message) { refreshAfterFailure = busy; }

    public AdminApplicationsPanel(AppWindow app) {
        super(new BorderLayout(0, 20));
        setOpaque(false);
        this.app = app; actor = app.user().id(); screen = app.screenVersion();

        JPanel top = new JPanel(new BorderLayout(16, 0)); top.setOpaque(false);
        search.putClientProperty("JTextField.placeholderText", "Search name, shop or ID");
        search.getAccessibleContext().setAccessibleName("Search applications");
        Theme.searchField(search);
        search.setPreferredSize(new Dimension(386, 42));
        JPanel searchHolder = new JPanel(new BorderLayout()); searchHolder.setOpaque(false); searchHolder.add(search, BorderLayout.WEST);
        top.add(searchHolder, BorderLayout.WEST);
        chips.setOpaque(false); chips.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -8));
        top.add(chips, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Left: the table, in a card with a footer line.
        Theme.table(table);
        table.setRowHeight(52);
        table.setAutoCreateRowSorter(false); table.setRowSorter(null); // always newest first; no stale sorter from Theme.table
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

        // Right: the selected application.
        details.setOpaque(false);
        details.setPreferredSize(new Dimension(380, 200));
        details.setMinimumSize(new Dimension(300, 200));

        JPanel body = new JPanel(new BorderLayout(16, 0)); body.setOpaque(false);
        body.add(listCard); body.add(details, BorderLayout.EAST);
        add(body);

        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { applyFilter(); } public void removeUpdate(DocumentEvent e) { applyFilter(); } public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        showSelection();
        refresh();
    }

    private boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }

    private void refresh() {
        if (!current()) return;
        long token = ++request;
        Tasks.run(this, () -> app.service().applications(actor, null), found -> {
            if (!current() || token != request) return;
            all = found.stream().sorted(Comparator.comparingLong(SellerApplication::id).reversed()).toList();
            rebuildChips(); applyFilter();
        });
    }

    // Filters ---------------------------------------------------------------------------------

    private void rebuildChips() {
        chips.removeAll();
        ButtonGroup group = new ButtonGroup();
        for (String status : new String[]{"ALL", "PENDING", "APPROVED", "REJECTED"}) {
            long n = status.equals("ALL") ? all.size() : all.stream().filter(a -> a.status().equals(status)).count();
            String name = status.equals("ALL") ? "All" : Theme.friendly(status);
            JToggleButton chip = Theme.chip(name + "  " + n);
            chip.getAccessibleContext().setAccessibleName(name + ", " + n + " applications");
            chip.setSelected(filter.equals(status));
            chip.addActionListener(e -> { filter = status; applyFilter(); });
            group.add(chip); chips.add(chip);
        }
        chips.revalidate(); chips.repaint();
    }

    private void applyFilter() {
        SellerApplication keep = selected();
        String needle = search.getText().strip().toLowerCase(Locale.ROOT);
        shown = all.stream()
                .filter(a -> filter.equals("ALL") || a.status().equals(filter))
                .filter(a -> needle.isEmpty() || (a.id() + " #" + a.id() + " " + a.studentName() + " " + a.studentId() + " " + a.shopName() + " " + a.email())
                        .toLowerCase(Locale.ROOT).contains(needle))
                .toList();
        DefaultTableModel model = new DefaultTableModel(new String[]{"ID", "Applicant", "Shop", "Status", "Submitted"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        for (SellerApplication a : shown)
            model.addRow(new Object[]{"#" + a.id(), a.studentName(), a.shopName(), a.status(), stamp(a.submittedAt())});
        table.setModel(model);
        int[] widths = {70, 260, 230, 110, 150};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        table.getColumnModel().getColumn(1).setCellRenderer(new ApplicantRenderer());
        footer.setText(shown.size() + " of " + all.size() + " applications · newest first");
        int index = 0;
        if (keep != null) for (int i = 0; i < shown.size(); i++) if (shown.get(i).id() == keep.id()) { index = i; break; }
        if (!shown.isEmpty()) table.setRowSelectionInterval(index, index); else showSelection();
    }

    private SellerApplication selected() {
        int row = table.getSelectedRow();
        return row < 0 || row >= shown.size() ? null : shown.get(table.convertRowIndexToModel(row));
    }

    private static String stamp(String utc) {
        String day = When.day(utc), clock = When.clock(utc);
        return day.isEmpty() ? (utc == null ? "" : utc) : day + ", " + clock;
    }

    /** Applicant column: their picture (or initials) and name. */
    private final class ApplicantRenderer extends javax.swing.table.DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable grid, Object value, boolean isSelected, boolean focus, int row, int column) {
            SellerApplication a = row < shown.size() ? shown.get(grid.convertRowIndexToModel(row)) : null;
            JPanel cell = new JPanel(new BorderLayout(10, 0));
            cell.setBackground(isSelected ? Theme.SURFACE : Theme.WHITE);
            cell.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 8));
            if (a != null) { JPanel holder = new JPanel(new GridBagLayout()); holder.setOpaque(false); holder.add(Avatars.of(a.userId(), a.studentName(), 26, true)); cell.add(holder, BorderLayout.WEST); }
            JLabel name = Theme.label(value == null ? "" : value.toString());
            name.setFont(Theme.BODY.deriveFont(14f)); name.setForeground(Theme.INK);
            cell.add(name);
            return cell;
        }
    }

    // Details ---------------------------------------------------------------------------------

    private void showSelection() {
        details.removeAll();
        SellerApplication a = selected();
        Theme.Card card = new Theme.Card(new BorderLayout(), Theme.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
        if (a == null) {
            JPanel empty = Theme.column(); empty.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
            empty.add(Theme.heading(all.isEmpty() ? "No applications yet" : "No applications match", 20));
            empty.add(Box.createVerticalStrut(6));
            JTextArea note = Theme.prose(all.isEmpty() ? "When a student applies to sell, their application shows up here for review."
                    : "Clear the search or pick another status.");
            note.setForeground(Theme.MUTED); empty.add(note);
            card.add(empty, BorderLayout.NORTH);
            details.add(card); details.revalidate(); details.repaint(); return;
        }

        JPanel content = Theme.column();
        content.setBorder(BorderFactory.createEmptyBorder(24, 24, 20, 24));
        JPanel line = new JPanel(new BorderLayout()); line.setOpaque(false);
        line.add(Theme.muted("Application #" + a.id()), BorderLayout.WEST);
        JPanel tag = new JPanel(new GridBagLayout()); tag.setOpaque(false); tag.add(Theme.status(a.status()));
        line.add(tag, BorderLayout.EAST); line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        content.add(line); content.add(Box.createVerticalStrut(4));
        JTextArea shop = Theme.prose(a.shopName()); shop.setFont(Theme.DISPLAY.deriveFont(26f)); content.add(shop);
        content.add(Box.createVerticalStrut(18));

        JPanel who = new JPanel(new BorderLayout(12, 0)); who.setOpaque(false);
        who.add(Avatars.of(a.userId(), a.studentName(), 44, true), BorderLayout.WEST);
        JPanel names = new JPanel(new GridLayout(2, 1, 0, 1)); names.setOpaque(false);
        JLabel name = Theme.label(a.studentName()); name.setFont(Theme.BOLD.deriveFont(15f));
        names.add(name); names.add(Theme.muted(a.studentId() + " · " + a.email()));
        who.add(names); who.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        content.add(who); content.add(Box.createVerticalStrut(20));

        JPanel facts = new JPanel(new GridLayout(2, 2, 16, 14)); facts.setOpaque(false);
        JPanel cats = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); cats.setOpaque(false);
        cats.setBorder(BorderFactory.createEmptyBorder(0, -6, 0, 0));
        for (String c : a.categories()) cats.add(Theme.badge(c, Theme.SOFT));
        facts.add(fact("Will sell", cats));
        facts.add(fact("Submitted", value(stamp(a.submittedAt()))));
        JLabel rules = value(a.rulesAgreed() ? "Accepted" : "Not accepted");
        rules.setIcon(new Icons(a.rulesAgreed() ? "check" : "eye-off", 15, a.rulesAgreed() ? Theme.GREEN : Theme.RED));
        rules.setIconTextGap(6); rules.setForeground(a.rulesAgreed() ? Theme.GREEN : Theme.RED);
        facts.add(fact("Marketplace rules", rules));
        facts.add(fact("Decision", value(switch (a.status()) {
            case "APPROVED" -> "Approved" + (a.reviewedAt() == null ? "" : " " + When.day(a.reviewedAt()));
            case "REJECTED" -> "Rejected" + (a.reviewedAt() == null ? "" : " " + When.day(a.reviewedAt()));
            default -> "Waiting for review";
        })));
        facts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        content.add(facts); content.add(Box.createVerticalStrut(20));

        content.add(Theme.caption("Why they want to sell")); content.add(Box.createVerticalStrut(8));
        content.add(quote(a.reason(), Color.decode("#F7F4EE"), Theme.INK));
        if (a.status().equals("REJECTED") && a.rejectionReason() != null && !a.rejectionReason().isBlank()) {
            content.add(Box.createVerticalStrut(16));
            content.add(Theme.caption("Reason given to the student")); content.add(Box.createVerticalStrut(8));
            content.add(quote(a.rejectionReason(), Theme.RED_SOFT, Theme.RED));
        }
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false); top.add(content, BorderLayout.NORTH);
        card.add(Theme.scroll(top));

        if (a.status().equals("PENDING")) {
            JPanel actions = new JPanel(new BorderLayout(10, 0)); actions.setOpaque(false);
            actions.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                    BorderFactory.createEmptyBorder(16, 24, 16, 24)));
            JButton approve = Theme.primary("Approve seller", () -> review(a, true));
            approve.setIcon(Icons.of("check", 16)); approve.setIconTextGap(8);
            approve.setPreferredSize(new Dimension(200, 44)); approve.setEnabled(!busy);
            JButton reject = Theme.danger("Reject", () -> review(a, false));
            reject.setPreferredSize(new Dimension(96, 44)); reject.setEnabled(!busy);
            actions.add(approve); actions.add(reject, BorderLayout.EAST);
            card.add(actions, BorderLayout.SOUTH);
        }
        details.add(card);
        details.revalidate(); details.repaint();
    }

    private static JComponent fact(String caption, JComponent value) {
        JPanel box = Theme.column();
        box.add(Theme.caption(caption)); box.add(Box.createVerticalStrut(5)); box.add(value);
        return box;
    }

    private static JLabel value(String text) {
        JLabel label = Theme.label(text); label.setFont(Theme.BODY.deriveFont(14.5f)); return label;
    }

    private static JComponent quote(String text, Color fill, Color ink) {
        JPanel box = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(fill); g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); g.dispose();
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        box.setOpaque(false); box.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JTextArea body = Theme.prose(text == null ? "" : text);
        body.setFont(Theme.BODY.deriveFont(15f)); body.setForeground(ink);
        box.add(body);
        return box;
    }

    // Decisions -------------------------------------------------------------------------------

    private void review(SellerApplication a, boolean approve) {
        String reason = reason((approve ? "Approve " : "Reject ") + a.studentName() + "'s application #" + a.id() + "?", !approve);
        if (reason != null) mutate(() -> { app.service().reviewApplication(actor, a.id(), approve, reason); return true; });
    }

    /** Confirmation with a reason box; a reason is required when rejecting (the student sees it). */
    private String reason(String title, boolean required) {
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

    private void mutate(Callable<Boolean> work) {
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

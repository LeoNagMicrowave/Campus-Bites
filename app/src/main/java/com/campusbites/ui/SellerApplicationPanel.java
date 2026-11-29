package com.campusbites.ui;

import com.campusbites.model.ApplicationDraft;
import com.campusbites.model.SellerApplication;
import com.campusbites.model.SellerProfile;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** The seller application from the design: the form on the left, how selling works on the right. */
public final class SellerApplicationPanel extends JPanel {
    private final AppWindow app;
    private final long actor, screen;
    private final JPanel body = Theme.column();
    private final JPanel steps = Theme.column();
    private boolean busy;

    public SellerApplicationPanel(AppWindow app) {
        super(new BorderLayout(16, 0)); this.app = app;
        setOpaque(false);
        actor = app.user().id(); screen = app.screenVersion();
        Theme.Card card = new Theme.Card(new BorderLayout(), Theme.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        card.add(body, BorderLayout.NORTH);
        JPanel left = new JPanel(new BorderLayout()); left.setOpaque(false); left.add(card, BorderLayout.NORTH);
        add(Theme.scroll(left));
        Theme.Card how = new Theme.Card(new BorderLayout(), Theme.WHITE);
        how.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        how.add(steps, BorderLayout.NORTH);
        JPanel side = new JPanel(new BorderLayout()); side.setOpaque(false); side.add(how, BorderLayout.NORTH);
        side.setPreferredSize(new Dimension(300, 200));
        add(side, BorderLayout.EAST);
        load();
    }

    private boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }

    private record State(SellerProfile profile, SellerApplication latest) {}

    private void load() {
        if (busy) return;
        body.removeAll(); body.add(Theme.muted("Checking your seller application…")); redraw();
        Tasks.run(this, () -> {
            SellerProfile profile = app.service().sellerStatus(actor);
            List<SellerApplication> mine = app.service().myApplications(actor);
            return new State(profile, mine.isEmpty() ? null : mine.get(0));
        }, state -> {
            if (!current()) return;
            String status = state.profile().status();
            body.removeAll();
            JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
            head.add(Theme.heading("Seller application", 22), BorderLayout.WEST);
            JPanel tag = new JPanel(new GridBagLayout()); tag.setOpaque(false); tag.add(Theme.status(status));
            head.add(tag, BorderLayout.EAST); head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            body.add(head); body.add(Box.createVerticalStrut(18));
            switch (status) {
                case "PENDING" -> pending(state.latest());
                case "APPROVED" -> {
                    body.add(note("You're approved to sell. Individual listings don't need approval."));
                    body.add(Box.createVerticalStrut(16));
                    body.add(Theme.primary("Open your shop", () -> app.navigate("Sell Food")));
                }
                default -> {
                    if (status.equals("REJECTED")) {
                        JPanel feedback = box(Theme.RED_SOFT, null);
                        JLabel title = Theme.label("Admin feedback"); title.setFont(Theme.BOLD.deriveFont(14f)); title.setForeground(Theme.RED);
                        feedback.add(title); feedback.add(Box.createVerticalStrut(4));
                        JTextArea reason = Theme.prose(state.profile().reviewReason()); feedback.add(reason);
                        feedback.add(Box.createVerticalStrut(6));
                        feedback.add(Theme.muted("You can fix this and apply again below."));
                        body.add(feedback); body.add(Box.createVerticalStrut(18));
                    }
                    applicationForm();
                }
            }
            showSteps(status);
            redraw();
        });
    }

    private void pending(SellerApplication latest) {
        body.add(note("An admin is reviewing your application. You can keep buying while you wait."));
        body.add(Box.createVerticalStrut(16));
        if (latest != null) {
            JPanel info = box(Color.decode("#F7F4EE"), null);
            JPanel grid = new JPanel(new GridLayout(2, 2, 24, 12)); grid.setOpaque(false);
            grid.add(Theme.fact("Shop name", latest.shopName()));
            grid.add(Theme.fact("Categories", String.join(", ", latest.categories())));
            grid.add(Theme.fact("Submitted", When.day(latest.submittedAt()) + ", " + When.clock(latest.submittedAt())));
            grid.add(Theme.fact("Application", "#" + latest.id()));
            info.add(grid);
            body.add(info); body.add(Box.createVerticalStrut(18));
        }
        JPanel actions = new JPanel(new BorderLayout()); actions.setOpaque(false);
        actions.add(historyLink(), BorderLayout.WEST);
        actions.add(Theme.button("Refresh status", this::load), BorderLayout.EAST);
        actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        body.add(actions);
    }

    private void applicationForm() {
        JPanel info = box(Color.decode("#F7F4EE"), null);
        JPanel ids = new JPanel(new GridLayout(1, 2, 24, 0)); ids.setOpaque(false);
        ids.add(Theme.fact("Student", firstName() + " · " + app.user().studentId()));
        ids.add(Theme.fact("School email", app.user().email()));
        info.add(ids);
        body.add(info); body.add(Box.createVerticalStrut(20));

        JTextField shop = new JTextField();
        shop.putClientProperty("JTextField.placeholderText", "e.g. " + firstName() + "'s Sweets");
        shop.setFont(Theme.BODY.deriveFont(15f));
        JLabel shopCount = Theme.muted("0/80");
        body.add(labelRow("Shop name", shopCount, shop)); body.add(Box.createVerticalStrut(6));
        shop.setMaximumSize(new Dimension(Integer.MAX_VALUE, Theme.FIELD_HEIGHT + 2)); shop.setPreferredSize(new Dimension(300, Theme.FIELD_HEIGHT + 2));
        shop.getAccessibleContext().setAccessibleName("Shop name");
        body.add(shop); body.add(Box.createVerticalStrut(20));

        JLabel what = Theme.label("What will you sell"); what.setFont(Theme.MEDIUM.deriveFont(14f));
        body.add(what); body.add(Box.createVerticalStrut(8));
        List<JCheckBox> categories = new ArrayList<>(); JPanel picks = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); picks.setOpaque(false);
        picks.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        for (String value : new String[]{"Meals", "Snacks", "Drinks", "Desserts"}) { JCheckBox check = Theme.chipCheck(value); categories.add(check); picks.add(check); }
        picks.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        body.add(picks); body.add(Box.createVerticalStrut(20));

        JTextArea reason = new JTextArea(4, 35) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                if (!getText().isEmpty()) return;
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(Color.decode("#8C8073")); g.setFont(getFont()); Insets in = getInsets();
                g.drawString("Tell the admin what you plan to make and when you are on campus", in.left, in.top + g.getFontMetrics().getAscent()); g.dispose();
            }
        };
        reason.setLineWrap(true); reason.setWrapStyleWord(true); reason.setFont(Theme.BODY.deriveFont(15f));
        reason.setMargin(new java.awt.Insets(10, 12, 10, 12));
        reason.getAccessibleContext().setAccessibleName("Why would you like to sell");
        JLabel reasonCount = Theme.muted("0/2,000");
        body.add(labelRow("Why would you like to sell", reasonCount, reason)); body.add(Box.createVerticalStrut(6));
        JScrollPane reasonScroll = new JScrollPane(reason);
        reasonScroll.setBorder(new Theme.RoundBorder(Theme.LINE_STRONG, 10));
        reasonScroll.setPreferredSize(new Dimension(300, 112)); reasonScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 112));
        body.add(reasonScroll); body.add(Box.createVerticalStrut(20));

        JPanel rules = box(Theme.WHITE, Theme.LINE);
        JLabel rulesTitle = Theme.label("Marketplace rules"); rulesTitle.setFont(Theme.BOLD.deriveFont(14.5f));
        rules.add(rulesTitle); rules.add(Box.createVerticalStrut(10));
        JPanel list = new JPanel(new GridLayout(0, 3, 12, 8)); list.setOpaque(false);
        for (String rule : new String[]{"Accurate food and stock details", "Handle food safely", "Respect fellow students", "Show up for agreed pickups"}) {
            JLabel item = Theme.label(rule); item.setIcon(new Icons("check", 15, Theme.MUTED)); item.setIconTextGap(8);
            list.add(item);
        }
        rules.add(list); rules.add(Box.createVerticalStrut(8));
        rules.add(Theme.muted("Payment is cash on pickup only. No delivery or online payments."));
        rules.add(Box.createVerticalStrut(14));
        JCheckBox agreement = new JCheckBox("I agree to follow the marketplace rules"); agreement.setOpaque(false);
        agreement.setFont(Theme.BODY.deriveFont(14.5f)); agreement.setIconTextGap(10);
        rules.add(agreement);
        body.add(rules); body.add(Box.createVerticalStrut(20));

        JButton submit = Theme.primary("Submit application", () -> {});
        Runnable check = () -> {
            shopCount.setText(shop.getText().length() + "/80");
            reasonCount.setText(String.format("%,d/2,000", reason.getText().length()));
            boolean ready = !shop.getText().isBlank() && !reason.getText().isBlank() && agreement.isSelected()
                    && categories.stream().anyMatch(AbstractButton::isSelected);
            // Stays clickable either way, so the service can explain anything that is missing.
            submit.setBackground(ready ? Theme.INK : Theme.SOFT); submit.setForeground(ready ? Theme.CREAM : Theme.MUTED);
            submit.putClientProperty("FlatLaf.style", ready ? "borderColor:#2e2925; hoverBorderColor:#45403a; hoverBackground:#45403a; pressedBackground:#1f1b18"
                    : "borderColor:#ece4d6; hoverBorderColor:#e3d9c8; hoverBackground:#e3d9c8; pressedBackground:#d9cdb9");
        };
        DocumentListener changes = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { check.run(); } public void removeUpdate(DocumentEvent e) { check.run(); } public void changedUpdate(DocumentEvent e) { check.run(); }
        };
        shop.getDocument().addDocumentListener(changes); reason.getDocument().addDocumentListener(changes);
        agreement.addItemListener(e -> check.run()); categories.forEach(c -> c.addItemListener(e -> check.run()));
        check.run();
        submit.addActionListener(e -> {
            if (busy || !current()) return;
            ApplicationDraft draft = new ApplicationDraft(shop.getText(), reason.getText(), categories.stream().filter(AbstractButton::isSelected).map(AbstractButton::getText).toList(), agreement.isSelected());
            busy = true; submit.setEnabled(false); submit.setText("Submitting…");
            Tasks.run(this, () -> app.service().submitApplication(actor, draft), saved -> {
                if (current()) { JOptionPane.showMessageDialog(this, "Application submitted. An admin will review it."); busy = false; load(); }
            }, () -> { busy = false; submit.setEnabled(true); submit.setText("Submit application"); });
        });
        JPanel footer = new JPanel(new BorderLayout()); footer.setOpaque(false);
        footer.add(historyLink(), BorderLayout.WEST); footer.add(submit, BorderLayout.EAST);
        footer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        body.add(footer);
    }

    private void showSteps(String status) {
        steps.removeAll();
        steps.add(Theme.heading("How selling works", 20)); steps.add(Box.createVerticalStrut(16));
        int at = switch (status) { case "PENDING" -> 1; case "APPROVED" -> 2; default -> 0; };
        String[][] items = {{"Apply", "Fill in this form once."}, {"Admin review", "An admin checks your application."}, {"Post your food", "Add listings, set stock and pickup spots."}};
        for (int i = 0; i < items.length; i++) {
            steps.add(step(i, items[i][0], items[i][1], i < at, i == at));
            steps.add(Box.createVerticalStrut(14));
        }
        steps.add(Theme.divider()); steps.add(Box.createVerticalStrut(14));
        JTextArea note = Theme.prose("Buyers reserve your stock in the app, then pay you in cash when they pick it up on campus.");
        note.setForeground(Theme.MUTED); note.setFont(Theme.BODY.deriveFont(13.5f));
        steps.add(note);
        steps.revalidate(); steps.repaint();
    }

    private JComponent step(int index, String title, String detail, boolean done, boolean now) {
        JPanel row = new JPanel(new BorderLayout(12, 0)); row.setOpaque(false);
        JLabel number = new JLabel(done ? "" : Integer.toString(index + 1), SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(now ? Theme.INK : done ? Theme.GREEN_SOFT : Theme.SOFT); g.fillOval(0, 0, 27, 27);
                if (done) new Icons("check", 15, Theme.GREEN, 2.2f).paintIcon(this, g, 6, 6);
                g.dispose(); super.paintComponent(graphics);
            }
        };
        number.setFont(Theme.BOLD.deriveFont(12.5f)); number.setForeground(now ? Theme.CREAM : Theme.INK);
        number.setPreferredSize(new Dimension(28, 28));
        JPanel numberHolder = new JPanel(new BorderLayout()); numberHolder.setOpaque(false); numberHolder.add(number, BorderLayout.NORTH);
        row.add(numberHolder, BorderLayout.WEST);
        JPanel text = Theme.column();
        JPanel titleLine = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); titleLine.setOpaque(false);
        JLabel name = Theme.label(title); name.setFont(Theme.BOLD.deriveFont(15f)); titleLine.add(name);
        if (now) { JLabel when = Theme.muted("  ·  now"); when.setFont(Theme.BODY.deriveFont(14.5f)); titleLine.add(when); }
        text.add(titleLine);
        JTextArea d = Theme.prose(detail); d.setForeground(Theme.MUTED); d.setFont(Theme.BODY.deriveFont(13.5f)); text.add(d);
        row.add(text);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        return row;
    }

    private JComponent labelRow(String label, JLabel counter, JComponent field) {
        JPanel row = new JPanel(new BorderLayout()); row.setOpaque(false);
        JLabel name = Theme.label(label); name.setFont(Theme.MEDIUM.deriveFont(14f)); name.setLabelFor(field);
        row.add(name, BorderLayout.WEST); row.add(counter, BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        return row;
    }

    /** Rounded box used for the student info, rules and feedback blocks. */
    private static JPanel box(Color fill, Color line) {
        JPanel panel = new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(fill); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                if (line != null) { g.setColor(line); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12); }
                g.dispose();
            }
            @Override protected void addImpl(Component component, Object constraints, int index) {
                if (component instanceof JComponent child) child.setAlignmentX(LEFT_ALIGNMENT);
                super.addImpl(component, constraints, index);
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        return panel;
    }

    private JComponent historyLink() {
        JButton link = Theme.link("View application history", this::history);
        java.util.Map<java.awt.font.TextAttribute, Object> underline = new java.util.HashMap<>();
        underline.put(java.awt.font.TextAttribute.UNDERLINE, java.awt.font.TextAttribute.UNDERLINE_ON);
        link.setFont(Theme.BODY.deriveFont(14.5f).deriveFont(underline));
        return link;
    }

    private String firstName() { String n = app.user().fullName(); return n == null || n.isBlank() ? "You" : n.strip().split("\\s+")[0]; }

    private static JTextArea note(String text) {
        JTextArea area = Theme.prose(text); area.setForeground(Theme.MUTED); area.setFont(Theme.BODY.deriveFont(15f));
        return area;
    }

    private void history() {
        Tasks.run(this, () -> app.service().myApplications(actor), records -> {
            if (!current()) return;
            JPanel entries = Theme.column();
            if (records.isEmpty()) entries.add(new JLabel("You have not submitted an application yet."));
            for (var record : records) {
                entries.add(Theme.heading("#" + record.id() + " · " + Theme.friendly(record.status()), 17));
                JTextArea text = Theme.prose(record.shopName() + "\nSubmitted: " + record.submittedAt() + (record.rejectionReason() == null ? "" : "\nReview: " + record.rejectionReason()));
                entries.add(text);
                entries.add(Box.createVerticalStrut(12));
            }
            JScrollPane scroll = Theme.scroll(entries); scroll.setPreferredSize(new Dimension(560, 350));
            JOptionPane.showMessageDialog(this, scroll, "Your application history", JOptionPane.PLAIN_MESSAGE);
        });
    }

    private void redraw() { body.revalidate(); body.repaint(); }
}

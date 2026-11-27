package com.campusbites.ui;

import com.campusbites.model.ApplicationDraft;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** The seller application and its current, refreshable review status. */
public final class SellerApplicationPanel extends JPanel {
    private final AppWindow app;
    private final long actor, screen;
    private final JPanel body = Theme.column();
    private boolean busy;

    public SellerApplicationPanel(AppWindow app) {
        super(new BorderLayout(16, 16)); this.app = app;
        actor = app.user().id(); screen = app.screenVersion();
        add(Theme.row(Theme.heading("Bring something good to campus", 25),
                Theme.button("Refresh status", this::load)), BorderLayout.NORTH);
        Theme.Card card = new Theme.Card(); card.add(body, BorderLayout.NORTH); add(Theme.scroll(card));
        load();
    }
    private boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }
    private void load() {
        if (busy) return;
        body.removeAll(); body.add(new JLabel("Checking your seller application…")); redraw();
        Tasks.run(this, () -> app.service().sellerStatus(actor), profile -> {
            if (!current()) return;
            body.removeAll();
            body.add(Theme.badge(profile.status().replace('_', ' '),
                    profile.status().equals("REJECTED") ? Theme.RED : profile.status().equals("APPROVED") ? Theme.GREEN : Theme.YELLOW));
            body.add(Box.createVerticalStrut(16));
            if (profile.status().equals("PENDING")) {
                body.add(text("Your application is waiting for administrator review. You can continue buying while you wait. Refresh this page to check for a decision."));
            } else if (profile.status().equals("APPROVED")) {
                body.add(text("You're approved to sell. Individual listings do not need approval."));
                body.add(Theme.primary("Open seller dashboard", () -> app.navigate("Sell Food")));
            } else {
                if (profile.status().equals("REJECTED")) {
                    body.add(Theme.heading("Review feedback", 19));
                    JScrollPane review = Theme.scroll(text(profile.reviewReason()));
                    review.setPreferredSize(new Dimension(500, 130)); review.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150)); body.add(review);
                    body.add(text("You may submit a new application. Your earlier application remains in your history."));
                } else body.add(text("Apply once to share your food with fellow students. An administrator reviews your application before you can create listings."));
                applicationForm();
            }
            body.add(Box.createVerticalStrut(16));
            body.add(Theme.button("View application history", this::history)); redraw();
        });
    }
    private void applicationForm() {
        JTextField identity = new JTextField(app.user().fullName() + " · " + app.user().studentId() + " · " + app.user().email()); identity.setEditable(false);
        AuthPanel.field(body, "Your student account", identity);
        JTextField shop = new JTextField(); AuthPanel.field(body, "Proposed shop name * (maximum 80 characters)", shop);
        body.add(Box.createVerticalStrut(12)); body.add(new JLabel("Intended food categories *"));
        List<JCheckBox> categories = new ArrayList<>(); JPanel picks = Theme.row();
        for (String value : new String[]{"Meals", "Snacks", "Drinks", "Desserts"}) { JCheckBox check = new JCheckBox(value); categories.add(check); picks.add(check); } body.add(picks);
        JTextArea reason = new JTextArea(4, 35); reason.setLineWrap(true); reason.setWrapStyleWord(true);
        AuthPanel.field(body, "Why would you like to sell? * (maximum 2,000 characters)", new JScrollPane(reason));
        body.add(Box.createVerticalStrut(12));
        body.add(text("Marketplace rules: provide accurate food and stock information, handle food responsibly, respect fellow students, and fulfill agreed campus pickups. Payment is cash on pickup only. No delivery or online payments."));
        JCheckBox agreement = new JCheckBox("I agree to follow the marketplace rules *"); body.add(agreement);
        JButton submit = Theme.primary("Submit seller application", () -> {});
        submit.addActionListener(e -> {
            if (busy || !current()) return;
            ApplicationDraft draft = new ApplicationDraft(shop.getText(), reason.getText(), categories.stream().filter(AbstractButton::isSelected).map(AbstractButton::getText).toList(), agreement.isSelected());
            busy = true; submit.setEnabled(false); submit.setText("Submitting…");
            Tasks.run(this, () -> app.service().submitApplication(actor, draft), saved -> {
                if (current()) { JOptionPane.showMessageDialog(this, "Application submitted. Your administrator will review it."); busy = false; load(); }
            }, () -> { busy = false; submit.setEnabled(true); submit.setText("Submit seller application"); });
        });
        body.add(Box.createVerticalStrut(16)); body.add(submit);
    }
    private void history() {
        Tasks.run(this, () -> app.service().myApplications(actor), records -> {
            if (!current()) return;
            JPanel entries = Theme.column();
            if (records.isEmpty()) entries.add(new JLabel("You have not submitted an application yet."));
            for (var record : records) {
                entries.add(Theme.heading("#" + record.id() + " · " + record.status(), 17));
                entries.add(text(record.shopName() + "\nSubmitted: " + record.submittedAt() + "\n" + (record.rejectionReason() == null ? "" : "Review: " + record.rejectionReason())));
                entries.add(Box.createVerticalStrut(12));
            }
            JScrollPane scroll = Theme.scroll(entries); scroll.setPreferredSize(new Dimension(560, 350));
            JOptionPane.showMessageDialog(this, scroll, "Your application history", JOptionPane.PLAIN_MESSAGE);
        });
    }
    private static JTextArea text(String message) {
        JTextArea area = new JTextArea(message == null ? "" : message); area.setEditable(false); area.setOpaque(false);
        area.setLineWrap(true); area.setWrapStyleWord(true); area.setFont(UIManager.getFont("Label.font"));
        area.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110)); return area;
    }
    private void redraw() { body.revalidate(); body.repaint(); }
}

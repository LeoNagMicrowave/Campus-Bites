package com.campusbites.ui;

import java.awt.*;
import javax.swing.*;

public final class ProfilePanel extends JPanel {
    public ProfilePanel(AppWindow app) {
        super(new BorderLayout(15, 15));
        long actor = app.user().id();
        Theme.Card card = new Theme.Card();
        JPanel form = Theme.column(); form.add(Theme.heading("Your seat at the table", 30));
        JTextField name = new JTextField(app.user().fullName());
        AuthPanel.field(form, "Display name", name);
        form.add(Box.createVerticalStrut(20)); form.add(Theme.label("Student ID: " + app.user().studentId()));
        form.add(Theme.prose("School email: " + app.user().email()));
        form.add(Box.createVerticalStrut(12)); form.add(Theme.status(app.user().accountStatus()));
        form.add(Box.createVerticalStrut(20));
        JLabel counts = new JLabel("Loading your campus activity…"); form.add(counts);
        JPanel activity = new JPanel(new GridLayout(1, 3, 12, 0)); activity.setOpaque(false);
        Tasks.run(this, () -> app.service().profileCounts(actor), result -> {
            counts.setText("Your activity · purchases and sales include all recorded statuses");
            activity.add(stat("Current listings", result.activeListings()));
            activity.add(stat("Purchases", result.purchases())); activity.add(stat("Sales", result.sales()));
            activity.revalidate(); activity.repaint();
        });
        form.add(Box.createVerticalStrut(20));
        JButton save = Theme.primary("Save display name", () -> {});
        save.addActionListener(e -> {
            String value = name.getText(); save.setEnabled(false);
            Tasks.run(this, () -> app.service().updateName(actor, value), updated -> {
                if (app.user() != null && app.user().id() == actor) {
                    app.setUser(updated); JOptionPane.showMessageDialog(this, "Your profile is updated.");
                }
            }, () -> save.setEnabled(true));
        });
        form.add(save); form.add(Box.createVerticalStrut(16));
        JPanel seller = Theme.column(); seller.add(Theme.heading("Your seller journey", 22));
        JLabel sellerStatus = Theme.label("Checking verification…"); seller.add(sellerStatus);
        JTextArea explanation = Theme.prose(""); seller.add(explanation);
        JButton apply = Theme.primary("Apply to become a seller", () -> app.navigate("Sell Food")); seller.add(apply);
        Tasks.run(this, () -> app.service().sellerStatus(actor), state -> {
            sellerStatus.setText(state.status().replace('_', ' '));
            boolean approved = state.status().equals("APPROVED");
            apply.setText(approved ? "Open seller dashboard" : "View seller application");
            explanation.setText(approved ? "You're verified! " + (state.shopName() == null || state.shopName().isBlank() ? "Share food with your campus." : state.shopName())
                    : state.status().equals("REJECTED") ? "Application reason: " + state.reviewReason()
                    : state.status().equals("PENDING") ? "Your application is waiting for administrator review."
                    : "Apply once. Once approved, you can post your food listings freely.");
        });
        form.add(seller); form.add(Box.createVerticalStrut(16)); form.add(Theme.button("Log out", app::logout));
        card.add(form, BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(0, 16)); body.setOpaque(false); body.add(activity, BorderLayout.NORTH); body.add(card);
        add(Theme.scroll(body));
    }

    private Theme.Card stat(String label, int count) {
        Theme.Card card = new Theme.Card(); card.add(Theme.heading(Integer.toString(count), 28));
        card.add(Theme.label(label), BorderLayout.SOUTH); return card;
    }
}

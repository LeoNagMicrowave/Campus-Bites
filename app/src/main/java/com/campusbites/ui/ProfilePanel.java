package com.campusbites.ui;

import java.awt.*;
import javax.swing.*;

/** Profile from the design: who you are on the left, your activity and selling status on the right. */
public final class ProfilePanel extends JPanel {
    public ProfilePanel(AppWindow app) {
        super(new BorderLayout(16, 0));
        setOpaque(false);
        long actor = app.user().id();

        // Left: identity and display name.
        Theme.Card card = new Theme.Card(new BorderLayout(), Theme.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        JPanel form = Theme.column();
        JPanel who = new JPanel(new BorderLayout(16, 0)); who.setOpaque(false);
        JPanel picture = Theme.column();
        JComponent avatar = Avatars.of(app.user().id(), app.user().fullName(), 64); picture.add(avatar);
        JButton change = Theme.link("Change photo", () -> {});
        change.setFont(Theme.MEDIUM.deriveFont(12.5f)); change.setForeground(Theme.MUTED);
        change.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setAcceptAllFileFilterUsed(false);
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Pictures · JPG, JPEG, PNG", "jpg", "jpeg", "png"));
            if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
            java.nio.file.Path source = chooser.getSelectedFile().toPath(); change.setEnabled(false);
            Tasks.run(this, () -> { Avatars.save(actor, source); return true; }, saved -> {
                if (app.user() != null && app.user().id() == actor) app.navigate("Profile");
            }, () -> change.setEnabled(true));
        });
        picture.add(change);
        who.add(picture, BorderLayout.WEST);
        JPanel names = new JPanel(new GridLayout(2, 1, 0, 2)); names.setOpaque(false);
        JLabel name = Theme.heading(app.user().fullName(), 24); names.add(name);
        JPanel role = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); role.setOpaque(false);
        role.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        role.add(Theme.muted("Student")); role.add(Theme.status(app.user().accountStatus()));
        names.add(role);
        JPanel namesHolder = new JPanel(new GridBagLayout()); namesHolder.setOpaque(false);
        GridBagConstraints at = new GridBagConstraints(); at.anchor = GridBagConstraints.WEST; at.weightx = 1; at.fill = GridBagConstraints.HORIZONTAL;
        namesHolder.add(names, at);
        who.add(namesHolder);
        who.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        form.add(who); form.add(Box.createVerticalStrut(24));

        JLabel caption = Theme.label("Display name"); caption.setFont(Theme.MEDIUM.deriveFont(14f));
        form.add(caption); form.add(Box.createVerticalStrut(6));
        JTextField field = new JTextField(app.user().fullName());
        field.getAccessibleContext().setAccessibleName("Display name"); caption.setLabelFor(field);
        field.setFont(Theme.BODY.deriveFont(15f));
        JButton save = Theme.soft("Save name", () -> {});
        save.addActionListener(e -> {
            String value = field.getText(); save.setEnabled(false);
            Tasks.run(this, () -> app.service().updateName(actor, value), updated -> {
                if (app.user() != null && app.user().id() == actor) {
                    app.setUser(updated); name.setText(updated.fullName());
                    JOptionPane.showMessageDialog(this, "Your profile is updated.");
                }
            }, () -> save.setEnabled(true));
        });
        JPanel line = new JPanel(new BorderLayout(8, 0)); line.setOpaque(false);
        line.add(field); line.add(save, BorderLayout.EAST);
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, Theme.FIELD_HEIGHT + 2));
        field.setPreferredSize(new Dimension(200, Theme.FIELD_HEIGHT));
        form.add(line); form.add(Box.createVerticalStrut(6));
        form.add(Theme.muted("Shown to sellers and buyers in orders and messages"));
        form.add(Box.createVerticalStrut(22)); form.add(Theme.divider()); form.add(Box.createVerticalStrut(20));
        JPanel ids = new JPanel(new GridLayout(1, 2, 24, 0)); ids.setOpaque(false);
        ids.add(Theme.fact("Student ID", app.user().studentId())); ids.add(Theme.fact("School email", app.user().email()));
        ids.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        form.add(ids);
        card.add(form, BorderLayout.NORTH);

        // Right: activity and selling.
        JPanel side = Theme.column();
        Theme.Card activity = new Theme.Card(new BorderLayout(0, 8), Theme.WHITE);
        activity.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        activity.add(Theme.heading("Activity", 18), BorderLayout.NORTH);
        JPanel rows = Theme.column();
        activity.add(rows);
        JLabel note = Theme.caption("Counts include cancelled and rejected orders");
        note.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        activity.add(note, BorderLayout.SOUTH);
        rows.add(Theme.muted("Loading your campus activity…"));
        Tasks.run(this, () -> app.service().profileCounts(actor), result -> {
            rows.removeAll();
            rows.add(stat("Purchases", result.purchases(), true));
            rows.add(stat("Sales", result.sales(), true));
            rows.add(stat("Current listings", result.activeListings(), false));
            rows.revalidate(); rows.repaint();
        });
        side.add(activity); side.add(Box.createVerticalStrut(16));

        Theme.Card selling = new Theme.Card(new BorderLayout(0, 10), Theme.WHITE);
        selling.setBorder(BorderFactory.createEmptyBorder(20, 24, 22, 24));
        JPanel sellingHead = new JPanel(new BorderLayout()); sellingHead.setOpaque(false);
        sellingHead.add(Theme.heading("Selling", 18), BorderLayout.WEST);
        JPanel tagHolder = new JPanel(new GridBagLayout()); tagHolder.setOpaque(false);
        sellingHead.add(tagHolder, BorderLayout.EAST);
        selling.add(sellingHead, BorderLayout.NORTH);
        JTextArea explanation = Theme.prose("Checking your seller status…"); explanation.setForeground(Theme.MUTED);
        selling.add(explanation);
        JButton apply = Theme.button("Apply to sell", () -> app.navigate("Sell Food"));
        JPanel applyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); applyRow.setOpaque(false); applyRow.add(apply);
        selling.add(applyRow, BorderLayout.SOUTH);
        Tasks.run(this, () -> app.service().sellerStatus(actor), state -> {
            tagHolder.removeAll(); tagHolder.add(Theme.status(state.status())); tagHolder.revalidate();
            String status = state.status();
            apply.setText(switch (status) { case "APPROVED" -> "Open your shop"; case "PENDING" -> "View application"; case "REJECTED" -> "Apply again"; default -> "Apply to sell"; });
            explanation.setText(switch (status) {
                case "APPROVED" -> "You're a verified seller" + (state.shopName() == null || state.shopName().isBlank() ? "." : " as " + state.shopName() + ".");
                case "PENDING" -> "Your application is waiting for an admin to review it.";
                case "REJECTED" -> "Your last application wasn't approved: " + state.reviewReason();
                default -> "Apply once. After an admin approves you, you can post your own food.";
            });
        });
        side.add(selling);
        JPanel sideHolder = new JPanel(new BorderLayout()); sideHolder.setOpaque(false);
        sideHolder.add(side, BorderLayout.NORTH); sideHolder.setPreferredSize(new Dimension(300, 200));

        JPanel left = new JPanel(new BorderLayout()); left.setOpaque(false); left.add(card, BorderLayout.NORTH);
        add(Theme.scroll(left)); add(sideHolder, BorderLayout.EAST);
    }

    private JComponent stat(String label, int count, boolean divider) {
        JPanel row = new JPanel(new BorderLayout()); row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                divider ? BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE) : BorderFactory.createEmptyBorder(),
                BorderFactory.createEmptyBorder(10, 0, 10, 0)));
        JLabel name = Theme.label(label); name.setFont(Theme.BODY.deriveFont(15f));
        JLabel value = Theme.label(Integer.toString(count)); value.setFont(Theme.DISPLAY.deriveFont(20f));
        row.add(name, BorderLayout.WEST); row.add(value, BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        return row;
    }
}

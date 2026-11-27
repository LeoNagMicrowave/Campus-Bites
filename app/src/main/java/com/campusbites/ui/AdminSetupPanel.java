package com.campusbites.ui;

import com.campusbites.service.MarketplaceService;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.Arrays;
import javax.swing.*;

/** Explicit local one-time setup; public registration never opens this form. */
public final class AdminSetupPanel extends JPanel {
    private boolean busy;

    public AdminSetupPanel(MarketplaceService service, Runnable done) {
        super(new BorderLayout(24, 24));
        setBorder(BorderFactory.createEmptyBorder(32, 48, 32, 48));
        Theme.Card card = new Theme.Card();
        JPanel form = Theme.column();
        form.add(Theme.heading("Campus Bites · Administrator setup", 27));
        form.add(new JLabel("Create the one local administrator. Keep these credentials private."));
        JTextField name = new JTextField(), username = new JTextField(), email = new JTextField();
        JPasswordField password = new JPasswordField(), confirm = new JPasswordField();
        AuthPanel.field(form, "Administrator full name *", name);
        AuthPanel.field(form, "Administrator username *", username);
        AuthPanel.field(form, "Email *", email);
        AuthPanel.field(form, "Password (at least 8 characters) *", password);
        AuthPanel.field(form, "Confirm password *", confirm);
        JCheckBox visible = new JCheckBox("Show passwords");
        char echo = password.getEchoChar();
        visible.addActionListener(e -> { password.setEchoChar(visible.isSelected() ? (char) 0 : echo); confirm.setEchoChar(visible.isSelected() ? (char) 0 : echo); });
        form.add(visible);
        JButton save = Theme.primary("Create administrator", () -> {});
        save.addActionListener(e -> {
            if (busy) return;
            char[] secret = password.getPassword(), repeated = confirm.getPassword();
            boolean matches = Arrays.equals(secret, repeated); Arrays.fill(repeated, '\0');
            if (!matches) { Arrays.fill(secret, '\0'); Tasks.error(this, new IllegalArgumentException("Passwords do not match.")); return; }
            String fullName = name.getText(), identifier = username.getText(), address = email.getText();
            busy = true; save.setEnabled(false); save.setText("Creating administrator…");
            Tasks.run(this, () -> {
                try { return service.setupAdmin(fullName, identifier, address, secret); }
                finally { Arrays.fill(secret, '\0'); }
            }, account -> {
                password.setText(""); confirm.setText("");
                JOptionPane.showMessageDialog(this, "Administrator created. Sign in with your chosen credentials.");
                done.run();
            }, () -> { busy = false; save.setEnabled(true); save.setText("Create administrator"); });
        });
        form.add(Box.createVerticalStrut(16)); form.add(save);
        form.add(Box.createVerticalStrut(16));
        JTextArea note = new JTextArea("Setup works only while no administrator exists. There is no default password or public administrator registration. Record your credentials securely; automatic password recovery is not provided.");
        note.setEditable(false); note.setLineWrap(true); note.setWrapStyleWord(true); note.setOpaque(false);
        note.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90)); form.add(note);
        card.add(form, BorderLayout.NORTH); add(Theme.scroll(card));
    }
}

package com.campusbites.ui;

import com.campusbites.service.MarketplaceService;
import java.awt.*;
import java.util.Arrays;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** First-time setup from the design: one centred card that creates the only administrator. */
public final class AdminSetupPanel extends JPanel {
    private boolean busy;

    public AdminSetupPanel(MarketplaceService service, Runnable done) {
        super(new BorderLayout());
        setBackground(Theme.CREAM);
        JPanel column = Theme.column();
        column.setBorder(BorderFactory.createEmptyBorder(36, 0, 36, 0));

        JPanel brand = new JPanel(new BorderLayout(10, 0)); brand.setOpaque(false);
        brand.add(new JLabel(AppWindow.bear()), BorderLayout.WEST);
        JPanel words = new JPanel(new GridLayout(2, 1)); words.setOpaque(false);
        JLabel name = Theme.label("Campus Bites"); name.setFont(Theme.BOLD.deriveFont(19f));
        words.add(name); words.add(Theme.muted("First-time setup"));
        JPanel wordsHolder = new JPanel(new GridBagLayout()); wordsHolder.setOpaque(false);
        GridBagConstraints toLeft = new GridBagConstraints(); toLeft.anchor = GridBagConstraints.WEST; toLeft.weightx = 1; toLeft.fill = GridBagConstraints.HORIZONTAL;
        wordsHolder.add(words, toLeft);
        brand.add(wordsHolder, BorderLayout.CENTER);
        brand.setMaximumSize(new Dimension(480, 56));
        column.add(brand); column.add(Box.createVerticalStrut(18));

        Theme.Card card = new Theme.Card(new BorderLayout(), Theme.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(30, 32, 32, 32));
        JPanel form = Theme.column();
        form.add(Theme.heading("Create the administrator", 28)); form.add(Box.createVerticalStrut(8));
        JTextArea intro = Theme.prose("This account approves sellers and manages the marketplace on this computer. You can only create one.");
        intro.setForeground(Theme.MUTED); intro.setFont(Theme.BODY.deriveFont(15f)); form.add(intro);

        JTextField fullName = new JTextField(), username = new JTextField(), email = new JTextField();
        JPasswordField password = new JPasswordField(), confirm = new JPasswordField();
        fullName.putClientProperty("JTextField.placeholderText", "e.g. Maria Santos");
        username.putClientProperty("JTextField.placeholderText", "admin");
        email.putClientProperty("JTextField.placeholderText", "name@" + service.allowedSchoolDomains().split(",")[0].strip());
        for (JPasswordField field : new JPasswordField[]{password, confirm}) field.putClientProperty("FlatLaf.style", "showRevealButton:true");
        for (JTextField field : new JTextField[]{fullName, username, email, password, confirm}) field.setFont(Theme.BODY.deriveFont(15f));

        AuthPanel.field(form, "Full name", fullName);
        JPanel pair = new JPanel(new GridLayout(1, 2, 12, 0)); pair.setOpaque(false);
        JPanel left = Theme.column(), right = Theme.column();
        AuthPanel.field(left, "Username", username); AuthPanel.field(right, "Email", email);
        pair.add(left); pair.add(right); pair.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
        form.add(pair);
        AuthPanel.field(form, "Password", password);
        form.add(Box.createVerticalStrut(6)); form.add(Theme.caption("At least 8 characters"));
        AuthPanel.field(form, "Confirm password", confirm);
        form.add(Box.createVerticalStrut(18));

        JPanel note = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.decode("#F7F4EE")); g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); g.dispose();
            }
        };
        note.setOpaque(false); note.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JLabel lock = new JLabel(new Icons("lock", 16, Theme.MUTED)); lock.setVerticalAlignment(SwingConstants.TOP);
        note.add(lock, BorderLayout.WEST);
        JTextArea warning = Theme.prose("There's no default password and no password recovery. Write these details down somewhere safe before you continue.");
        warning.setFont(Theme.BODY.deriveFont(13.5f)); warning.setForeground(Color.decode("#4A4740"));
        note.add(warning);
        note.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        form.add(note); form.add(Box.createVerticalStrut(18));

        JButton save = Theme.primary("Create administrator", () -> {});
        save.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48)); save.setPreferredSize(new Dimension(300, 48));
        Runnable check = () -> {
            boolean ready = !fullName.getText().isBlank() && !username.getText().isBlank() && !email.getText().isBlank()
                    && password.getPassword().length >= 8 && confirm.getPassword().length >= 8;
            // Stays clickable either way, so the service can explain anything that is missing.
            save.setBackground(ready ? Theme.INK : Theme.SOFT); save.setForeground(ready ? Theme.CREAM : Theme.MUTED);
            save.putClientProperty("FlatLaf.style", ready ? "borderColor:#2e2925; hoverBorderColor:#45403a; hoverBackground:#45403a; pressedBackground:#1f1b18"
                    : "borderColor:#ece4d6; hoverBorderColor:#e3d9c8; hoverBackground:#e3d9c8; pressedBackground:#d9cdb9");
        };
        DocumentListener changes = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { check.run(); } public void removeUpdate(DocumentEvent e) { check.run(); } public void changedUpdate(DocumentEvent e) { check.run(); }
        };
        for (JTextField field : new JTextField[]{fullName, username, email, password, confirm}) field.getDocument().addDocumentListener(changes);
        check.run();
        save.addActionListener(e -> {
            if (busy) return;
            char[] secret = password.getPassword(), repeated = confirm.getPassword();
            boolean matches = Arrays.equals(secret, repeated); Arrays.fill(repeated, '\0');
            if (!matches) { Arrays.fill(secret, '\0'); Tasks.error(this, new IllegalArgumentException("Passwords do not match.")); return; }
            String nameText = fullName.getText(), identifier = username.getText(), address = email.getText();
            busy = true; save.setEnabled(false); save.setText("Creating administrator…");
            Tasks.run(this, () -> {
                try { return service.setupAdmin(nameText, identifier, address, secret); }
                finally { Arrays.fill(secret, '\0'); }
            }, account -> {
                password.setText(""); confirm.setText("");
                JOptionPane.showMessageDialog(this, "Administrator created. Log in with the details you chose.");
                done.run();
            }, () -> { busy = false; save.setEnabled(true); save.setText("Create administrator"); });
        });
        form.add(save);
        card.add(form, BorderLayout.NORTH);
        card.setMaximumSize(new Dimension(480, 2000));
        column.add(card); column.add(Box.createVerticalStrut(18));
        JLabel footer = Theme.muted("Only shown while this computer has no administrator");
        footer.setHorizontalAlignment(SwingConstants.CENTER); footer.setMaximumSize(new Dimension(480, 20));
        column.add(footer);
        for (Component c : column.getComponents()) if (c instanceof JComponent j) j.setAlignmentX(CENTER_ALIGNMENT);
        column.setMaximumSize(new Dimension(480, 2000));

        JPanel centre = new JPanel(new GridBagLayout()); centre.setOpaque(false);
        GridBagConstraints at = new GridBagConstraints(); at.anchor = GridBagConstraints.NORTH; at.weighty = 1; at.fill = GridBagConstraints.NONE;
        // Measured at the card's real width, so wrapped text is counted and nothing is cut off.
        JPanel sized = new JPanel(new BorderLayout()) {
            @Override public Dimension getPreferredSize() {
                column.setSize(480, Short.MAX_VALUE); column.invalidate(); column.validate();
                return new Dimension(480, column.getPreferredSize().height);
            }
        };
        sized.setOpaque(false); sized.add(column);
        centre.add(sized, at);
        add(Theme.scroll(centre));
    }
}

package com.campusbites.ui;

import com.campusbites.model.User;
import com.campusbites.service.MarketplaceService;
import java.awt.*;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/** Login and registration share a friendly, single-window entry screen. */
public final class AuthPanel extends JPanel implements Tasks.FailureFeedback {
    private boolean busy;
    private final JLabel feedback = Theme.label(" ");
    @Override public void failed(String message) { feedback.setForeground(Theme.RED); feedback.setText(message); feedback.setToolTipText(message); }
    public AuthPanel(MarketplaceService service, Consumer<User> onLogin) {
        super(new GridLayout(1, 2, 24, 0));
        setBorder(BorderFactory.createEmptyBorder(32, 32, 32, 32));
        // Left: the brand on the sidebar's beige, centred.
        Theme.Card story = new Theme.Card(new BorderLayout(0, 24), Theme.SIDEBAR);
        story.line(Theme.LINE);
        story.setBorder(BorderFactory.createEmptyBorder(40, 40, 36, 40));
        JPanel words = Theme.column();
        words.add(Theme.heading("Campus Bites", 34)); words.add(Box.createVerticalStrut(6));
        JLabel tagline = Theme.label("Your campus. Your cravings."); tagline.setFont(Theme.BODY.deriveFont(16f)); words.add(tagline);
        words.add(Box.createVerticalStrut(24));
        for (String[] line : new String[][]{{"tag", "Homemade meals, snacks and drinks from classmates"}, {"pin", "Pick up in the lobby, canteen or library"}, {"cash", "Pay cash when you pick it up"}}) {
            JLabel point = Theme.label(line[1]); point.setFont(Theme.BODY.deriveFont(15f));
            point.setIcon(new Icons(line[0], 18, Theme.INK)); point.setIconTextGap(12);
            words.add(point); words.add(Box.createVerticalStrut(12));
        }
        JPanel middle = new JPanel(new GridBagLayout()); middle.setOpaque(false);
        GridBagConstraints at = new GridBagConstraints(); at.anchor = GridBagConstraints.WEST; at.weightx = 1; at.fill = GridBagConstraints.HORIZONTAL;
        middle.add(words, at);
        story.add(middle);
        add(story);

        Theme.Card form = new Theme.Card();
        form.setBorder(BorderFactory.createEmptyBorder(28, 32, 28, 32));
        JTabbedPane tabs = new JTabbedPane();
        JPanel login = Theme.column();
        login.add(Theme.heading("Welcome back", 30));
        login.add(Box.createVerticalStrut(4)); login.add(Theme.muted("Log in with your student ID or school email."));
        JTextField identity = new JTextField();
        JPasswordField password = new JPasswordField();
        field(login, "Student ID / admin username or email", identity);
        field(login, "Password", password);
        login.add(passwordToggle(password));
        identity.putClientProperty("JTextField.placeholderText", "Your account ID or school email");
        JButton enter = Theme.primary("Log in", () -> {});
        enter.addActionListener(event -> {
            if (busy) return;
            busy = true;
            feedback.setForeground(Theme.BROWN); feedback.setText("Checking your account…");
            enter.setEnabled(false);
            char[] secret = password.getPassword();
            String identifier = identity.getText();
            Tasks.run(this, () -> {
                try { return service.login(identifier, secret); }
                finally { Arrays.fill(secret, '\0'); }
            }, user -> { password.setText(""); onLogin.accept(user); }, () -> { busy = false; enter.setEnabled(true); });
        });
        login.add(Box.createVerticalStrut(22)); enter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); login.add(enter);
        login.add(Box.createVerticalGlue());

        JPanel register = Theme.column();
        register.add(Theme.heading("Create your account", 30));
        register.add(Box.createVerticalStrut(4)); register.add(Theme.muted("Use your school email. Everyone starts as a buyer."));
        JTextField name = new JTextField(), student = new JTextField(), email = new JTextField();
        student.putClientProperty("JTextField.placeholderText", "12-14-2525");
        ((AbstractDocument) student.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override public void insertString(FilterBypass fb, int offset, String text, AttributeSet attrs) throws BadLocationException {
                replace(fb, offset, 0, text, attrs);
            }
            @Override public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
                String current = fb.getDocument().getText(0, fb.getDocument().getLength());
                String next = current.substring(0, offset) + (text == null ? "" : text) + current.substring(offset + length);
                if (next.matches("[0-9]{0,2}(-[0-9]{0,2}(-[0-9]{0,4})?)?")) {
                    fb.replace(offset, length, text, attrs);
                }
            }
        });
        JPasswordField pass = new JPasswordField(), confirm = new JPasswordField();
        field(register, "Full name", name); field(register, "Student ID (00-00-0000)", student);
        field(register, "School email", email); field(register, "Password (at least 8 characters)", pass);
        field(register, "Confirm password", confirm);
        register.add(passwordToggle(pass, confirm));
        JButton create = Theme.primary("Create account", () -> {});
        create.addActionListener(event -> {
            if (busy) return;
            char[] secret = pass.getPassword(), repeated = confirm.getPassword();
            if (!Arrays.equals(secret, repeated)) {
                Arrays.fill(secret, '\0'); Arrays.fill(repeated, '\0');
                Tasks.error(this, new IllegalArgumentException("Passwords do not match.")); return;
            }
            Arrays.fill(repeated, '\0');
            busy = true; create.setEnabled(false);
            feedback.setForeground(Theme.BROWN); feedback.setText("Creating your student account…");
            String fullName = name.getText(), studentId = student.getText(), schoolEmail = email.getText();
            Tasks.run(this, () -> {
                try { return service.register(fullName, studentId, schoolEmail, secret); }
                finally { Arrays.fill(secret, '\0'); }
            }, user -> { pass.setText(""); confirm.setText(""); onLogin.accept(user); }, () -> { busy = false; create.setEnabled(true); });
        });
        register.add(Box.createVerticalStrut(18)); create.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); register.add(create);
        register.add(Box.createVerticalStrut(12));
        JTextArea rules = Theme.prose("School accounts only. Apply to sell once you're in. Administrator accounts use a separate local setup.");
        rules.setForeground(Theme.MUTED); rules.setFont(Theme.BODY.deriveFont(13f)); register.add(rules);
        login.setBorder(BorderFactory.createEmptyBorder(18, 4, 0, 4)); register.setBorder(BorderFactory.createEmptyBorder(18, 4, 0, 4));
        form.setBorder(BorderFactory.createEmptyBorder(24, 30, 26, 30));
        tabs.addTab("Log in", Theme.scroll(login)); tabs.addTab("Create account", Theme.scroll(register));
        form.add(tabs);
        JPanel notices = Theme.column();
        feedback.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40)); notices.add(feedback);
        if (!service.schoolDomainsConfigured()) {
            JLabel setup = new JLabel("<html><b>School setup required</b><br>Set school.domains in campusbites.properties<br>to your school's email domain, then rerun the project.</html>");
            setup.setBorder(BorderFactory.createEmptyBorder(12, 8, 8, 8)); notices.add(setup);
        }
        form.add(notices, BorderLayout.SOUTH);
        add(form);
    }

    public static void field(JPanel parent, String label, JComponent input) {
        if (input instanceof JScrollPane scroll && scroll.getViewport().getView() instanceof JTextArea area && area.isEditable()) {
            scroll.setBorder(new Theme.RoundBorder(Theme.LINE_STRONG, 10));
            area.setMargin(new Insets(8, 10, 8, 10)); area.setFont(Theme.BODY.deriveFont(15f));
        }
        parent.add(Box.createVerticalStrut(14));
        JLabel caption = new JLabel(label); caption.setAlignmentX(LEFT_ALIGNMENT);
        caption.setFont(Theme.MEDIUM.deriveFont(14f)); caption.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        caption.setLabelFor(input);
        input.getAccessibleContext().setAccessibleName(label);
        parent.add(caption);
        input.setAlignmentX(LEFT_ALIGNMENT);
        input.setMaximumSize(new Dimension(Integer.MAX_VALUE, input instanceof JScrollPane ? 100 : Theme.FIELD_HEIGHT));
        input.setPreferredSize(new Dimension(300, input instanceof JScrollPane ? 90 : Theme.FIELD_HEIGHT));
        parent.add(input);
    }

    private static JCheckBox passwordToggle(JPasswordField... fields) {
        JCheckBox show = new JCheckBox("Show password"); show.setOpaque(false);
        char echo = fields[0].getEchoChar();
        show.addActionListener(event -> { for (JPasswordField field : fields) field.setEchoChar(show.isSelected() ? '\0' : echo); });
        return show;
    }
}

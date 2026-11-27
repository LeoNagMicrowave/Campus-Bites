package com.campusbites.ui;

import com.campusbites.model.User;
import com.campusbites.service.MarketplaceService;
import java.awt.*;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.swing.*;

/** Login and registration share a friendly, single-window entry screen. */
public final class AuthPanel extends JPanel implements Tasks.FailureFeedback {
    private boolean busy;
    private final JLabel feedback = Theme.label(" ");
    @Override public void failed(String message) { feedback.setForeground(Theme.RED); feedback.setText(message); feedback.setToolTipText(message); }
    public AuthPanel(MarketplaceService service, Consumer<User> onLogin) {
        super(new GridLayout(1, 2, 30, 0));
        setBorder(BorderFactory.createEmptyBorder(40, 40, 40, 40));
        Theme.Card story = new Theme.Card(new BorderLayout(), Theme.YELLOW);
        JPanel words = Theme.column();
        words.add(Theme.heading("CAMPUS", 42));
        words.add(Theme.heading("BITES", 56));
        words.add(Box.createVerticalStrut(16));
        words.add(Theme.heading("Good food.", 30));
        words.add(Theme.heading("Great campus company.", 25));
        words.add(Box.createVerticalStrut(12));
        words.add(new JLabel("<html>Homemade meals, study snacks & little treats.<br>Made by students. Shared with friends.<br>Pick up on campus. Pay cash on pickup.</html>"));
        story.add(words, BorderLayout.CENTER);
        story.add(new FoodArt(null, "Meals", 330, 160), BorderLayout.SOUTH);
        add(story);

        Theme.Card form = new Theme.Card();
        JTabbedPane tabs = new JTabbedPane();
        JPanel login = Theme.column();
        login.add(Theme.heading("Welcome back!", 30));
        login.add(new JLabel("A little hungry? You're in the right place."));
        JTextField identity = new JTextField();
        JPasswordField password = new JPasswordField();
        field(login, "Student ID / admin username or email", identity);
        field(login, "Password", password);
        login.add(passwordToggle(password));
        identity.putClientProperty("JTextField.placeholderText", "Your account ID or school email");
        JButton enter = Theme.primary("Let's eat · Log in", () -> {});
        enter.addActionListener(event -> {
            if (busy) return;
            busy = true;
            feedback.setForeground(Theme.BLUE); feedback.setText("Checking your account…");
            enter.setEnabled(false);
            char[] secret = password.getPassword();
            String identifier = identity.getText();
            Tasks.run(this, () -> {
                try { return service.login(identifier, secret); }
                finally { Arrays.fill(secret, '\0'); }
            }, user -> { password.setText(""); onLogin.accept(user); }, () -> { busy = false; enter.setEnabled(true); });
        });
        login.add(Box.createVerticalStrut(20)); login.add(enter);
        login.add(Box.createVerticalGlue());

        JPanel register = Theme.column();
        register.add(Theme.heading("Join the table", 28));
        JTextField name = new JTextField(), student = new JTextField(), email = new JTextField();
        JPasswordField pass = new JPasswordField(), confirm = new JPasswordField();
        field(register, "Full name", name); field(register, "Student ID", student);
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
            feedback.setForeground(Theme.BLUE); feedback.setText("Creating your student account…");
            String fullName = name.getText(), studentId = student.getText(), schoolEmail = email.getText();
            Tasks.run(this, () -> {
                try { return service.register(fullName, studentId, schoolEmail, secret); }
                finally { Arrays.fill(secret, '\0'); }
            }, user -> { pass.setText(""); confirm.setText(""); onLogin.accept(user); }, () -> { busy = false; create.setEnabled(true); });
        });
        register.add(create);
        register.add(Box.createVerticalStrut(12));
        register.add(new JLabel("<html>School accounts only. Your school email domain<br>must be enabled in the application configuration.</html>"));
        register.add(Box.createVerticalStrut(8));
        register.add(new JLabel("<html>Start as a buyer. Apply once to become a seller.<br>Administrator accounts use a separate local setup.</html>"));
        tabs.addTab("Log in", Theme.scroll(login)); tabs.addTab("Create account", Theme.scroll(register));
        form.add(tabs);
        JPanel notices = Theme.column();
        feedback.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40)); notices.add(feedback);
        if (!service.schoolDomainsConfigured()) {
            JLabel setup = new JLabel("<html><b>School setup required</b><br>Set school.domains in campusbites.properties<br>to your school's email domain, then rerun the project.</html>");
            setup.setBorder(BorderFactory.createEmptyBorder(12, 8, 8, 8)); notices.add(setup);
        } else {
            JLabel school = new JLabel("School email: " + service.allowedSchoolDomains());
            school.setToolTipText(service.allowedSchoolDomains()); notices.add(school);
        }
        form.add(notices, BorderLayout.SOUTH);
        add(form);
    }

    public static void field(JPanel parent, String label, JComponent input) {
        if (input instanceof JScrollPane scroll && scroll.getViewport().getView() instanceof JTextArea area && area.isEditable()) {
            scroll.setBorder(BorderFactory.createLineBorder(Theme.MUTED, 1, true));
            area.setMargin(new Insets(8, 8, 8, 8));
        }
        parent.add(Box.createVerticalStrut(12));
        JLabel caption = new JLabel(label); caption.setAlignmentX(LEFT_ALIGNMENT);
        caption.setLabelFor(input);
        input.getAccessibleContext().setAccessibleName(label);
        parent.add(caption);
        input.setAlignmentX(LEFT_ALIGNMENT);
        input.setMaximumSize(new Dimension(Integer.MAX_VALUE, input instanceof JScrollPane ? 100 : 38));
        input.setPreferredSize(new Dimension(300, input instanceof JScrollPane ? 90 : 38));
        parent.add(input);
    }

    private static JCheckBox passwordToggle(JPasswordField... fields) {
        JCheckBox show = new JCheckBox("Show password"); show.setOpaque(false);
        char echo = fields[0].getEchoChar();
        show.addActionListener(event -> { for (JPasswordField field : fields) field.setEchoChar(show.isSelected() ? '\0' : echo); });
        return show;
    }
}

package com.campusbites.ui;

import com.campusbites.model.User;
import java.awt.*;
import javax.swing.*;

/** Local inbox with explicit refresh; only participant-scoped service queries are used. */
public final class MessagingPanel extends JPanel {
    private final AppWindow app;
    private final long actor;
    private Long other, productId;
    private final DefaultListModel<User> people = new DefaultListModel<>();
    private final JTextArea compose = new JTextArea(3, 30);
    private final JPanel transcript = new JPanel();
    private final JLabel conversationName = Theme.heading("Campus conversations", 22);
    private final JScrollPane threadScroll;
    private final JButton send;
    private long request;
    private boolean busy;
    private final long generation;
    public MessagingPanel(AppWindow app, Long recipient, Long productId) {
        super(new BorderLayout(12, 12)); this.app = app; actor = app.user().id(); other = recipient; this.productId = productId;
        generation = app.sessionGeneration();
        JList<User> contacts = new JList<>(people);
        contacts.setCellRenderer((list, value, index, selected, focus) -> {
            JLabel label = Theme.label(value.fullName()); label.setBorder(BorderFactory.createEmptyBorder(14, 10, 14, 10));
            label.setOpaque(true); label.setBackground(selected ? Theme.YELLOW : Theme.WHITE); return label;
        });
        contacts.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && contacts.getSelectedValue() != null) {
                other = contacts.getSelectedValue().id(); this.productId = null; refresh();
                conversationName.setText(contacts.getSelectedValue().fullName());
            }
        });
        JPanel left = new JPanel(new BorderLayout()); left.add(Theme.heading("Conversations", 20), BorderLayout.NORTH); left.add(Theme.scroll(contacts));
        transcript.setLayout(new BoxLayout(transcript, BoxLayout.Y_AXIS)); transcript.setOpaque(false);
        compose.setLineWrap(true); compose.setWrapStyleWord(true);
        compose.setMargin(new Insets(10, 10, 10, 10)); compose.getAccessibleContext().setAccessibleName("Message text");
        compose.setToolTipText("Write a message, then choose Send message. Messages refresh locally.");
        Theme.Card right = new Theme.Card(); right.add(conversationName, BorderLayout.NORTH);
        threadScroll = Theme.scroll(transcript); right.add(threadScroll);
        JPanel bottom = new JPanel(new BorderLayout(8, 8)); bottom.setOpaque(false); bottom.add(Theme.scroll(compose));
        bottom.add(Theme.label("Write a message · refresh to check for replies"), BorderLayout.NORTH);
        compose.setBorder(BorderFactory.createLineBorder(Theme.MUTED, 1, true));
        send = Theme.primary("Send message", this::send);
        bottom.add(Theme.row(send, Theme.button("Refresh", () -> { loadContacts(); refresh(); })), BorderLayout.SOUTH);
        right.add(bottom, BorderLayout.SOUTH);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right); split.setResizeWeight(0.25); split.setDividerLocation(220);
        left.setMinimumSize(new Dimension(140, 200)); right.setMinimumSize(new Dimension(300, 200)); add(split);
        loadContacts(); refresh();
    }
    private void loadContacts() {
        Tasks.run(this, () -> app.service().contacts(actor), found -> {
            if (!current()) return;
            people.clear(); found.forEach(people::addElement);
            for (User contact : found) if (other != null && contact.id() == other) conversationName.setText(contact.fullName());
            if (found.isEmpty()) leftEmptyHint();
        });
    }
    private void leftEmptyHint() { conversationName.setToolTipText("No saved conversations yet. Start from a food listing's Message seller button."); }
    private boolean current() { return app.user() != null && app.user().id() == actor && app.sessionGeneration() == generation; }
    private void refresh() {
        long token = ++request; Long selected = other; send.setEnabled(selected != null && !busy);
        if (selected == null) { empty("Say hello!", "Open a food listing and choose Message seller, or select a conversation here."); return; }
        Tasks.run(this, () -> app.service().messages(actor, selected), messages -> {
            if (token != request || !current()) return;
            transcript.removeAll();
            for (var message : messages) {
                boolean mine = message.senderId() == actor;
                JPanel row = new JPanel(new FlowLayout(mine ? FlowLayout.RIGHT : FlowLayout.LEFT, 4, 6)); row.setOpaque(false);
                Theme.Card bubble = new Theme.Card(new BorderLayout(8, 8), mine ? Theme.YELLOW : Theme.WHITE);
                JLabel sender = Theme.label(mine ? "You" : message.senderName()); sender.setFont(Theme.BODY.deriveFont(Font.BOLD)); bubble.add(sender, BorderLayout.NORTH);
                JTextArea body = Theme.prose(message.text()); body.setColumns(28); body.setSize(330, Short.MAX_VALUE);
                body.setPreferredSize(new Dimension(330, body.getPreferredSize().height)); bubble.add(body);
                JLabel time = Theme.label(message.sentAt() + " UTC"); time.setFont(Theme.SMALL); bubble.add(time, BorderLayout.SOUTH);
                row.add(bubble); row.setMaximumSize(new Dimension(Integer.MAX_VALUE, bubble.getPreferredSize().height + 12)); transcript.add(row);
            }
            if (messages.isEmpty()) empty("Start the conversation", "Ask about ingredients, pickup, or today's food. Please keep it friendly.");
            transcript.revalidate(); transcript.repaint();
            SwingUtilities.invokeLater(() -> threadScroll.getVerticalScrollBar().setValue(threadScroll.getVerticalScrollBar().getMaximum()));
        });
    }
    private void empty(String title, String text) { transcript.removeAll(); transcript.add(Theme.empty(title, text, null, null)); transcript.revalidate(); transcript.repaint(); }
    private void send() {
        Long selected = other, context = productId; if (selected == null || busy || !current()) return;
        String text = compose.getText(); busy = true; send.setEnabled(false);
        Tasks.run(this, () -> { app.service().sendMessage(actor, selected, context, text); return true; }, saved -> {
            if (!current()) return;
            compose.setText(""); loadContacts(); refresh();
        }, () -> { busy = false; send.setEnabled(other != null); });
    }
}

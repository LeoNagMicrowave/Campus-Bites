package com.campusbites.ui;

import com.campusbites.model.Message;
import com.campusbites.model.Order;
import com.campusbites.model.OrderStatus;
import com.campusbites.model.User;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Two-pane inbox from the design: conversations with avatars and the last line on the left,
 * the chat on the right with the order you are talking about pinned on top. New replies are
 * fetched every few seconds while the screen is open; only participant-scoped queries are used.
 */
public final class MessagingPanel extends JPanel {
    private final AppWindow app;
    private final long actor;
    private Long other, productId;
    private final DefaultListModel<Contact> people = new DefaultListModel<>();
    private final JList<Contact> contacts = new JList<>(people);
    private List<Contact> everyone = List.of();
    private final JTextField search = new JTextField();
    private final JTextArea compose = new JTextArea(1, 30) {
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (!getText().isEmpty()) return;
            Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.decode("#8C8073")); g.setFont(getFont());
            Insets in = getInsets(); g.drawString("Write a message", in.left, in.top + g.getFontMetrics().getAscent()); g.dispose();
        }
    };
    private final JPanel transcript = Theme.column();
    private final JPanel chatHead = new JPanel(new BorderLayout(12, 0));
    private final JPanel pinned = new JPanel(new BorderLayout());
    private final JScrollPane threadScroll;
    private final JButton send;
    private final javax.swing.Timer poll;
    private long request;
    private int shown = -1;
    private boolean busy;
    private final long generation;

    /** One conversation: the other student and the latest message between you. */
    private record Contact(User user, Message last) {}

    public MessagingPanel(AppWindow app, Long recipient, Long productId) {
        super(new BorderLayout(16, 0)); this.app = app; actor = app.user().id(); other = recipient; this.productId = productId;
        setOpaque(false);
        generation = app.sessionGeneration();

        // Left: conversations.
        Theme.Card left = new Theme.Card(new BorderLayout(0, 10), Theme.WHITE);
        left.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        search.putClientProperty("JTextField.placeholderText", "Search");
        search.getAccessibleContext().setAccessibleName("Search conversations");
        Theme.searchField(search);
        search.setBackground(Theme.CREAM);
        search.putClientProperty("FlatLaf.style", "borderColor:#f7f4ee; focusedBorderColor:#d9d1c5");
        search.setPreferredSize(new Dimension(200, 40));
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); } public void removeUpdate(DocumentEvent e) { filter(); } public void changedUpdate(DocumentEvent e) { filter(); }
        });
        left.add(search, BorderLayout.NORTH);
        contacts.setOpaque(true); contacts.setBackground(Theme.WHITE); contacts.setFixedCellWidth(120);
        contacts.setCellRenderer((list, value, index, selected, focus) -> contactRow(value, selected));
        contacts.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && contacts.getSelectedValue() != null && !Objects.equals(other, contacts.getSelectedValue().user().id())) {
                other = contacts.getSelectedValue().user().id(); this.productId = null; shown = -1; refresh();
            }
        });
        JScrollPane contactScroll = Theme.scroll(contacts); contactScroll.getViewport().setOpaque(true); contactScroll.getViewport().setBackground(Theme.WHITE);
        left.add(contactScroll);
        left.setPreferredSize(new Dimension(360, 200)); left.setMinimumSize(new Dimension(220, 200));

        // Right: the chat.
        Theme.Card right = new Theme.Card(new BorderLayout(), Theme.WHITE);
        right.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        chatHead.setOpaque(false); chatHead.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE), BorderFactory.createEmptyBorder(16, 20, 16, 20)));
        top.add(chatHead, BorderLayout.NORTH);
        pinned.setOpaque(false); pinned.setBorder(BorderFactory.createEmptyBorder(16, 20, 0, 20));
        top.add(pinned, BorderLayout.SOUTH);
        right.add(top, BorderLayout.NORTH);
        transcript.setBorder(BorderFactory.createEmptyBorder(8, 20, 12, 20));
        JPanel transcriptHolder = new JPanel(new BorderLayout()); transcriptHolder.setOpaque(false); transcriptHolder.add(transcript, BorderLayout.NORTH);
        threadScroll = Theme.scroll(transcriptHolder);
        right.add(threadScroll);

        compose.setLineWrap(true); compose.setWrapStyleWord(true); compose.setRows(1);
        compose.setFont(Theme.BODY.deriveFont(14.5f)); compose.setBorder(BorderFactory.createEmptyBorder(10, 4, 10, 4));
        compose.getAccessibleContext().setAccessibleName("Message text");
        compose.putClientProperty("JTextField.placeholderText", "Write a message");
        compose.setToolTipText("Enter sends. Shift+Enter starts a new line.");
        compose.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send-message");
        compose.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK), "insert-break");
        compose.getActionMap().put("send-message", new AbstractAction() { public void actionPerformed(java.awt.event.ActionEvent e) { send(); } });
        send = Theme.soft("Send", this::send);
        send.setIcon(Icons.of("send", 16)); send.setHorizontalTextPosition(SwingConstants.LEFT); send.setIconTextGap(10);
        send.setMargin(new Insets(9, 18, 9, 18));
        JPanel box = new JPanel(new BorderLayout(8, 0)) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.WHITE); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g.setColor(compose.isFocusOwner() ? Theme.MUTED : Theme.LINE_STRONG); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12); g.dispose();
            }
        };
        box.setOpaque(false); box.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 6));
        compose.setOpaque(false);
        compose.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusGained(java.awt.event.FocusEvent e) { box.repaint(); } public void focusLost(java.awt.event.FocusEvent e) { box.repaint(); }
        });
        box.add(compose); JPanel sendHolder = new JPanel(new GridBagLayout()); sendHolder.setOpaque(false); sendHolder.add(send);
        box.add(sendHolder, BorderLayout.EAST);
        JPanel bottom = new JPanel(new BorderLayout(0, 8)); bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(12, 20, 14, 20)));
        bottom.add(box);
        JPanel hint = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0)); hint.setOpaque(false);
        hint.add(key("Enter")); hint.add(Theme.caption("to send ·")); hint.add(key("Shift")); hint.add(Theme.caption("+")); hint.add(key("Enter"));
        hint.add(Theme.caption("for a new line · new replies appear on their own"));
        bottom.add(hint, BorderLayout.SOUTH);
        right.add(bottom, BorderLayout.SOUTH);
        right.setMinimumSize(new Dimension(320, 200));

        add(left, BorderLayout.WEST); add(right);
        poll = new javax.swing.Timer(5000, e -> { if (!isDisplayable()) ((javax.swing.Timer) e.getSource()).stop(); else if (current() && !busy) { loadContacts(); refresh(); } });
        poll.start();
        loadContacts(); refresh();
    }

    private static JLabel key(String name) {
        JLabel label = Theme.caption(name); label.setFont(Theme.MEDIUM.deriveFont(11f)); label.setForeground(Theme.INK);
        label.setBorder(BorderFactory.createCompoundBorder(new Theme.RoundBorder(Theme.LINE_STRONG, 6), BorderFactory.createEmptyBorder(0, 5, 0, 5)));
        label.setOpaque(true); label.setBackground(Theme.CREAM);
        return label;
    }

    // Conversations ---------------------------------------------------------------------------

    private void loadContacts() {
        Tasks.run(this, () -> {
            List<Contact> found = new ArrayList<>();
            for (User user : app.service().contacts(actor)) {
                List<Message> messages = app.service().messages(actor, user.id());
                found.add(new Contact(user, messages.isEmpty() ? null : messages.get(messages.size() - 1)));
            }
            found.sort(Comparator.comparing((Contact c) -> c.last() == null ? "" : c.last().sentAt()).thenComparingLong(c -> c.last() == null ? 0 : c.last().id()).reversed());
            return found;
        }, found -> {
            if (!current()) return;
            everyone = found; filter();
        });
    }

    private void filter() {
        String needle = search.getText().strip().toLowerCase(Locale.ROOT);
        Long keep = other;
        people.clear();
        for (Contact c : everyone) if (needle.isEmpty() || c.user().fullName().toLowerCase(Locale.ROOT).contains(needle)
                || (c.last() != null && c.last().text().toLowerCase(Locale.ROOT).contains(needle))) people.addElement(c);
        for (int i = 0; i < people.size(); i++) if (keep != null && people.get(i).user().id() == keep) { contacts.setSelectedIndex(i); break; }
        if (other == null && !people.isEmpty()) contacts.setSelectedIndex(0);
    }

    private JComponent contactRow(Contact contact, boolean selected) {
        JPanel row = new JPanel(new BorderLayout(12, 0)) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                if (!selected) return;
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.SURFACE); g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); g.dispose();
            }
        };
        row.setBackground(Theme.WHITE);
        row.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        row.add(avatar(contact.user().id(), contact.user().fullName(), 40), BorderLayout.WEST);
        JPanel text = new JPanel(new BorderLayout(0, 3)); text.setOpaque(false);
        JPanel line1 = new JPanel(new BorderLayout(8, 0)); line1.setOpaque(false);
        JLabel name = Theme.label(MarketplacePanel.firstAndInitial(contact.user().fullName())); name.setFont(Theme.BOLD.deriveFont(15f));
        boolean unread = !selected && contact.last() != null && contact.last().senderId() == contact.user().id()
                && contact.last().id() > Notifications.lastSeen(app, actor, contact.user().id());
        if (unread) {
            JLabel dot = new JLabel("●"); dot.setForeground(Theme.YELLOW_DEEP); dot.setFont(Theme.BODY.deriveFont(10f));
            JPanel nameLine = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); nameLine.setOpaque(false);
            nameLine.add(name); nameLine.add(dot); line1.add(nameLine);
        } else line1.add(name);
        if (contact.last() != null) line1.add(Theme.caption(When.shortStamp(contact.last().sentAt())), BorderLayout.EAST);
        text.add(line1, BorderLayout.NORTH);
        String preview = contact.last() == null ? "No messages yet" : (contact.last().senderId() == actor ? "You: " : "") + contact.last().text().replace('\n', ' ');
        text.add(Theme.muted(preview), BorderLayout.SOUTH);
        row.add(text);
        return row;
    }

    /** Initials (or the user's picture) in a soft circle. */
    static JComponent avatar(Long userId, String fullName, int size) { return Avatars.of(userId, fullName, size); }

    private boolean current() { return app.user() != null && app.user().id() == actor && app.sessionGeneration() == generation; }

    // Chat ------------------------------------------------------------------------------------

    private void refresh() {
        long token = ++request; Long selected = other; send.setEnabled(selected != null && !busy);
        if (selected == null) {
            chatHead.removeAll(); chatHead.add(Theme.heading("Messages", 18)); pinned.removeAll();
            empty("Say hello", "Open a food listing and choose Message seller, or pick a conversation on the left."); return;
        }
        Tasks.run(this, () -> {
            List<Message> messages = app.service().messages(actor, selected);
            Order about = null; boolean theySell = false;
            try {
                List<Order> bought = app.service().buyerOrders(actor).stream().filter(o -> o.sellerId() == selected).toList();
                List<Order> sold;
                try { sold = app.service().sellerOrders(actor).stream().filter(o -> o.buyerId() == selected).toList(); }
                catch (RuntimeException notSeller) { sold = List.of(); }
                Comparator<Order> recent = Comparator.comparing(Order::createdAt).thenComparingLong(Order::id);
                Long topic = messages.isEmpty() ? null : messages.get(messages.size() - 1).productId();
                if (topic == null) topic = this.productId;
                Long focus = topic;
                Optional<Order> pick = focus == null ? Optional.empty()
                        : java.util.stream.Stream.concat(bought.stream(), sold.stream()).filter(o -> o.productId() == focus).filter(MessagingPanel::open).max(recent);
                if (pick.isEmpty()) pick = bought.stream().filter(MessagingPanel::open).max(recent);
                if (pick.isEmpty()) pick = sold.stream().filter(MessagingPanel::open).max(recent);
                if (pick.isEmpty()) pick = bought.stream().max(recent);
                if (pick.isEmpty()) pick = sold.stream().max(recent);
                about = pick.orElse(null); theySell = about != null && about.sellerId() == selected;
            } catch (RuntimeException unavailable) { about = null; }
            String name = null;
            for (int i = 0; i < people.size(); i++) if (people.get(i).user().id() == selected) name = people.get(i).user().fullName();
            if (name == null) for (User u : app.service().contacts(actor)) if (u.id() == selected) name = u.fullName();
            if (name == null && !messages.isEmpty()) for (Message m : messages) if (m.senderId() == selected) name = m.senderName();
            return new Chat(messages, about, theySell, name == null ? "Campus student" : name);
        }, chat -> {
            if (token != request || !current()) return;
            header(chat); pin(chat);
            if (chat.messages().size() != shown) { render(chat); shown = chat.messages().size(); }
            // The student is looking at this conversation, so its messages count as read.
            if (Notifications.markSeen(app, actor, selected, chat.messages())) { app.refreshNotifications(); contacts.repaint(); }
        });
    }

    private record Chat(List<Message> messages, Order about, boolean theySell, String name) {}

    private static boolean open(Order o) {
        return o.status() != OrderStatus.COMPLETED && o.status() != OrderStatus.CANCELLED && o.status() != OrderStatus.REJECTED;
    }

    private void header(Chat chat) {
        chatHead.removeAll();
        chatHead.add(avatar(other, chat.name(), 40), BorderLayout.WEST);
        JPanel who = new JPanel(new GridLayout(2, 1, 0, 0)); who.setOpaque(false);
        JLabel name = Theme.label(MarketplacePanel.firstAndInitial(chat.name())); name.setFont(Theme.BOLD.deriveFont(16f));
        who.add(name);
        who.add(Theme.muted(chat.about() == null ? "Student" : (chat.theySell() ? "Seller" : "Buyer") + " · " + chat.about().productName()));
        chatHead.add(who);
        if (chat.about() != null && chat.theySell()) {
            long product = chat.about().productId();
            JButton view = Theme.button("View listing", () -> app.details(product));
            JPanel holder = new JPanel(new GridBagLayout()); holder.setOpaque(false); holder.add(view);
            chatHead.add(holder, BorderLayout.EAST);
        }
        chatHead.revalidate(); chatHead.repaint();
    }

    private void pin(Chat chat) {
        pinned.removeAll();
        Order o = chat.about();
        if (o != null && open(o)) {
            JPanel ticket = new JPanel(new BorderLayout(14, 0)) {
                @Override protected void paintComponent(Graphics graphics) {
                    Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int w = getWidth() - 1, h = getHeight() - 1, cut = getWidth() - 132;
                    g.setColor(Color.decode("#FBF8F2")); g.fillRoundRect(0, 0, w, h, 12, 12);
                    g.setColor(Theme.LINE_STRONG); g.drawRoundRect(0, 0, w, h, 12, 12);
                    g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{4, 4}, 0));
                    g.drawLine(cut, 8, cut, h - 8); g.dispose();
                }
            };
            ticket.setOpaque(false); ticket.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 18));
            FoodArt art = new FoodArt(o.imagePath(), OrdersPanel.guessCategory(o.productName()), 52, 52).radius(10);
            art.setPreferredSize(new Dimension(52, 52)); ticket.add(art, BorderLayout.WEST);
            JPanel mid = new JPanel(new GridLayout(2, 1, 0, 2)); mid.setOpaque(false);
            JPanel line1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); line1.setOpaque(false);
            JLabel name = Theme.label(o.productName() + " × " + o.quantity()); name.setFont(Theme.BOLD.deriveFont(15f));
            line1.add(name); line1.add(Theme.status(o.status().toString()));
            ((FlowLayout) line1.getLayout()).setHgap(0); line1.add(Box.createHorizontalStrut(0));
            String time = When.pickup(o.pickupTime());
            JLabel where = Theme.muted(o.pickupLocation() + (time == null ? "" : " · " + time.toLowerCase(Locale.ROOT).replace("am", "AM").replace("pm", "PM")));
            where.setIcon(new Icons("pin", 14, Theme.MUTED)); where.setIconTextGap(6);
            mid.add(line1); mid.add(where);
            ticket.add(mid);
            JPanel amount = Theme.column();
            JLabel due = Theme.caption("Cash at pickup"); due.setFont(Theme.BODY.deriveFont(13f));
            JLabel total = Theme.label(Money.whole(o.totalPriceCentavos())); total.setFont(Theme.DISPLAY.deriveFont(24f));
            due.setAlignmentX(RIGHT_ALIGNMENT); total.setAlignmentX(RIGHT_ALIGNMENT);
            amount.add(due); amount.add(total);
            JPanel amountHolder = new JPanel(new GridBagLayout()); amountHolder.setOpaque(false); amountHolder.add(amount);
            amountHolder.setPreferredSize(new Dimension(112, 52));
            ticket.add(amountHolder, BorderLayout.EAST);
            pinned.add(ticket);
            pinned.setBorder(BorderFactory.createEmptyBorder(16, 20, 0, 20));
        } else pinned.setBorder(BorderFactory.createEmptyBorder());
        pinned.revalidate(); pinned.repaint();
    }

    private void render(Chat chat) {
        transcript.removeAll();
        String lastDay = null;
        for (Message message : chat.messages()) {
            String day = When.dayLabel(message.sentAt());
            if (!day.equals(lastDay)) {
                JLabel divider = Theme.caption(day); divider.setFont(Theme.BODY.deriveFont(13f));
                divider.setHorizontalAlignment(SwingConstants.CENTER); divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
                divider.setBorder(BorderFactory.createEmptyBorder(14, 0, 10, 0));
                transcript.add(divider); lastDay = day;
            }
            transcript.add(bubble(message, message.senderId() == actor));
        }
        if (chat.messages().isEmpty()) empty("Start the conversation", "Ask about ingredients, pickup or today's food.");
        transcript.revalidate(); transcript.repaint();
        SwingUtilities.invokeLater(() -> threadScroll.getVerticalScrollBar().setValue(threadScroll.getVerticalScrollBar().getMaximum()));
    }

    private JComponent bubble(Message message, boolean mine) {
        JTextArea body = Theme.prose(message.text());
        body.setFont(Theme.BODY.deriveFont(14.5f));
        body.setForeground(mine ? Theme.CREAM : Theme.INK);
        int max = 360;
        FontMetrics metrics = body.getFontMetrics(body.getFont());
        int natural = 0; for (String line : message.text().split("\n")) natural = Math.max(natural, metrics.stringWidth(line));
        int width = Math.min(max, natural + 4);
        body.setSize(width, Short.MAX_VALUE);
        body.setPreferredSize(new Dimension(width, body.getPreferredSize().height));
        JPanel shape = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(mine ? Theme.INK : Color.decode("#F7F4EE")); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                if (!mine) { g.setColor(Theme.LINE_STRONG); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14); }
                g.dispose();
            }
        };
        shape.setOpaque(false); shape.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14)); shape.add(body);
        JPanel stack = Theme.column();
        stack.add(shape);
        JLabel time = Theme.caption(When.clock(message.sentAt())); time.setFont(Theme.BODY.deriveFont(11f));
        time.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        if (mine) { shape.setAlignmentX(RIGHT_ALIGNMENT); time.setAlignmentX(RIGHT_ALIGNMENT); } else { shape.setAlignmentX(LEFT_ALIGNMENT); time.setAlignmentX(LEFT_ALIGNMENT); }
        stack.add(time);
        JPanel row = new JPanel(new FlowLayout(mine ? FlowLayout.RIGHT : FlowLayout.LEFT, 0, 6)); row.setOpaque(false);
        row.add(stack);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, stack.getPreferredSize().height + 12));
        return row;
    }

    private void empty(String title, String text) {
        transcript.removeAll();
        JPanel box = Theme.column(); box.setBorder(BorderFactory.createEmptyBorder(40, 0, 0, 0));
        JLabel heading = Theme.heading(title, 20); heading.setHorizontalAlignment(SwingConstants.CENTER);
        heading.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel body = Theme.muted(text); body.setHorizontalAlignment(SwingConstants.CENTER); body.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        box.add(heading); box.add(Box.createVerticalStrut(6)); box.add(body);
        transcript.add(box); transcript.revalidate(); transcript.repaint(); shown = -1;
    }

    private void send() {
        Long selected = other, context = productId; if (selected == null || busy || !current()) return;
        String text = compose.getText(); if (text.isBlank()) return;
        busy = true; send.setEnabled(false);
        Tasks.run(this, () -> { app.service().sendMessage(actor, selected, context, text); return true; }, saved -> {
            if (!current()) return;
            compose.setText(""); shown = -1; loadContacts(); refresh();
        }, () -> { busy = false; send.setEnabled(other != null); });
    }
}

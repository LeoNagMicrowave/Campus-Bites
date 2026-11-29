package com.campusbites.ui;

import com.campusbites.model.Message;
import com.campusbites.model.Order;
import com.campusbites.model.OrderStatus;
import com.campusbites.model.User;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.prefs.Preferences;
import javax.swing.*;

/**
 * The header bell: what needs a student's attention right now.
 * <ul>
 *   <li>Incoming orders waiting for the seller to accept (seller side)</li>
 *   <li>Orders ready for pickup (buyer side)</li>
 *   <li>Messages the student hasn't opened yet</li>
 * </ul>
 * Order items stay until the order moves on. Message items clear when the conversation is opened.
 * "Opened" is remembered on this computer only (Java preferences), so the database is unchanged.
 */
final class Notifications {
    enum Kind { ORDER_IN, PICKUP, MESSAGE }

    /** One row in the dropdown. {@code target} is an order id or the other student's id. */
    record Item(Kind kind, String title, String detail, String when, long target, String sortKey) {}

    /** Everything the bell shows, plus counts for the sidebar dots. */
    record Summary(List<Item> items, int orders, int sales, int messages) {
        static final Summary NONE = new Summary(List.of(), 0, 0, 0);
        int total() { return items.size(); }
    }

    private Notifications() {}

    // Remembering which messages were seen ------------------------------------------------------

    private static final Preferences SEEN = Preferences.userRoot().node("com/campusbites/seen");

    private static String key(AppWindow app, long actor, long other) {
        // Separate data folders (tests, a second copy) can reuse ids, so the folder is part of the key.
        String folder = Integer.toHexString(app.service().dataDirectory().toAbsolutePath().toString().hashCode());
        return folder + "." + actor + "." + other;
    }

    static long lastSeen(AppWindow app, long actor, long other) { return SEEN.getLong(key(app, actor, other), 0); }

    /** Called when a conversation is on screen; returns true if anything new was marked as read. */
    static boolean markSeen(AppWindow app, long actor, long other, List<Message> messages) {
        long newest = messages.stream().mapToLong(Message::id).max().orElse(0);
        if (newest <= lastSeen(app, actor, other)) return false;
        SEEN.putLong(key(app, actor, other), newest);
        return true;
    }

    static int unread(AppWindow app, long actor, long other, List<Message> messages) {
        long seen = lastSeen(app, actor, other);
        return (int) messages.stream().filter(m -> m.senderId() == other && m.id() > seen).count();
    }

    // Loading (off the event thread) -------------------------------------------------------------

    static Summary load(AppWindow app, long actor) {
        List<Item> items = new ArrayList<>();
        int sales = 0, orders = 0, messages = 0;
        if (app.service().sellerStatus(actor).status().equals("APPROVED")) {
            for (Order o : app.service().sellerOrders(actor)) {
                if (o.status() != OrderStatus.PENDING) continue;
                items.add(new Item(Kind.ORDER_IN, "New order · " + o.productName() + " × " + o.quantity(),
                        MarketplacePanel.firstAndInitial(o.buyerName()) + " is waiting for you to accept",
                        When.shortStamp(o.createdAt()), o.id(), o.createdAt()));
                sales++;
            }
        }
        for (Order o : app.service().buyerOrders(actor)) {
            if (o.status() != OrderStatus.READY_FOR_PICKUP) continue;
            items.add(new Item(Kind.PICKUP, "Ready for pickup · " + o.productName(),
                    "From " + MarketplacePanel.firstAndInitial(o.sellerName()) + (o.pickupLocation() == null ? "" : " at " + o.pickupLocation()),
                    When.shortStamp(o.createdAt()), o.id(), o.createdAt()));
            orders++;
        }
        for (User other : app.service().contacts(actor)) {
            List<Message> thread = app.service().messages(actor, other.id());
            int count = unread(app, actor, other.id(), thread);
            if (count == 0) continue;
            Message last = thread.get(thread.size() - 1);
            String preview = last.text().replace('\n', ' ');
            if (preview.length() > 60) preview = preview.substring(0, 57) + "…";
            items.add(new Item(Kind.MESSAGE, MarketplacePanel.firstAndInitial(other.fullName())
                    + (count == 1 ? " sent you a message" : " sent you " + count + " messages"),
                    preview, When.shortStamp(last.sentAt()), other.id(), last.sentAt()));
            messages++;
        }
        items.sort(Comparator.comparing(Item::sortKey, Comparator.nullsFirst(Comparator.naturalOrder())).reversed());
        return new Summary(List.copyOf(items), orders, sales, messages);
    }

    // The dropdown --------------------------------------------------------------------------------

    /** Builds the dropdown under the bell. Clicking a row closes it and calls {@code open}. */
    static JPopupMenu popup(Summary summary, java.util.function.Consumer<Item> open) {
        JPopupMenu menu = new JPopupMenu();
        menu.setBorder(new Theme.RoundBorder(Theme.LINE_STRONG, 14));
        menu.setBackground(Theme.WHITE);

        JPanel box = new JPanel(new BorderLayout()); box.setBackground(Theme.WHITE);
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
        head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(14, 18, 12, 18)));
        JLabel title = Theme.label("Notifications"); title.setFont(Theme.BOLD.deriveFont(16f));
        head.add(title, BorderLayout.WEST);
        if (summary.total() > 0) head.add(Theme.muted(summary.total() + " new"), BorderLayout.EAST);
        box.add(head, BorderLayout.NORTH);

        JPanel list = new FitList(); list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setOpaque(true); list.setBackground(Theme.WHITE);
        if (summary.items().isEmpty()) {
            JPanel empty = Theme.column(); empty.setBorder(BorderFactory.createEmptyBorder(26, 18, 28, 18));
            JLabel done = Theme.label("You're all caught up"); done.setFont(Theme.MEDIUM.deriveFont(15f));
            empty.add(done); empty.add(Box.createVerticalStrut(4));
            empty.add(Theme.muted("New orders and messages show up here."));
            list.add(empty);
        } else {
            for (Item item : summary.items()) list.add(row(item, () -> { menu.setVisible(false); open.accept(item); }));
        }
        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.getViewport().setBackground(Theme.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        int height = Math.min(420, list.getPreferredSize().height);
        scroll.setPreferredSize(new Dimension(WIDTH, height));
        box.add(scroll);
        menu.add(box);
        return menu;
    }

    private static final int WIDTH = 380;

    /** Always as wide as the dropdown, so long text is shortened with "…" instead of scrolling sideways. */
    private static final class FitList extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static JComponent row(Item item, Runnable click) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setBackground(Theme.WHITE);
        row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(12, 18, 12, 18)));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        String icon = switch (item.kind()) { case ORDER_IN -> "receipt"; case PICKUP -> "bag"; case MESSAGE -> "chat"; };
        Color tint = switch (item.kind()) { case ORDER_IN -> Theme.YELLOW_SOFT; case PICKUP -> Theme.GREEN_SOFT; case MESSAGE -> Theme.SOFT; };
        JLabel badge = new JLabel(Icons.of(icon, 16)) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(tint); g.fillOval(0, 0, getWidth(), getHeight()); g.dispose();
                super.paintComponent(graphics);
            }
        };
        badge.setHorizontalAlignment(SwingConstants.CENTER); badge.setPreferredSize(new Dimension(34, 34));
        JPanel left = new JPanel(new BorderLayout()); left.setOpaque(false); left.add(badge, BorderLayout.NORTH);
        row.add(left, BorderLayout.WEST);

        JPanel words = new JPanel(new BorderLayout(0, 3)); words.setOpaque(false);
        JPanel line = new JPanel(new BorderLayout(8, 0)); line.setOpaque(false);
        JLabel title = Theme.label(item.title()); title.setFont(Theme.MEDIUM.deriveFont(14f));
        line.add(title); line.add(Theme.caption(item.when()), BorderLayout.EAST);
        words.add(line, BorderLayout.NORTH);
        JLabel detail = Theme.muted(item.detail()); detail.setFont(Theme.BODY.deriveFont(13f));
        words.add(detail, BorderLayout.SOUTH);
        row.add(words);
        title.setMinimumSize(new Dimension(0, 0)); detail.setMinimumSize(new Dimension(0, 0));
        Dimension pref = row.getPreferredSize();
        row.setPreferredSize(new Dimension(WIDTH, pref.height));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height));

        row.getAccessibleContext().setAccessibleName(item.title() + ". " + item.detail());
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { row.setBackground(Theme.CREAM); }
            @Override public void mouseExited(MouseEvent e) { row.setBackground(Theme.WHITE); }
            @Override public void mouseClicked(MouseEvent e) { click.run(); }
        });
        return row;
    }
}

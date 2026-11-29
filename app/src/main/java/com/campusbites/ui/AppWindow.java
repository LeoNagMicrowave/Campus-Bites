package com.campusbites.ui;

import com.campusbites.model.User;
import com.campusbites.service.MarketplaceService;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;

/** The one application frame; authentication and signed-in pages use CardLayout. */
public final class AppWindow extends JFrame {
    private final MarketplaceService service;
    private final CardLayout rootLayout = new CardLayout();
    private final JPanel root = new JPanel(rootLayout);
    private final CardLayout pageLayout = new CardLayout();
    private final JPanel pages = new JPanel(pageLayout);
    private final Map<String, JButton> navigation = new LinkedHashMap<>();
    private JLabel title, subtitle, greeting;
    private JPanel shell, sidebar;
    private String currentPage = "";
    private long updateCount;
    private Notifications.Summary notes = Notifications.Summary.NONE;
    private javax.swing.Timer notesTimer;
    private long notesRequest;
    private static final java.util.prefs.Preferences PREFS = java.util.prefs.Preferences.userNodeForPackage(AppWindow.class);
    private boolean collapsed = PREFS.getBoolean("sidebarCollapsed", true);
    private static final ImageIcon BEAR = loadBear();
    static ImageIcon bear() { return BEAR; }
    private CountButton updates;
    private User user;
    private long screenVersion;
    private long sessionGeneration;

    public AppWindow(MarketplaceService service) {
        this(service, false);
    }

    public AppWindow(MarketplaceService service, boolean setupAdmin) {
        super("Campus Bites");
        // Windows: FlatLaf draws the title bar. Hide its title and icon and paint it in the page colour so it
        // blends into the app; only the minimise, maximise and close buttons remain.
        getRootPane().putClientProperty("JRootPane.titleBarShowTitle", false);
        getRootPane().putClientProperty("JRootPane.titleBarShowIcon", false);
        getRootPane().putClientProperty("JRootPane.titleBarBackground", Theme.CREAM);
        getRootPane().putClientProperty("JRootPane.titleBarForeground", Theme.INK);
        setIconImage(bear().getImage());
        this.service = service;
        try { Avatars.useFolder(service.dataDirectory()); } catch (RuntimeException ignored) { Avatars.useFolder(null); }
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1024, 650)); setSize(1280, 800);
        setContentPane(root);
        if (setupAdmin) {
            root.add(new AdminSetupPanel(service, this::showLogin), "setup"); rootLayout.show(root, "setup");
        } else showLogin();
        setLocationRelativeTo(null);
    }
    public MarketplaceService service() { return service; }
    public User user() { return user; }
    public void setUser(User updated) { user = updated; greeting.setText(firstName(user.fullName()) + (user.isAdmin() ? " · Administrator" : " · Student")); }
    private static String firstName(String full) { return full == null || full.isBlank() ? "" : full.strip().split("\\s+")[0]; }
    public long screenVersion() { return screenVersion; }
    public long sessionGeneration() { return sessionGeneration; }

    private void showLogin() {
        stopNotes();
        service.logout(); FoodArt.clearCache(); ++sessionGeneration;
        ++screenVersion; user = null;
        root.removeAll(); pages.removeAll(); navigation.clear();
        root.add(new AuthPanel(service, this::signedIn), "auth"); rootLayout.show(root, "auth");
        root.revalidate(); root.repaint();
    }

    private void signedIn(User account) {
        ++sessionGeneration;
        user = account;
        if (account.isSuspended()) { showRestriction(account); return; }
        root.removeAll(); pages.removeAll(); navigation.clear();
        shell = new JPanel(new BorderLayout());
        sidebar = buildSidebar(account);
        shell.add(sidebar, BorderLayout.WEST);
        JPanel center = new JPanel(new BorderLayout(0, 22));
        center.setBorder(BorderFactory.createEmptyBorder(30, 32, 26, 32));
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        JPanel titles = Theme.column();
        title = Theme.heading("Browse food", 32); titles.add(title);
        subtitle = new JLabel(" "); subtitle.setFont(Theme.BODY.deriveFont(15f)); subtitle.setForeground(Theme.MUTED);
        subtitle.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0)); titles.add(subtitle);
        header.add(titles, BorderLayout.WEST);
        greeting = new JLabel(firstName(user.fullName()) + (account.isAdmin() ? " · Administrator" : " · Student"));
        greeting.putClientProperty("html.disable", true);
        greeting.setFont(Theme.BODY.deriveFont(14f)); greeting.setForeground(Theme.MUTED);
        greeting.setToolTipText(user.fullName());
        updates = new CountButton(account.isAdmin() ? "refresh" : "bell", account.isAdmin() ? "Refresh" : "Order updates",
                () -> { if (account.isAdmin()) navigate("Dashboard"); else showNotifications(); });
        if (!account.isAdmin()) updates.setToolTipText("Notifications");
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0)); right.setOpaque(false);
        right.add(greeting); right.add(updates);
        JPanel rightTop = new JPanel(new BorderLayout()); rightTop.setOpaque(false); rightTop.add(right, BorderLayout.NORTH);
        header.add(rightTop, BorderLayout.EAST);
        center.add(header, BorderLayout.NORTH); center.add(pages);
        shell.add(center); root.add(shell, "dashboard"); rootLayout.show(root, "dashboard");
        navigate(account.isAdmin() ? "Dashboard" : "Home / Browse"); root.revalidate(); root.repaint();
        stopNotes(); notes = Notifications.Summary.NONE;
        if (!account.isAdmin()) {
            // Check for new orders and messages every 15 seconds, even when the student stays on one page.
            notesTimer = new javax.swing.Timer(15_000, e -> refreshNotifications());
            notesTimer.start();
        }
    }

    private void stopNotes() { if (notesTimer != null) { notesTimer.stop(); notesTimer = null; } ++notesRequest; }

    public void navigate(String page) {
        if (user == null) return;
        long version = ++screenVersion, generation = sessionGeneration;
        selectNavigation(page);
        // Keep the current page on screen while the next one loads. Only show "One moment…" if loading
        // takes a while; swapping in a placeholder every time made each click flash.
        javax.swing.Timer slow = new javax.swing.Timer(400, e -> {
            if (generation == sessionGeneration && version == screenVersion)
                showContent(Theme.empty("One moment…", "Refreshing your campus information.", null, null), page);
        });
        slow.setRepeats(false); slow.start();
        Tasks.run(this, () -> {
            User fresh = service.currentUser();
            String seller = fresh != null && !fresh.isAdmin() && !fresh.isSuspended() && page.equals("Sell Food")
                    ? service.sellerStatus(fresh.id()).status() : "";
            return new Route(fresh, seller);
        }, route -> {
            slow.stop();
            if (generation != sessionGeneration || version != screenVersion) return;
            if (route.user() == null) { showLogin(); return; }
            user = route.user();
            if (user.isSuspended()) { showRestriction(user); return; }
            if (user.isAdmin()) {
                if (!navigation.containsKey(page)) { navigate("Dashboard"); return; }
                JComponent adminPage = switch (page) {
                    case "Students" -> new AdminStudentsPanel(this);
                    case "Seller Applications" -> new AdminApplicationsPanel(this);
                    case "Food Listings" -> new AdminListingsPanel(this);
                    case "Orders" -> new AdminOrdersPanel(this);
                    case "Activity Logs" -> new AdminLogsPanel(this);
                    default -> new AdminPanel(this, page);
                };
                showContent(adminPage, page); return;
            }
            JComponent content = switch (page) {
            case "Home / Browse" -> new MarketplacePanel(this);
            case "My Orders" -> new OrdersPanel(this, false, false);
            case "Sell Food" -> route.sellerStatus().equals("APPROVED") ? new SellerPanel(this) : new SellerApplicationPanel(this);
            case "History" -> new HistoryPanel(this);
            case "Messages" -> new MessagingPanel(this, null, null);
            case "Profile" -> new ProfilePanel(this);
            default -> Theme.empty("Page unavailable", "Choose a section from the sidebar.", null, null);
            };
            showContent(content, page.equals("Sell Food") && route.sellerStatus().equals("APPROVED") ? "Your shop" : page);
            refreshNotifications();
        }, slow::stop);
    }

    private record Route(User user, String sellerStatus) {}

    private void selectNavigation(String page) {
        currentPage = page;
        navigation.forEach((name, button) -> navStyle(button, name.equals(page)));
    }

    /** Sidebar items: flat on the beige rail; the current page is a white box with a hairline. */
    private static void navStyle(JButton button, boolean selected) {
        button.setBackground(selected ? Theme.WHITE : Theme.SIDEBAR);
        button.setForeground(Theme.INK);
        button.putClientProperty("FlatLaf.style", selected
                ? "borderColor:#d9d1c5; hoverBackground:#ffffff; hoverBorderColor:#d9d1c5; pressedBackground:#faf7f1; focusedBorderColor:#6b5e52"
                : "borderColor:#f1ece3; hoverBackground:#e9e2d6; hoverBorderColor:#e9e2d6; pressedBackground:#e2d9ca; focusedBorderColor:#6b5e52");
    }

    /** Reloads the bell in the background. Quiet on purpose: a failed check just waits for the next one. */
    void refreshNotifications() {
        if (user == null || user.isAdmin() || user.isSuspended()) return;
        long actor = user.id(), token = ++notesRequest, generation = sessionGeneration;
        new SwingWorker<Notifications.Summary, Void>() {
            @Override protected Notifications.Summary doInBackground() { return Notifications.load(AppWindow.this, actor); }
            @Override protected void done() {
                if (token != notesRequest || generation != sessionGeneration || user == null || user.id() != actor) return;
                try { setNotes(get()); } catch (Exception ignored) { }
            }
        }.execute();
    }

    private void setNotes(Notifications.Summary summary) {
        notes = summary; updateCount = summary.total();
        updates.setCount(summary.total());
        updates.setToolTipText(summary.total() == 0 ? "Notifications · all caught up" : "Notifications · " + summary.total() + " new");
        dot("My Orders", summary.orders() > 0);
        dot("Sell Food", summary.sales() > 0);
        dot("Messages", summary.messages() > 0);
    }

    private void dot(String page, boolean on) { if (navigation.get(page) instanceof NavButton nav) nav.setDot(on); }

    /** Opens the dropdown under the bell with fresh results. */
    private void showNotifications() {
        if (user == null || user.isAdmin()) return;
        long actor = user.id(), generation = sessionGeneration;
        updates.setEnabled(false);
        new SwingWorker<Notifications.Summary, Void>() {
            @Override protected Notifications.Summary doInBackground() { return Notifications.load(AppWindow.this, actor); }
            @Override protected void done() {
                updates.setEnabled(true);
                if (generation != sessionGeneration || user == null || user.id() != actor) return;
                Notifications.Summary summary;
                try { summary = get(); } catch (Exception failed) { summary = notes; }
                setNotes(summary);
                JPopupMenu menu = Notifications.popup(summary, AppWindow.this::openNotification);
                Dimension size = menu.getPreferredSize();
                menu.show(updates, updates.getWidth() - size.width, updates.getHeight() + 8);
            }
        }.execute();
    }

    private void openNotification(Notifications.Item item) {
        switch (item.kind()) {
            case ORDER_IN -> navigate("Sell Food");      // opens on the Incoming orders tab
            case PICKUP -> navigate("My Orders");
            case MESSAGE -> conversation(item.target(), null);
        }
    }

    /** The sidebar: a 76px icon rail by default, 240px with labels when expanded. The choice is remembered. */
    private JPanel buildSidebar(User account) {
        navigation.clear();
        int width = collapsed ? 76 : 240, item = collapsed ? 52 : 216;
        JPanel bar = Theme.column();
        bar.setOpaque(true); bar.setBackground(Theme.SIDEBAR);
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.LINE),
                BorderFactory.createEmptyBorder(0, 12, 20, 11)));
        bar.setPreferredSize(new Dimension(width, 600)); bar.setMinimumSize(new Dimension(width, 400));
        JPanel logo = new JPanel(new BorderLayout(8, 0)); logo.setOpaque(false);
        logo.setBorder(BorderFactory.createEmptyBorder(18, collapsed ? 4 : 4, 22, 0));
        JLabel bear = new JLabel(BEAR); bear.getAccessibleContext().setAccessibleName("Campus Bites");
        bear.setToolTipText("Campus Bites · Your campus. Your cravings.");
        logo.add(bear, BorderLayout.WEST);
        if (!collapsed) {
            JPanel words = new JPanel(new GridLayout(2, 1, 0, 0)); words.setOpaque(false);
            JLabel name = Theme.label("Campus Bites"); name.setFont(Theme.BOLD.deriveFont(19f));
            JLabel tagline = Theme.caption("Your campus. Your cravings."); tagline.setFont(Theme.BODY.deriveFont(12f));
            words.add(name); words.add(tagline);
            JPanel holder = new JPanel(new GridBagLayout()); holder.setOpaque(false);
            GridBagConstraints at = new GridBagConstraints(); at.anchor = GridBagConstraints.WEST; at.weightx = 1; at.fill = GridBagConstraints.HORIZONTAL;
            holder.add(words, at); logo.add(holder);
        }
        logo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 92));
        bar.add(logo);
        String[] sections = account.isAdmin()
                ? new String[]{"Dashboard", "Students", "Seller Applications", "Food Listings", "Orders", "Activity Logs", "Admin Settings"}
                : new String[]{"Home / Browse", "My Orders", "Sell Food", "History", "Messages", "Profile"};
        for (String page : sections) {
            NavButton button = new NavButton(label(page), page, () -> navigate(page), item);
            navStyle(button, page.equals(currentPage));
            if (page.equals("My Orders")) button.setDot(notes.orders() > 0);
            if (page.equals("Sell Food")) button.setDot(notes.sales() > 0);
            if (page.equals("Messages")) button.setDot(notes.messages() > 0);
            bar.add(button); navigation.put(page, button);
            bar.add(Box.createVerticalStrut(6));
        }
        bar.add(Box.createVerticalGlue());
        NavButton out = new NavButton("Log out", "Log out", this::logout, item); navStyle(out, false);
        bar.add(out); bar.add(Box.createVerticalStrut(8));
        NavButton toggle = new NavButton(collapsed ? "Expand menu" : "Collapse menu", collapsed ? "expand" : "collapse", this::toggleSidebar, item);
        toggle.setBackground(Theme.SIDEBAR);
        toggle.putClientProperty("FlatLaf.style", "borderColor:#d9d1c5; hoverBackground:#e9e2d6; hoverBorderColor:#c9bfb1; pressedBackground:#e2d9ca; focusedBorderColor:#6b5e52");
        bar.add(toggle);
        return bar;
    }

    private void toggleSidebar() {
        if (user == null || shell == null) return;
        collapsed = !collapsed; PREFS.putBoolean("sidebarCollapsed", collapsed);
        shell.remove(sidebar); sidebar = buildSidebar(user); shell.add(sidebar, BorderLayout.WEST);
        selectNavigation(currentPage);
        shell.revalidate(); shell.repaint();
    }

    private static ImageIcon loadBear() {
        java.net.URL url = AppWindow.class.getResource("/images/bear.png");
        if (url == null) return new ImageIcon(new java.awt.image.BufferedImage(44, 44, java.awt.image.BufferedImage.TYPE_INT_ARGB));
        Image image = new ImageIcon(url).getImage();
        java.awt.image.BufferedImage small = new java.awt.image.BufferedImage(46, 46, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(image, 0, 0, 46, 46, null); g.dispose();
        return new ImageIcon(small);
    }

    /**
     * Sidebar item. Its text stays set (for screen readers, tooltips and tests) but is only drawn
     * when the sidebar is expanded; collapsed, the icon sits centred in a 52px square.
     */
    private final class NavButton extends JButton {
        private boolean painting, dot;
        private final boolean iconOnly = collapsed;
        NavButton(String text, String page, Runnable action, int width) {
            super(text);
            setIcon(page.equals("expand") || page.equals("collapse") ? Icons.of(page.equals("expand") ? "chevron-right" : "chevron-left", 18) : new NavigationIcon(page));
            setIconTextGap(14);
            setFont(Theme.BODY.deriveFont(15.5f));
            setHorizontalAlignment(iconOnly ? SwingConstants.CENTER : SwingConstants.LEFT);
            setMargin(new Insets(8, iconOnly ? 8 : 16, 8, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(text);
            if (iconOnly) setToolTipText(text);
            Dimension size = new Dimension(width, iconOnly ? 46 : 46);
            setPreferredSize(size); setMaximumSize(size); setMinimumSize(size);
            addActionListener(e -> action.run());
        }
        void setDot(boolean value) { dot = value; repaint(); }
        @Override public String getText() { return painting && iconOnly ? "" : super.getText(); }
        @Override protected void paintComponent(Graphics graphics) {
            painting = true;
            try { super.paintComponent(graphics); } finally { painting = false; }
            if (!dot) return;
            Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int iconX = iconOnly ? (getWidth() - 18) / 2 : getInsets().left;
            int iconY = (getHeight() - 18) / 2;
            g.setColor(Theme.SIDEBAR); g.fillOval(iconX + 11, iconY - 4, 11, 11);
            g.setColor(Theme.YELLOW); g.fillOval(iconX + 12, iconY - 3, 9, 9);
            g.dispose();
        }
    }

    /** Square icon button with a small count bubble in its corner (the header bell). */
    private static final class CountButton extends JButton {
        private long count;
        CountButton(String icon, String name, Runnable action) {
            setIcon(Icons.of(icon, 18)); setToolTipText(name); getAccessibleContext().setAccessibleName(name);
            setMargin(new Insets(11, 11, 11, 11)); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            putClientProperty("JButton.buttonType", "square"); putClientProperty("FlatLaf.style", "arc:12");
            addActionListener(e -> action.run());
        }
        void setCount(long value) {
            count = value; repaint();
            getAccessibleContext().setAccessibleDescription(value == 0 ? "No updates" : value + " updates");
        }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (count <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            String text = count > 9 ? "9+" : Long.toString(count);
            g.setFont(Theme.BOLD.deriveFont(10.5f)); FontMetrics m = g.getFontMetrics();
            int d = Math.max(17, m.stringWidth(text) + 8), x = getWidth() - d - 1, y = 1;
            g.setColor(Theme.INK); g.fillRoundRect(x, y, d, 17, 17, 17);
            g.setColor(Theme.CREAM); g.drawString(text, x + (d - m.stringWidth(text)) / 2, y + (17 + m.getAscent() - m.getDescent()) / 2);
            g.dispose();
        }
    }

    /** Visible sidebar label for each page key. Page keys stay stable for navigation. */
    static String label(String page) {
        return switch (page) {
            case "Home / Browse" -> "Browse food";
            case "My Orders" -> "My orders";
            case "Sell Food" -> "Sell food";
            default -> page;
        };
    }

    /** Page titles in sentence case, as in the design. Sidebar labels stay as they are. */
    private static String titleFor(String page) {
        return switch (page) {
            case "Seller Applications" -> "Seller applications";
            case "Food Listings" -> "Food listings";
            case "Activity Logs" -> "Activity logs";
            case "Admin Settings" -> "Admin settings";
            default -> label(page);
        };
    }

    private static String subtitleFor(String page) {
        return switch (page) {
            case "Home / Browse" -> "Fresh from classmates. Reserve now, pay cash at pickup";
            case "My Orders" -> "Food you reserved, and where and when to pick it up";
            case "Sell Food" -> "Apply once. After an admin approves you, you can post listings";
            case "Your shop" -> "Your listings and the orders coming in";
            case "History" -> "Every purchase and sale, including cancelled orders";
            case "Food details" -> "Reserve now, pay cash when you pick it up";
            case "Add a listing", "Edit listing" -> "Buyers see this on Browse food";
            case "Dashboard" -> "Campus at a glance";
            case "Students" -> "Accounts, seller status and restrictions";
            case "Seller Applications" -> "Review who can sell on campus";
            case "Food Listings" -> "Every listing, including hidden and removed ones";
            case "Orders" -> "Read-only. Buyers and sellers manage their own orders";
            case "Activity Logs" -> "Every administrator action, with its reason";
            case "Admin Settings" -> "Your administrator account";
            default -> "";
        };
    }

    public void refreshSession() {
        long generation = sessionGeneration;
        if (user == null) return;
        Tasks.run(this, service::currentUser, fresh -> {
            if (generation != sessionGeneration) return;
            if (fresh == null) { showLogin(); return; }
            boolean wasRestricted = user.isSuspended(); user = fresh;
            if (fresh.isSuspended()) showRestriction(fresh);
            else if (wasRestricted) signedIn(fresh);
        });
    }

    private void showRestriction(User account) {
        ++screenVersion;
        user = account;
        root.removeAll(); pages.removeAll(); navigation.clear(); FoodArt.clearCache();
        root.add(new RestrictedPanel(this, account), "restricted"); rootLayout.show(root, "restricted");
        root.revalidate(); root.repaint();
    }

    public void showContent(JComponent component, String heading) {
        title.setText(titleFor(heading)); String sub = subtitleFor(heading);
        subtitle.setText(sub.isEmpty() ? " " : sub); subtitle.setVisible(!sub.isEmpty()); pages.removeAll(); pages.add(component, "current");
        pageLayout.show(pages, "current"); pages.revalidate(); pages.repaint();
    }
    public void details(long productId) {
        if (user == null || user.isAdmin() || user.isSuspended()) return;
        selectNavigation("Home / Browse");
        long version = ++screenVersion;
        Tasks.run(this, () -> service.product(productId), product -> {
            if (version == screenVersion && user != null) showContent(new FoodDetailsPanel(this, product), "Food details");
        });
    }
    public void edit(com.campusbites.model.Product product) {
        if (user == null || user.isAdmin() || user.isSuspended()) return;
        selectNavigation("Sell Food");
        long version = ++screenVersion, actor = user.id();
        Tasks.run(this, () -> service.sellerStatus(actor), status -> {
            if (version != screenVersion || user == null || user.id() != actor) return;
            if (!status.status().equals("APPROVED")) { navigate("Sell Food"); return; }
            showContent(new ProductFormPanel(this, product), product == null ? "Add a listing" : "Edit listing");
        });
    }
    public void conversation(long other, Long productId) {
        if (user == null || user.isAdmin() || user.isSuspended()) return;
        selectNavigation("Messages");
        ++screenVersion; showContent(new MessagingPanel(this, other, productId), "Messages");
    }
    public void logout() {
        if (JOptionPane.showConfirmDialog(this, "Log out of Campus Bites?", "See you at the next bite!",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) showLogin();
    }
}

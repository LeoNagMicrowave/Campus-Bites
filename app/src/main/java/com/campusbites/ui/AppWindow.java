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
    private JLabel title, greeting;
    private JButton updates;
    private User user;
    private long screenVersion;
    private long sessionGeneration;

    public AppWindow(MarketplaceService service) {
        this(service, false);
    }

    public AppWindow(MarketplaceService service, boolean setupAdmin) {
        super("Campus Bites • Made on campus. Shared with friends.");
        this.service = service;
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
    public void setUser(User updated) { user = updated; greeting.setText(user.fullName() + (user.isAdmin() ? " · Administrator" : " · Student")); }
    public long screenVersion() { return screenVersion; }
    public long sessionGeneration() { return sessionGeneration; }

    private void showLogin() {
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
        JPanel shell = new JPanel(new BorderLayout());
        JPanel sidebar = Theme.column();
        sidebar.setOpaque(true); sidebar.setBackground(Theme.WHITE);
        sidebar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 0, 2, Theme.INK),
                BorderFactory.createEmptyBorder(0, 12, 12, 12)));
        sidebar.setPreferredSize(new Dimension(220, 600));
        JPanel logo = Theme.column(); logo.setBorder(BorderFactory.createEmptyBorder(25, 8, 25, 0));
        logo.add(Theme.heading("CAMPUS", 25)); logo.add(Theme.heading("BITES", 38));
        JLabel tagline = new JLabel("Your campus. Your cravings."); tagline.setFont(tagline.getFont().deriveFont(11f));
        logo.add(tagline); sidebar.add(logo);
        String[] sections = account.isAdmin()
                ? new String[]{"Dashboard", "Students", "Seller Applications", "Food Listings", "Orders", "Activity Logs", "Admin Settings"}
                : new String[]{"Home / Browse", "My Orders", "Sell Food", "History", "Messages", "Profile"};
        for (String page : sections) {
            JButton button = Theme.button(page, () -> navigate(page));
            button.setIcon(new NavigationIcon(page)); button.setIconTextGap(10);
            button.setMaximumSize(new Dimension(216, 49)); button.setPreferredSize(new Dimension(216, 49));
            button.setHorizontalAlignment(SwingConstants.LEFT); sidebar.add(button); navigation.put(page, button);
            sidebar.add(Box.createVerticalStrut(4));
        }
        sidebar.add(Box.createVerticalGlue());
        JLabel footer = new JLabel("Made by students, for students."); footer.setFont(footer.getFont().deriveFont(11f));
        sidebar.add(footer); sidebar.add(Box.createVerticalStrut(12));
        sidebar.add(Theme.button("Log out", this::logout));
        shell.add(sidebar, BorderLayout.WEST);
        JPanel center = new JPanel(new BorderLayout(0, 15));
        center.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        JPanel header = new JPanel(new BorderLayout());
        title = Theme.heading("The campus menu", 25); header.add(title, BorderLayout.WEST);
        greeting = new JLabel(user.fullName() + (account.isAdmin() ? " · Administrator" : " · Student"));
        greeting.putClientProperty("html.disable", true);
        greeting.setPreferredSize(new Dimension(180, 25));
        greeting.setToolTipText(user.fullName());
        updates = Theme.button(account.isAdmin() ? "Refresh" : "Updates · 0", () -> navigate(account.isAdmin() ? "Dashboard" : "My Orders"));
        updates.setToolTipText("Pending incoming orders and orders ready for your pickup. Open Sell Food to manage incoming orders.");
        header.add(Theme.row(greeting, updates,
                Theme.button(account.isAdmin() ? "Settings" : "My profile", () -> navigate(account.isAdmin() ? "Admin Settings" : "Profile"))), BorderLayout.EAST);
        center.add(header, BorderLayout.NORTH); center.add(pages);
        shell.add(center); root.add(shell, "dashboard"); rootLayout.show(root, "dashboard");
        navigate(account.isAdmin() ? "Dashboard" : "Home / Browse"); root.revalidate(); root.repaint();
    }

    public void navigate(String page) {
        if (user == null) return;
        long version = ++screenVersion, generation = sessionGeneration;
        selectNavigation(page);
        showContent(Theme.empty("One moment…", "Refreshing your campus information.", null, null), page);
        Tasks.run(this, () -> {
            User fresh = service.currentUser();
            String seller = fresh != null && !fresh.isAdmin() && !fresh.isSuspended() && page.equals("Sell Food")
                    ? service.sellerStatus(fresh.id()).status() : "";
            return new Route(fresh, seller);
        }, route -> {
            if (generation != sessionGeneration || version != screenVersion) return;
            if (route.user() == null) { showLogin(); return; }
            user = route.user();
            if (user.isSuspended()) { showRestriction(user); return; }
            if (user.isAdmin()) {
                if (!navigation.containsKey(page)) { navigate("Dashboard"); return; }
                showContent(new AdminPanel(this, page), page); return;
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
            showContent(content, page);
            long actor = user.id();
            Tasks.run(this, () -> appUpdates(actor), count -> {
                if (user != null && user.id() == actor && screenVersion == version) updates.setText("Updates · " + count);
            });
        });
    }

    private record Route(User user, String sellerStatus) {}

    private void selectNavigation(String page) {
        navigation.forEach((name, button) -> button.setBackground(name.equals(page) ? Theme.YELLOW : Theme.WHITE));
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

    private long appUpdates(long actor) {
        long incoming = service.sellerStatus(actor).status().equals("APPROVED")
                ? service.sellerOrders(actor).stream().filter(o -> o.status() == com.campusbites.model.OrderStatus.PENDING).count() : 0;
        return incoming
                + service.buyerOrders(actor).stream().filter(o -> o.status() == com.campusbites.model.OrderStatus.READY_FOR_PICKUP).count();
    }

    public void showContent(JComponent component, String heading) {
        title.setText(heading); pages.removeAll(); pages.add(component, "current");
        pageLayout.show(pages, "current"); pages.revalidate(); pages.repaint();
    }
    public void details(long productId) {
        if (user == null || user.isAdmin() || user.isSuspended()) return;
        selectNavigation("Home / Browse");
        long version = ++screenVersion;
        Tasks.run(this, () -> service.product(productId), product -> {
            if (version == screenVersion && user != null) showContent(new FoodDetailsPanel(this, product), "Fresh from campus");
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
        ++screenVersion; showContent(new MessagingPanel(this, other, productId), "Campus conversations");
    }
    public void logout() {
        if (JOptionPane.showConfirmDialog(this, "Log out of Campus Bites?", "See you at the next bite!",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) showLogin();
    }
}

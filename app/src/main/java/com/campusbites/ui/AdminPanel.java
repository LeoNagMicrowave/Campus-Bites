package com.campusbites.ui;

import com.campusbites.model.*;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/** Read-only management tables with explicit, service-authorized moderation actions. */
public final class AdminPanel extends JPanel implements Tasks.FailureFeedback {
    private final AppWindow app;
    private final String section;
    private final long actor, screen;
    private final JPanel details = new JPanel(new BorderLayout(12, 12));
    private final JTextField search = new JTextField(18);
    private final JComboBox<String> status = new JComboBox<>(), category = new JComboBox<>(new String[]{"All categories", "Meals", "Snacks", "Drinks", "Desserts"});
    private final JLabel count = new JLabel("Loading…");
    private final JTable table = new JTable();
    private final JButton refresh = Theme.button("Refresh", this::refresh);
    private List<?> records = List.of(), shown = List.of();
    private Map<Long, SellerProfile> sellerProfiles = Map.of();
    private Map<Long, User> students = Map.of();
    private boolean busy;
    private boolean refreshAfterFailure;
    @Override public void failed(String message) { refreshAfterFailure = busy; }
    private long request;

    public AdminPanel(AppWindow app, String section) {
        super(new BorderLayout(12, 12)); this.app = app; this.section = section;
        actor = app.user().id(); screen = app.screenVersion();
        if (section.equals("Admin Settings")) { settings(); return; }
        if (section.equals("Dashboard")) { dashboard(); return; }
        search.putClientProperty("JTextField.placeholderText", "Search " + section.toLowerCase());
        search.getAccessibleContext().setAccessibleName("Search " + section);
        Theme.searchField(search); search.setPreferredSize(new Dimension(360, 42));
        String[] options = switch (section) {
            case "Students" -> new String[]{"All statuses", "Active", "Suspended", "Approved sellers", "Unverified buyers"};
            case "Seller Applications" -> new String[]{"All statuses", "Pending", "Approved", "Rejected"};
            case "Food Listings" -> new String[]{"All statuses", "Available", "Hidden", "Seller removed", "Out of stock"};
            case "Orders" -> new String[]{"All statuses", "Pending", "Accepted", "Preparing", "Ready for Pickup", "Completed", "Cancelled", "Rejected"};
            default -> new String[]{"All actions", "APPROVE", "REJECT", "SUSPEND", "REACTIVATE", "HIDE", "RESTORE"};
        };
        for (String option : options) status.addItem(option);
        JPanel controls = new JPanel(new BorderLayout(8, 8));
        JPanel searchWrap = new JPanel(new BorderLayout()); searchWrap.setOpaque(false);
        searchWrap.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0)); searchWrap.add(search, BorderLayout.WEST);
        controls.add(searchWrap); JPanel filters = Theme.row(status);
        if (section.equals("Food Listings")) filters.add(category);
        filters.add(refresh); controls.add(filters, BorderLayout.EAST);
        add(controls, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); table.setRowHeight(35);
        table.setAutoCreateRowSorter(true); table.setFillsViewportHeight(true);
        Theme.table(table);
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showSelection(); });
        JScrollPane tableScroll = Theme.tableScroll(table); tableScroll.setMinimumSize(new Dimension(300, 150));
        JScrollPane detailScroll = Theme.scroll(details); detailScroll.setMinimumSize(new Dimension(300, 180));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, detailScroll);
        split.setResizeWeight(.50); split.setDividerLocation(.50); split.setBorder(BorderFactory.createEmptyBorder());
        add(split); add(count, BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); } public void removeUpdate(DocumentEvent e) { filter(); } public void changedUpdate(DocumentEvent e) { filter(); }
        });
        status.addActionListener(e -> filter()); category.addActionListener(e -> filter());
        refresh();
    }
    private boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }

    private void refresh() {
        if (busy || !current()) return;
        if (section.equals("Dashboard")) { app.navigate("Dashboard"); return; }
        long token = ++request; refresh.setEnabled(false); count.setText("Loading " + section.toLowerCase() + "…");
        Tasks.run(this, () -> {
            Map<Long, SellerProfile> profiles = app.service().adminSellerStatuses(actor);
            Map<Long, User> accounts = app.service().adminUsers(actor, "").stream().collect(java.util.stream.Collectors.toMap(User::id, user -> user));
            List<?> data = switch (section) {
            case "Students" -> app.service().adminUsers(actor, "");
            case "Seller Applications" -> app.service().applications(actor, null);
            case "Food Listings" -> app.service().adminProducts(actor, "");
            case "Orders" -> app.service().adminOrders(actor);
            default -> app.service().auditLogs(actor);
            };
            return new Loaded(data, profiles, accounts);
        }, loaded -> { if (current() && token == request) { records = loaded.records(); sellerProfiles = loaded.profiles(); students = loaded.students(); filter(); } }, () -> refresh.setEnabled(true));
    }
    private void filter() {
        String needle = search.getText().strip().toLowerCase(java.util.Locale.ROOT);
        String selected = String.valueOf(status.getSelectedItem());
        shown = records.stream().filter(record -> searchable(record).toLowerCase(java.util.Locale.ROOT).contains(needle))
                .filter(record -> matchesStatus(record, selected)).filter(record -> !(record instanceof Product p)
                        || category.getSelectedIndex() == 0 || p.category().equals(category.getSelectedItem())).toList();
        String[] columns = switch (section) {
            case "Students" -> new String[]{"Student ID", "Full name", "Email", "Account", "Seller", "Registered"};
            case "Seller Applications" -> new String[]{"Application", "Applicant", "Shop", "Status", "Submitted"};
            case "Food Listings" -> new String[]{"Listing", "Seller", "Category", "Price", "Stock", "State"};
            case "Orders" -> new String[]{"Order", "Product", "Buyer", "Seller", "Total", "Status", "Placed"};
            default -> new String[]{"Date", "Administrator", "Action", "Target", "Reason"};
        };
        DefaultTableModel model = new DefaultTableModel(columns, 0) { @Override public boolean isCellEditable(int row, int column) { return false; } };
        for (Object item : shown) model.addRow(row(item));
        table.setModel(model); count.setText(shown.size() + " records · Select a row for details. Column headings sort the results.");
        if (!shown.isEmpty()) table.setRowSelectionInterval(0, 0); else showSelection();
    }
    private String searchable(Object item) {
        if (item instanceof User u) return u.studentId() + " " + u.fullName() + " " + u.email();
        if (item instanceof SellerApplication a) return a.id() + " " + a.studentName() + " " + a.studentId() + " " + a.shopName();
        if (item instanceof Product p) return p.name() + " " + p.sellerName();
        if (item instanceof Order o) return o.id() + " " + o.productName() + " " + o.buyerName() + " " + o.sellerName();
        if (item instanceof AuditLog log) return log.adminName() + " " + log.action() + " " + log.targetType() + " " + log.targetId() + " " + log.reason();
        return "";
    }
    private boolean matchesStatus(Object item, String selected) {
        if (selected.startsWith("All")) return true;
        if (item instanceof User u) return selected.equals("Suspended") ? u.isSuspended() : selected.equals("Active") ? !u.isSuspended() : selected.equals("Approved sellers") ? approved(u.id()) : !approved(u.id());
        if (item instanceof SellerApplication a) return a.status().equalsIgnoreCase(selected);
        if (item instanceof Product p) return switch (selected) { case "Hidden" -> p.hidden(); case "Seller removed" -> !p.active(); case "Out of stock" -> p.stock() == 0; default -> p.active() && !p.hidden() && p.stock() > 0 && approved(p.sellerId()) && students.containsKey(p.sellerId()) && !students.get(p.sellerId()).isSuspended(); };
        if (item instanceof Order o) return o.status().toString().equalsIgnoreCase(selected);
        if (item instanceof AuditLog log) return log.action().toUpperCase(java.util.Locale.ROOT).contains(selected);
        return true;
    }
    private Object[] row(Object item) {
        if (item instanceof User u) return new Object[]{u.studentId(), u.fullName(), u.email(), u.accountStatus(), sellerSummary(u.id()), u.createdAt()};
        if (item instanceof SellerApplication a) return new Object[]{"#" + a.id(), a.studentName(), a.shopName(), a.status(), a.submittedAt()};
        if (item instanceof Product p) return new Object[]{p.name(), p.sellerName(), p.category(), Money.format(p.priceCentavos()), p.stock(), productState(p)};
        if (item instanceof Order o) return new Object[]{"#" + o.id(), o.productName(), o.buyerName(), o.sellerName(), Money.format(o.totalPriceCentavos()), o.status(), o.createdAt()};
        AuditLog log = (AuditLog) item; return new Object[]{log.createdAt(), log.adminName(), log.action(), log.targetType() + " #" + log.targetId(), log.reason()};
    }
    private String productState(Product p) { return (p.hidden() ? "Hidden" : "Visible") + (p.active() ? "" : " · Seller removed") + (p.stock() == 0 ? " · Out of stock" : "") + (students.containsKey(p.sellerId()) && students.get(p.sellerId()).isSuspended() ? " · Seller suspended" : "") + (!approved(p.sellerId()) ? " · Seller unverified" : ""); }
    private boolean approved(long user) { return sellerSummary(user).equals("APPROVED"); }
    private String sellerSummary(long user) { SellerProfile profile = sellerProfiles.get(user); return profile == null ? "NOT_APPLIED" : profile.status(); }
    private Object selected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= table.getRowCount()) return null;
        int modelRow = table.convertRowIndexToModel(row);
        return modelRow < 0 || modelRow >= shown.size() ? null : shown.get(modelRow);
    }

    private void showSelection() {
        details.removeAll(); Object item = selected();
        Theme.Card card = new Theme.Card(); JPanel content = Theme.column();
        if (item == null) { content.add(Theme.heading("Nothing to review here", 22)); content.add(text("No records match your filters. Clear the search or change the status filter.")); }
        else if (item instanceof User u) {
            content.add(Theme.heading(u.fullName(), 22)); content.add(text("Student ID: " + u.studentId() + "\nSchool email: " + u.email() + "\nRegistered: " + u.createdAt() + "\nAccount: " + u.accountStatus() + (u.suspensionReason() == null ? "" : "\nRestriction: " + u.suspensionReason())));
            content.add(new JLabel("Seller verification: " + sellerSummary(u.id())));
            content.add(Theme.row(Theme.button("Inspect student's listings", () -> studentListings(u)),
                    action(u.isSuspended() ? "Reactivate account" : "Suspend account", () -> moderateUser(u))));
        } else if (item instanceof SellerApplication a) {
            content.add(Theme.heading("Application #" + a.id() + " · " + a.shopName(), 22));
            content.add(text("Applicant: " + a.studentName() + " · " + a.studentId() + "\nEmail: " + a.email() + "\nCategories: " + String.join(", ", a.categories()) + "\nSubmitted: " + a.submittedAt() + "\nStatus: " + a.status() + "\nRules accepted: " + (a.rulesAgreed() ? "Yes" : "No")));
            content.add(text("Reason for applying:\n" + a.reason()));
            if (a.reviewedAt() != null) content.add(text("Reviewed: " + a.reviewedAt() + (a.rejectionReason() == null ? "" : "\nDecision reason: " + a.rejectionReason())));
            if (a.status().equals("PENDING")) content.add(Theme.row(action("Approve seller", () -> review(a, true)), action("Reject application", () -> review(a, false))));
        } else if (item instanceof Product p) {
            content.add(Theme.heading(p.name(), 22));
            JPanel overview = new JPanel(new BorderLayout(16, 8)); overview.setOpaque(false);
            overview.add(new FoodArt(p.imagePath(), p.category(), 150, 110), BorderLayout.WEST);
            overview.add(text("Listing #" + p.id() + " · Seller: " + p.sellerName() + "\n" + p.category() + " · " + Money.format(p.priceCentavos()) + " · Stock: " + p.stock() + "\nState: " + productState(p) + "\nPickup: " + String.join(", ", p.pickupLocations()))); content.add(overview);
            content.add(text(p.description())); if (p.hidden()) content.add(text("Moderation reason: " + p.moderationReason()));
            content.add(action(p.hidden() ? "Restore listing" : "Hide listing", () -> moderateProduct(p)));
        } else if (item instanceof Order o) {
            content.add(Theme.heading("Order #" + o.id() + " · " + o.status(), 22));
            content.add(text(o.productName() + "\nBuyer: " + o.buyerName() + "\nSeller: " + o.sellerName() + "\nQuantity: " + o.quantity() + "\nUnit price: " + Money.format(o.unitPriceCentavos()) + "\nTotal: " + Money.format(o.totalPriceCentavos()) + "\nPickup: " + o.pickupLocation() + "\nPickup time: " + (o.pickupTime() == null ? "Not confirmed" : o.pickupTime()) + "\nPlaced: " + o.createdAt()));
            content.add(Theme.badge("Read-only monitoring · Buyer and seller manage fulfillment", Theme.BROWN));
            User buyer = students.get(o.buyerId()), seller = students.get(o.sellerId());
            if ((buyer != null && buyer.isSuspended()) || (seller != null && seller.isSuspended())) {
                content.add(Theme.prose("Account restriction affects this order. Reservations remain held. Suspended participants cannot act until reactivated; administrators cannot override fulfillment."));
            }
        } else if (item instanceof AuditLog log) {
            content.add(Theme.heading(log.action(), 22)); content.add(text("Administrator: " + log.adminName() + " (#" + log.adminId() + ")\nTarget: " + log.targetType() + " #" + log.targetId() + "\nDate: " + log.createdAt() + "\nReason: " + (log.reason() == null ? "—" : log.reason())));
        }
        card.add(content, BorderLayout.NORTH); details.add(card, BorderLayout.NORTH); details.revalidate(); details.repaint();
        SwingUtilities.invokeLater(() -> details.scrollRectToVisible(new java.awt.Rectangle(0, 0, 1, 1)));
    }
    private JButton action(String label, Runnable task) { JButton button = Theme.primary(label, task); button.setEnabled(!busy); return button; }
    private void moderateUser(User u) {
        String reason = reason(u.isSuspended() ? "Reactivate " + u.fullName() + "?" : "Suspend " + u.fullName() + "?", !u.isSuspended());
        if (reason == null) return;
        mutate(() -> { if (u.isSuspended()) app.service().reactivateUser(actor, u.id(), reason); else app.service().suspendUser(actor, u.id(), reason); return true; });
    }
    private void moderateProduct(Product p) {
        String reason = reason((p.hidden() ? "Restore " : "Hide ") + p.name() + " (#" + p.id() + ")?", !p.hidden());
        if (reason == null) return;
        mutate(() -> { if (p.hidden()) app.service().restoreProduct(actor, p.id(), reason); else app.service().hideProduct(actor, p.id(), reason); return true; });
    }
    private void review(SellerApplication a, boolean approve) {
        String reason = reason((approve ? "Approve " : "Reject ") + a.studentName() + "'s application #" + a.id() + "?", !approve);
        if (reason != null) mutate(() -> { app.service().reviewApplication(actor, a.id(), approve, reason); return true; });
    }
    private String reason(String title, boolean required) {
        JTextArea reason = new JTextArea(4, 30); reason.setLineWrap(true); reason.setWrapStyleWord(true);
        JPanel form = new JPanel(new BorderLayout(8, 8));
        JPanel heading = Theme.column();
        JTextArea target = text(title); target.setColumns(40); heading.add(target);
        heading.add(new JLabel(required ? "Reason required (visible to the affected student):" : "Optional reason for the activity log:"));
        form.add(heading, BorderLayout.NORTH); form.add(new JScrollPane(reason));
        while (JOptionPane.showConfirmDialog(this, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION) {
            String value = reason.getText().strip();
            if ((!required || !value.isBlank()) && value.length() <= 2000) return value;
            JOptionPane.showMessageDialog(this, required && value.isBlank() ? "Please enter a reason." : "Keep the reason within 2,000 characters.");
        } return null;
    }
    private void mutate(Callable<Boolean> work) {
        if (busy || !current()) return; busy = true; refresh.setEnabled(false); showSelection();
        Tasks.run(this, work, saved -> { if (current()) { JOptionPane.showMessageDialog(this, "Saved. The activity log has been updated."); busy = false; refresh(); } }, () -> {
            busy = false; refresh.setEnabled(true);
            if (current()) { if (refreshAfterFailure) { refreshAfterFailure = false; refresh(); } else showSelection(); }
        });
    }
    private void studentListings(User student) {
        Tasks.run(this, () -> app.service().adminProducts(actor, ""), products -> {
            if (!current()) return;
            JPanel entries = Theme.column();
            List<Product> own = products.stream().filter(p -> p.sellerId() == student.id()).toList();
            if (own.isEmpty()) entries.add(new JLabel("This student has no listings."));
            for (Product p : own) entries.add(text("#" + p.id() + " · " + p.name() + "\n" + Money.format(p.priceCentavos()) + " · Stock: " + p.stock() + " · " + productState(p)));
            JScrollPane scroll = Theme.scroll(entries); scroll.setPreferredSize(new Dimension(580, 350));
            JOptionPane.showMessageDialog(this, scroll, student.fullName() + " · Listings", JOptionPane.PLAIN_MESSAGE);
        });
    }
    private void dashboard() {
        JPanel body = new JPanel(new BorderLayout(16, 18)); body.setOpaque(false);
        JPanel head = Theme.column();
        head.add(Theme.heading("Today on campus", 22));
        head.add(Theme.muted("Dark tiles need you. Use the refresh button in the header for the latest numbers."));
        body.add(head, BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(0, 3, 16, 16)); grid.setOpaque(false);
        JPanel stack = new JPanel(new BorderLayout(0, 18)); stack.setOpaque(false);
        stack.add(grid, BorderLayout.NORTH); body.add(stack, BorderLayout.CENTER);
        add(Theme.scroll(body));
        Tasks.run(this, () -> app.service().dashboardCounts(actor), totals -> {
            if (!current()) return;
            String[] labels = {"Registered students", "Verified sellers", "Pending applications", "Available listings", "Pending orders", "Completed orders"};
            String[] pages = {"Students", "Seller Applications", "Seller Applications", "Food Listings", "Orders", "Orders"};
            int[] values = {totals.students(), totals.approvedSellers(), totals.pendingApplications(), totals.activeProducts(), totals.pendingOrders(), totals.completedOrders()};
            for (int i = 0; i < labels.length; i++) {
                boolean attention = (i == 2) && values[i] > 0;
                Theme.Card card = new Theme.Card(new BorderLayout(0, 4), attention ? Theme.INK : Theme.WHITE).hoverable();
                card.setBorder(BorderFactory.createEmptyBorder(18, 22, 22, 22));
                JLabel number = Theme.heading(Integer.toString(values[i]), 44);
                JLabel label = new JLabel(labels[i]); label.setFont(Theme.MEDIUM.deriveFont(13.5f));
                JLabel open = Theme.muted("Open " + pages[i] + " →");
                if (attention) { number.setForeground(Theme.CREAM); label.setForeground(Theme.CREAM); open.setForeground(Theme.YELLOW); }
                card.add(number, BorderLayout.NORTH); card.add(label); card.add(open, BorderLayout.SOUTH);
                String page = pages[i];
                card.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { app.navigate(page); } });
                grid.add(card);
            }
            JTextArea note = text("Registered students and verified sellers include suspended accounts. Available listings meet account, approval, moderation, removal and stock requirements. Order counts preserve all existing transactions.");
            note.setForeground(Theme.MUTED); note.setFont(Theme.SMALL.deriveFont(12.5f));
            stack.add(note, BorderLayout.CENTER); body.revalidate(); body.repaint();
        });
    }
    private void settings() {
        Theme.Card card = new Theme.Card(); JPanel form = Theme.column();
        form.add(Theme.heading("Keep your administrator account secure", 24));
        form.add(text("There is one administrator account. Password changes require your current password. Additional administrator registration is not available."));
        JPasswordField current = new JPasswordField(), replacement = new JPasswordField(), confirm = new JPasswordField();
        AuthPanel.field(form, "Current password", current); AuthPanel.field(form, "New password (at least 8 characters)", replacement); AuthPanel.field(form, "Confirm new password", confirm);
        JButton save = Theme.primary("Change administrator password", () -> {});
        save.addActionListener(e -> {
            if (busy || !current()) return;
            char[] old = current.getPassword(), next = replacement.getPassword(), repeated = confirm.getPassword();
            boolean matches = Arrays.equals(next, repeated); Arrays.fill(repeated, '\0');
            if (!matches) { Arrays.fill(old, '\0'); Arrays.fill(next, '\0'); Tasks.error(this, new IllegalArgumentException("New passwords do not match.")); return; }
            busy = true; save.setEnabled(false);
            Tasks.run(this, () -> { try { app.service().changePassword(actor, old, next); return true; } finally { Arrays.fill(old, '\0'); Arrays.fill(next, '\0'); } }, changed -> {
                if (current()) { current.setText(""); replacement.setText(""); confirm.setText(""); JOptionPane.showMessageDialog(this, "Administrator password updated."); }
            }, () -> { busy = false; save.setEnabled(true); });
        });
        form.add(Box.createVerticalStrut(16)); form.add(save); card.add(form, BorderLayout.NORTH); add(Theme.scroll(card));
    }
    private static JTextArea text(String value) {
        JTextArea text = new JTextArea(value == null ? "" : value); text.setEditable(false); text.setOpaque(false); text.setLineWrap(true); text.setWrapStyleWord(true);
        text.setFont(UIManager.getFont("Label.font")); text.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0)); return text;
    }
    private record Loaded(List<?> records, Map<Long, SellerProfile> profiles, Map<Long, User> students) {}
}

package com.campusbites.ui;

import com.campusbites.model.AuditLog;
import com.campusbites.model.Product;
import com.campusbites.model.SellerApplication;
import com.campusbites.model.User;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;

/** Every administrator decision with its reason, newest first. Entries can't be edited. */
final class AdminLogsPanel extends AdminReviewPanel<AuditLog> {
    private volatile Map<Long, String> userNames = Map.of(), productNames = Map.of(), applicationNames = Map.of();

    AdminLogsPanel(AppWindow app) {
        super(app, "Search action, student, listing or reason", 52);
        start();
    }

    @Override protected List<AuditLog> load() {
        userNames = app.service().adminUsers(actor, "").stream().collect(Collectors.toMap(User::id, User::fullName, (a, b) -> a));
        productNames = app.service().adminProducts(actor, "").stream().collect(Collectors.toMap(Product::id, Product::name, (a, b) -> a));
        applicationNames = app.service().applications(actor, null).stream()
                .collect(Collectors.toMap(SellerApplication::id, a -> a.shopName() + " · " + a.studentName(), (a, b) -> a));
        return app.service().auditLogs(actor).stream().sorted(Comparator.comparingLong(AuditLog::id).reversed()).toList();
    }

    /** "APPROVE_SELLER" → "Approved seller". Unknown actions fall back to readable text. */
    static String action(String raw) {
        return switch (raw) {
            case "APPROVE_SELLER" -> "Approved seller";
            case "REJECT_SELLER" -> "Rejected seller";
            case "SUSPEND_STUDENT" -> "Suspended student";
            case "REACTIVATE_STUDENT" -> "Reactivated student";
            case "HIDE_LISTING" -> "Hid listing";
            case "RESTORE_LISTING" -> "Restored listing";
            default -> Theme.friendly(raw);
        };
    }

    private static boolean negative(String raw) { return raw.startsWith("REJECT") || raw.startsWith("SUSPEND") || raw.startsWith("HIDE"); }

    private String target(AuditLog log) {
        String name = switch (log.targetType()) {
            case "USER" -> userNames.get(log.targetId());
            case "PRODUCT" -> productNames.get(log.targetId());
            default -> applicationNames.get(log.targetId());
        };
        return name != null ? name : kind(log) + " #" + log.targetId();
    }

    private static String kind(AuditLog log) {
        return switch (log.targetType()) { case "USER" -> "Student"; case "PRODUCT" -> "Listing"; default -> "Application"; };
    }

    @Override protected List<Chip<AuditLog>> chips() {
        return List.of(new Chip<>("All", l -> true),
                new Chip<>("Sellers", l -> l.action().endsWith("_SELLER")),
                new Chip<>("Students", l -> l.action().endsWith("_STUDENT")),
                new Chip<>("Listings", l -> l.action().endsWith("_LISTING")));
    }

    @Override protected List<Column<AuditLog>> columns() {
        return List.of(
                new Column<>("Date", 160, l -> stamp(l.createdAt())),
                new Column<>("Action", 170, l -> action(l.action()), new ActionRenderer()),
                new Column<>("Target", 210, this::target),
                new Column<>("Administrator", 150, l -> MarketplacePanel.firstAndInitial(l.adminName()),
                        pictureCell((l, s) -> Avatars.of(l.adminId(), l.adminName(), s, true), false)),
                new Column<>("Reason", 230, l -> l.reason() == null || l.reason().isBlank() ? "—" : l.reason()));
    }

    /** Action as a small tag: green for approvals and restores, red for rejections, suspensions and hiding. */
    private final class ActionRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable grid, Object value, boolean isSelected, boolean focus, int row, int column) {
            AuditLog log = recordAt(row);
            JLabel tag = Theme.badge(value == null ? "" : value.toString(), log != null && negative(log.action()) ? Theme.RED : Theme.GREEN);
            JPanel cell = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, Math.max(0, (grid.getRowHeight() - tag.getPreferredSize().height) / 2)));
            cell.setBackground(isSelected ? Theme.SURFACE : Theme.WHITE); cell.add(tag);
            return cell;
        }
    }

    @Override protected String searchable(AuditLog l) { return action(l.action()) + " " + l.action() + " " + target(l) + " " + l.adminName() + " " + l.reason() + " #" + l.targetId(); }
    @Override protected long idOf(AuditLog l) { return l.id(); }
    @Override protected String noun() { return "entries"; }
    @Override protected String emptyTitle() { return "No admin actions yet"; }
    @Override protected String emptyText() { return "Approvals, suspensions and hidden listings are recorded here with their reasons."; }

    @Override protected void details(AuditLog l, JPanel content, JPanel actions) {
        JPanel line = new JPanel(new BorderLayout()); line.setOpaque(false);
        line.add(Theme.muted("Entry #" + l.id()), BorderLayout.WEST);
        JPanel tag = new JPanel(new GridBagLayout()); tag.setOpaque(false);
        tag.add(Theme.badge(action(l.action()), negative(l.action()) ? Theme.RED : Theme.GREEN));
        line.add(tag, BorderLayout.EAST); line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        content.add(line); content.add(Box.createVerticalStrut(4));
        content.add(title(target(l)));
        content.add(Theme.muted(kind(l) + " #" + l.targetId()));
        content.add(Box.createVerticalStrut(18));
        content.add(person(l.adminId(), l.adminName(), "Administrator", 40));
        content.add(Box.createVerticalStrut(18));
        content.add(facts(fact("When", stamp(l.createdAt())), fact("Action", action(l.action()))));
        section(content, "Reason", quote(l.reason(), negative(l.action()) ? Theme.RED_SOFT : Color.decode("#F7F4EE"), negative(l.action()) ? Theme.RED : Theme.INK));
        section(content, "Record", quote("Saved together with the decision. Entries can't be edited or deleted in the app.", Color.decode("#F7F4EE"), Color.decode("#4A4740")));
    }
}

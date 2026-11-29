package com.campusbites.ui;

import java.awt.*;
import java.awt.geom.*;
import javax.swing.Icon;

/**
 * Small line icons drawn in code (no image files), in the thin rounded style of the design.
 * Each icon is drawn on a 24-unit grid and scaled to its size.
 */
public final class Icons implements Icon {
    private final String name;
    private final int size;
    private final Color color;
    private final float stroke;

    public Icons(String name, int size, Color color) { this(name, size, color, 1.8f); }
    public Icons(String name, int size, Color color, float stroke) {
        this.name = name; this.size = size; this.color = color; this.stroke = stroke;
    }
    /** Uses the component's foreground colour (for icons inside buttons). */
    public static Icons of(String name, int size) { return new Icons(name, size, null); }

    public int getIconWidth() { return size; }
    public int getIconHeight() { return size; }

    public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(x, y);
        double s = size / 24.0; g.scale(s, s);
        g.setColor(color != null ? color : c != null ? c.getForeground() : Theme.INK);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        draw(g, name);
        g.dispose();
    }

    static void draw(Graphics2D g, String name) {
        switch (name) {
            case "home" -> {
                g.draw(path(3, 10, 12, 3, 21, 10)); g.draw(new RoundRectangle2D.Double(5, 9.5, 14, 11.5, 2, 2));
                g.draw(new Line2D.Double(10, 21, 10, 15)); g.draw(new Line2D.Double(14, 21, 14, 15)); g.draw(new Line2D.Double(10, 15, 14, 15));
            }
            case "receipt" -> {
                g.draw(new RoundRectangle2D.Double(5, 3, 14, 18, 3, 3));
                g.draw(new Line2D.Double(9, 8, 15, 8)); g.draw(new Line2D.Double(9, 12, 15, 12)); g.draw(new Line2D.Double(9, 16, 13, 16));
            }
            case "tag" -> {
                g.draw(path(3, 4, 3, 11, 13, 21, 21, 13, 11, 3, 4, 3, 3, 4));
                g.fill(new Ellipse2D.Double(6.6, 6.6, 2.4, 2.4));
            }
            case "clock" -> { g.draw(new Ellipse2D.Double(3, 3, 18, 18)); g.draw(path(12, 7, 12, 12, 15.5, 14)); }
            case "chat" -> {
                g.draw(path(4, 5, 20, 5, 20, 16, 9, 16, 5, 20, 5, 16, 4, 16, 4, 5));
                g.draw(new Line2D.Double(8, 9.5, 16, 9.5)); g.draw(new Line2D.Double(8, 12.5, 13, 12.5));
            }
            case "user" -> { g.draw(new Ellipse2D.Double(8, 3.5, 8, 8)); g.draw(new Arc2D.Double(4.5, 13.5, 15, 13, 0, 180, Arc2D.OPEN)); }
            case "users" -> {
                g.draw(new Ellipse2D.Double(5, 4, 7, 7)); g.draw(new Arc2D.Double(2, 13.5, 13, 11, 0, 180, Arc2D.OPEN));
                g.draw(new Arc2D.Double(13, 4, 6, 7, -90, 180, Arc2D.OPEN)); g.draw(new Arc2D.Double(16, 13.5, 6, 11, 0, 90, Arc2D.OPEN));
            }
            case "clipboard" -> {
                g.draw(new RoundRectangle2D.Double(5, 4.5, 14, 17, 3, 3)); g.draw(new RoundRectangle2D.Double(9, 3, 6, 3.5, 1.5, 1.5));
                g.draw(path(9, 13, 11, 15, 15, 11));
            }
            case "list" -> {
                for (int i = 0; i < 3; i++) { g.draw(new Line2D.Double(9, 7 + i * 5, 20, 7 + i * 5)); g.fill(new Ellipse2D.Double(4.2, 6.2 + i * 5, 1.8, 1.8)); }
            }
            case "activity" -> g.draw(path(3, 12, 7, 12, 10, 5, 14, 19, 17, 12, 21, 12));
            case "settings" -> {
                g.draw(new Line2D.Double(4, 7, 20, 7)); g.draw(new Line2D.Double(4, 12, 20, 12)); g.draw(new Line2D.Double(4, 17, 20, 17));
                fillDot(g, 9, 7); fillDot(g, 15, 12); fillDot(g, 8, 17);
            }
            case "dashboard" -> {
                g.draw(new RoundRectangle2D.Double(3.5, 3.5, 7, 9, 2, 2)); g.draw(new RoundRectangle2D.Double(13.5, 3.5, 7, 5, 2, 2));
                g.draw(new RoundRectangle2D.Double(13.5, 11.5, 7, 9, 2, 2)); g.draw(new RoundRectangle2D.Double(3.5, 15.5, 7, 5, 2, 2));
            }
            case "logout" -> { g.draw(path(10, 4, 5, 4, 5, 20, 10, 20)); g.draw(new Line2D.Double(9, 12, 20, 12)); g.draw(path(16, 8, 20, 12, 16, 16)); }
            case "bell" -> {
                g.draw(path(6, 16, 6, 10.5)); g.draw(new Arc2D.Double(6, 4.5, 12, 12, 0, 180, Arc2D.OPEN)); g.draw(path(18, 10.5, 18, 16));
                g.draw(path(4.5, 17, 19.5, 17)); g.draw(new Arc2D.Double(10, 17, 4, 4, 180, 180, Arc2D.OPEN));
            }
            case "refresh" -> { g.draw(new Arc2D.Double(4.5, 4.5, 15, 15, 30, 290, Arc2D.OPEN)); g.draw(path(17.5, 3.5, 17.6, 7.6, 13.6, 7.4)); }
            case "search" -> { g.draw(new Ellipse2D.Double(4, 4, 12, 12)); g.draw(new Line2D.Double(14.5, 14.5, 20, 20)); }
            case "pin" -> {
                Path2D p = new Path2D.Double(); p.moveTo(12, 21); p.curveTo(12, 21, 5, 14.5, 5, 9.5); p.curveTo(5, 5.4, 8.1, 3, 12, 3);
                p.curveTo(15.9, 3, 19, 5.4, 19, 9.5); p.curveTo(19, 14.5, 12, 21, 12, 21); g.draw(p);
                g.draw(new Ellipse2D.Double(9.5, 7, 5, 5));
            }
            case "cash" -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(path(15, 8.5, 10.5, 8.5)); g.draw(new Arc2D.Double(8, 8.5, 5, 3.5, 90, 180, Arc2D.OPEN));
                g.draw(new Arc2D.Double(11, 12, 5, 3.5, 270, 180, Arc2D.OPEN)); g.draw(path(9, 15.5, 13.5, 15.5)); g.draw(new Line2D.Double(12, 6.5, 12, 17.5));
            }
            case "check" -> g.draw(path(5, 12.5, 10, 17, 19, 7));
            case "send" -> { g.draw(path(21, 3, 3, 10.5, 11, 13, 13.5, 21, 21, 3)); g.draw(new Line2D.Double(11, 13, 21, 3)); }
            case "plus" -> { g.draw(new Line2D.Double(12, 5, 12, 19)); g.draw(new Line2D.Double(5, 12, 19, 12)); }
            case "lock" -> { g.draw(new RoundRectangle2D.Double(5, 10.5, 14, 10, 2.5, 2.5)); g.draw(new Arc2D.Double(8, 4, 8, 11, 0, 180, Arc2D.OPEN)); g.draw(new Line2D.Double(8, 9.5, 8, 10.5)); g.draw(new Line2D.Double(16, 9.5, 16, 10.5)); }
            case "chevron-up" -> g.draw(path(6, 15, 12, 9, 18, 15));
            case "chevron-down" -> g.draw(path(6, 9, 12, 15, 18, 9));
            case "chevron-right" -> g.draw(path(9.5, 6, 15.5, 12, 9.5, 18));
            case "chevron-left" -> g.draw(path(14.5, 6, 8.5, 12, 14.5, 18));
            case "arrow-left" -> { g.draw(new Line2D.Double(19, 12, 5, 12)); g.draw(path(11, 6, 5, 12, 11, 18)); }
            case "image" -> {
                g.draw(new RoundRectangle2D.Double(3, 4, 18, 16, 3, 3)); g.draw(new Ellipse2D.Double(7, 7.5, 3.5, 3.5));
                g.draw(path(3.5, 17, 9, 12.5, 13, 16, 16, 13, 20.5, 17));
            }
            case "edit" -> { g.draw(path(4, 20, 4, 16, 15, 5, 19, 9, 8, 20, 4, 20)); g.draw(new Line2D.Double(13, 7, 17, 11)); }
            case "trash" -> {
                g.draw(new Line2D.Double(4, 7, 20, 7)); g.draw(path(9, 7, 9, 4, 15, 4, 15, 7));
                g.draw(path(6, 7, 7, 20, 17, 20, 18, 7)); g.draw(new Line2D.Double(10, 11, 10, 16)); g.draw(new Line2D.Double(14, 11, 14, 16));
            }
            case "eye-off" -> {
                Path2D p = new Path2D.Double(); p.moveTo(3, 12); p.curveTo(6, 7, 9, 5.5, 12, 5.5); p.curveTo(15, 5.5, 18, 7, 21, 12);
                p.curveTo(18, 17, 15, 18.5, 12, 18.5); p.curveTo(9, 18.5, 6, 17, 3, 12); g.draw(p); g.draw(new Line2D.Double(4, 4, 20, 20));
            }
            // Food: one line drawing per category, as on the browse cards.
            case "Meals" -> {
                g.draw(new Arc2D.Double(4, 6, 16, 14, 180, 180, Arc2D.OPEN)); g.draw(new Line2D.Double(3.5, 13, 20.5, 13));
                Path2D steam = new Path2D.Double(); steam.moveTo(9, 10); steam.curveTo(8, 8, 10, 7, 9, 4.5); g.draw(steam);
                Path2D steam2 = new Path2D.Double(); steam2.moveTo(14, 10); steam2.curveTo(13, 8, 15, 7, 14, 4.5); g.draw(steam2);
            }
            case "Snacks" -> {
                g.draw(new Arc2D.Double(4.5, 7, 15, 14, 0, 180, Arc2D.OPEN)); g.draw(new Line2D.Double(3.5, 17.5, 20.5, 17.5));
                g.draw(new Line2D.Double(12, 8, 12, 11)); g.draw(new Line2D.Double(9.5, 9, 10.5, 11)); g.draw(new Line2D.Double(14.5, 9, 13.5, 11));
                g.draw(new Line2D.Double(4, 20, 20, 20));
            }
            case "Drinks" -> {
                g.draw(path(5.5, 8, 18.5, 8)); g.draw(path(6.5, 8, 8, 20.5, 16, 20.5, 17.5, 8));
                g.draw(path(12, 8, 13, 3.5, 15.5, 3.5));
            }
            case "Desserts" -> {
                g.draw(path(8.5, 12, 6.5, 18, 17.5, 18, 15.5, 12, 8.5, 12)); g.draw(new Line2D.Double(4, 20.5, 20, 20.5));
                g.draw(new Arc2D.Double(9.5, 9.5, 5, 5, 0, 180, Arc2D.OPEN)); g.draw(new Line2D.Double(12, 9.5, 12, 7));
            }
            case "bag" -> {
                g.draw(path(5, 8, 19, 8, 18, 20.5, 6, 20.5, 5, 8)); g.draw(new Arc2D.Double(9, 4, 6, 7, 0, 180, Arc2D.OPEN));
            }
            default -> g.draw(new RoundRectangle2D.Double(4, 4, 16, 16, 4, 4));
        }
    }

    private static void fillDot(Graphics2D g, double x, double y) {
        Color keep = g.getColor(); g.draw(new Ellipse2D.Double(x - 2, y - 2, 4, 4)); g.setColor(keep);
    }

    private static Path2D path(double... xy) {
        Path2D p = new Path2D.Double(); p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        return p;
    }

    /** Icon name for each sidebar page. */
    public static String forPage(String page) {
        return switch (page) {
            case "Home / Browse" -> "home";
            case "My Orders" -> "receipt";
            case "Sell Food" -> "tag";
            case "History" -> "clock";
            case "Messages" -> "chat";
            case "Profile" -> "user";
            case "Dashboard" -> "dashboard";
            case "Students" -> "users";
            case "Seller Applications" -> "clipboard";
            case "Food Listings" -> "tag";
            case "Orders" -> "receipt";
            case "Activity Logs" -> "activity";
            case "Admin Settings" -> "settings";
            default -> "list";
        };
    }
}

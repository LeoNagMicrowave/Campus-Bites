package com.campusbites.ui;

import java.awt.*;
import javax.swing.Icon;

/** Small, consistent vector icons: no font or external image dependency. */
final class NavigationIcon implements Icon {
    private final String section;
    NavigationIcon(String section) { this.section = section; }
    public int getIconWidth() { return 18; }
    public int getIconHeight() { return 18; }
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y); g.setColor(Theme.INK); g.setStroke(new BasicStroke(1.5f));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        switch (section) {
            case "Home / Browse", "Dashboard" -> {
                g.drawPolyline(new int[]{1, 9, 17}, new int[]{8, 1, 8}, 3);
                g.drawRect(4, 8, 10, 9); g.drawRect(7, 11, 4, 6);
            }
            case "Profile", "Students" -> {
                g.drawOval(6, 1, 6, 6); g.drawArc(2, 8, 14, 14, 0, 180); g.drawLine(2, 15, 16, 15);
            }
            case "Messages" -> {
                g.drawRoundRect(1, 2, 16, 11, 4, 4); g.drawPolyline(new int[]{4, 4, 8}, new int[]{13, 17, 13}, 3);
                g.drawLine(5, 6, 13, 6); g.drawLine(5, 9, 11, 9);
            }
            case "History" -> {
                g.drawOval(1, 1, 16, 16); g.drawLine(9, 4, 9, 9); g.drawLine(9, 9, 13, 11);
            }
            case "Food Listings", "Sell Food" -> {
                g.drawOval(1, 3, 16, 12); g.drawOval(5, 6, 8, 6);
            }
            case "Admin Settings" -> {
                for (int i = 0; i < 3; i++) { g.drawLine(1, 4 + i * 5, 17, 4 + i * 5); g.drawOval(4 + (i % 2) * 7, 2 + i * 5, 4, 4); }
            }
            default -> {
                g.drawRoundRect(3, 1, 12, 16, 3, 3);
                for (int i = 0; i < 3; i++) g.drawLine(6, 5 + i * 4, 12, 5 + i * 4);
            }
        }
        g.dispose();
    }
}

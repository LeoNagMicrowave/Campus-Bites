package com.campusbites.ui;

import java.awt.*;
import javax.swing.Icon;

/** Sidebar icon for a page; drawn by {@link Icons} in the button's text colour. */
final class NavigationIcon implements Icon {
    private final Icon icon;
    NavigationIcon(String section) { icon = Icons.of("Log out".equals(section) ? "logout" : Icons.forPage(section), 18); }
    public int getIconWidth() { return icon.getIconWidth(); }
    public int getIconHeight() { return icon.getIconHeight(); }
    public void paintIcon(Component component, Graphics graphics, int x, int y) { icon.paintIcon(component, graphics, x, y); }
}

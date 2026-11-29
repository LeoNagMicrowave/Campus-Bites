package com.campusbites.ui;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import javax.swing.*;

/**
 * Round user pictures. A picture is optional: put <user id>.jpg (or .png) in the "avatars" folder
 * inside the marketplace's data folder. Without one, the user's initials are shown on a soft tint.
 */
public final class Avatars {
    private static volatile Path folder;
    private static final Map<Long, BufferedImage> CACHE = new ConcurrentHashMap<>();
    private static final Map<Long, Boolean> MISSING = new ConcurrentHashMap<>();
    private static final Color[] TINTS = {Color.decode("#F4E1DC"), Color.decode("#E3ECEF"), Color.decode("#E7EDE3"), Color.decode("#F2EAD8"), Color.decode("#ECE4D6")};
    private Avatars() {}

    /** Called once the marketplace is open; clears pictures cached for an earlier folder. */
    public static void useFolder(Path dataDirectory) {
        folder = dataDirectory == null ? null : dataDirectory.resolve("avatars");
        CACHE.clear(); MISSING.clear();
    }

    /**
     * Saves a JPG or PNG as this user's picture (replacing any earlier one) and returns once it is
     * on disk. Runs off the event thread via Tasks.
     */
    public static void save(long userId, Path source) throws java.io.IOException {
        if (folder == null) throw new IllegalArgumentException("Pictures aren't available for this marketplace.");
        String file = source.getFileName().toString().toLowerCase(Locale.ROOT);
        String ext = file.substring(file.lastIndexOf('.') + 1);
        if (!java.util.List.of("jpg", "jpeg", "png").contains(ext)) throw new IllegalArgumentException("Choose a JPG or PNG picture.");
        if (Files.size(source) > 10L * 1024 * 1024) throw new IllegalArgumentException("Choose a picture smaller than 10 MB.");
        if (ImageIO.read(source.toFile()) == null) throw new IllegalArgumentException("That file isn't a picture this app can read.");
        Files.createDirectories(folder);
        for (String old : new String[]{"jpg", "jpeg", "png"}) Files.deleteIfExists(folder.resolve(userId + "." + old));
        Files.copy(source, folder.resolve(userId + "." + ext));
        CACHE.remove(userId); MISSING.remove(userId);
    }

    /** A user's picture, or null. Small files read on first use and cached. */
    static BufferedImage picture(Long userId) {
        if (userId == null || folder == null || MISSING.containsKey(userId)) return null;
        BufferedImage cached = CACHE.get(userId);
        if (cached != null) return cached;
        for (String ext : new String[]{"jpg", "jpeg", "png"}) {
            Path file = folder.resolve(userId + "." + ext);
            if (!Files.isRegularFile(file)) continue;
            try {
                BufferedImage image = ImageIO.read(file.toFile());
                if (image != null) { BufferedImage small = shrink(image); CACHE.put(userId, small); return small; }
            } catch (Exception unreadable) { break; }
        }
        MISSING.put(userId, true);
        return null;
    }

    private static BufferedImage shrink(BufferedImage image) {
        int side = Math.min(image.getWidth(), image.getHeight()), target = Math.min(side, 160);
        BufferedImage out = new BufferedImage(target, target, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(image, 0, 0, target, target, (image.getWidth() - side) / 2, (image.getHeight() - side) / 2,
                (image.getWidth() - side) / 2 + side, (image.getHeight() - side) / 2 + side, null);
        g.dispose();
        return out;
    }

    static String initials(String fullName) {
        String[] parts = fullName == null || fullName.isBlank() ? new String[]{"?"} : fullName.strip().split("\\s+");
        String first = parts[0].substring(0, 1), last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.ROOT);
    }

    /** A round avatar of the given size: the user's picture, or initials. */
    public static JComponent of(Long userId, String fullName, int size) {
        return of(userId, fullName, size, false);
    }

    /** As {@link #of(Long, String, int)}; tinted uses a per-person pastel instead of the neutral fill. */
    public static JComponent of(Long userId, String fullName, int size, boolean tinted) {
        Color fill = tinted ? TINTS[(int) Math.floorMod(userId == null ? fullName.hashCode() : userId, (long) TINTS.length)] : Theme.SOFT;
        JPanel circle = new JPanel(null) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                int d = Math.min(getWidth(), getHeight()) - 1;
                BufferedImage photo = picture(userId);
                if (photo != null) {
                    Shape keep = g.getClip(); g.clip(new Ellipse2D.Float(0, 0, d, d));
                    g.drawImage(photo, 0, 0, d, d, null); g.setClip(keep);
                    g.setColor(new Color(43, 33, 24, 30)); g.draw(new Ellipse2D.Float(0, 0, d, d));
                } else {
                    g.setColor(fill); g.fill(new Ellipse2D.Float(0, 0, d, d));
                    String text = initials(fullName);
                    g.setFont(Theme.BOLD.deriveFont(Math.max(8f, size * (size < 28 ? 0.4f : 0.35f))));
                    FontMetrics m = g.getFontMetrics(); g.setColor(Theme.INK);
                    g.drawString(text, (d - m.stringWidth(text)) / 2f + 0.5f, (d + m.getAscent() - m.getDescent()) / 2f + 0.5f);
                }
                g.dispose();
            }
        };
        circle.setOpaque(false);
        Dimension dim = new Dimension(size, size);
        circle.setPreferredSize(dim); circle.setMinimumSize(dim); circle.setMaximumSize(dim);
        circle.getAccessibleContext().setAccessibleName(fullName);
        circle.setToolTipText(fullName);
        JPanel holder = new JPanel(new GridBagLayout()); holder.setOpaque(false); holder.add(circle);
        return holder;
    }
}

package com.campusbites.ui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Product photos load off the EDT; an original vector food illustration is the fallback. */
public final class FoodArt extends JComponent {
    private static final Map<String, BufferedImage> CACHE = new ConcurrentHashMap<>();
    private BufferedImage photo;
    private final String category;
    private static final java.util.concurrent.atomic.AtomicLong GENERATION = new java.util.concurrent.atomic.AtomicLong();
    public static void clearCache() { GENERATION.incrementAndGet(); CACHE.clear(); }
    public FoodArt(String path, String category, int width, int height) {
        this.category = category;
        setPreferredSize(new Dimension(width, height));
        setMinimumSize(new Dimension(70, 80));
        if (path != null && !path.isBlank()) {
            long generation = GENERATION.get();
            photo = CACHE.get(path);
            if (photo == null) new SwingWorker<BufferedImage, Void>() {
                @Override protected BufferedImage doInBackground() throws Exception {
                    try (var input = ImageIO.createImageInputStream(new File(path))) {
                        if (input == null) return null;
                        var readers = ImageIO.getImageReaders(input);
                        if (!readers.hasNext()) return null;
                        var reader = readers.next();
                        try {
                            reader.setInput(input);
                            int sample = Math.max(1, (int) Math.ceil(Math.max(reader.getWidth(0), reader.getHeight(0)) / 1000.0));
                            var options = reader.getDefaultReadParam(); options.setSourceSubsampling(sample, sample, 0, 0);
                            return reader.read(0, options);
                        } finally { reader.dispose(); }
                    }
                }
                @Override protected void done() {
                    try {
                        photo = get();
                        if (photo != null && generation == GENERATION.get()) { if (CACHE.size() >= 40) CACHE.clear(); CACHE.put(path, photo); }
                    } catch (Exception ignored) { setToolTipText("Photo unavailable — showing a food illustration."); }
                    repaint();
                }
            }.execute();
        }
    }
    private Color well;
    private String tag;
    private boolean warn;
    private int radius = 10;
    /** Background behind the food icon; null uses the category's pastel tile. */
    public void setWell(Color color) { well = color; repaint(); }
    /** Small label in the top-left corner, such as "12 left". Warn paints it yellow. */
    public FoodArt tag(String text, boolean warning) { tag = text; warn = warning; repaint(); return this; }
    public FoodArt radius(int value) { radius = value; repaint(); return this; }

    public static Color tint(String category) {
        return switch (category == null ? "" : category) {
            case "Snacks" -> Theme.TILE_SNACKS;
            case "Drinks" -> Theme.TILE_DRINKS;
            case "Desserts" -> Theme.TILE_DESSERTS;
            default -> Theme.TILE_MEALS;
        };
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        java.awt.geom.RoundRectangle2D frame = new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, radius, radius);
        if (photo != null) {
            // Cover the frame (crop, never letterbox) inside a rounded clip.
            Shape keep = g.getClip(); g.clip(frame);
            double scale = Math.max((double) w / photo.getWidth(), (double) h / photo.getHeight());
            int iw = (int) Math.ceil(photo.getWidth() * scale), ih = (int) Math.ceil(photo.getHeight() * scale);
            g.drawImage(photo, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
            g.setClip(keep);
        } else {
            g.setColor(well != null ? well : tint(category)); g.fill(frame);
            int side = Math.min(w, h); int icon = Math.max(16, Math.min(52, side < 90 ? side * 46 / 100 : side * 36 / 100));
            new Icons(category == null || category.isBlank() ? "bag" : category, icon, Theme.INK, icon > 30 ? 1.5f : 1.9f)
                    .paintIcon(this, g, (w - icon) / 2, (h - icon) / 2);
        }
        if (tag != null) {
            g.setFont(Theme.MEDIUM.deriveFont(12f));
            FontMetrics m = g.getFontMetrics();
            int tw = m.stringWidth(tag) + 16, th = 20, tx = 8, ty = 8;
            g.setColor(warn ? Theme.YELLOW : Theme.WHITE); g.fillRoundRect(tx, ty, tw, th, 6, 6);
            g.setColor(Theme.INK); g.drawString(tag, tx + 8, ty + (th + m.getAscent() - m.getDescent()) / 2);
        }
        g.dispose();
    }
}

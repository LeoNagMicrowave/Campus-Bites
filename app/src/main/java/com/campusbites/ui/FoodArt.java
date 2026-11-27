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
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        g.setColor("Drinks".equals(category) ? new Color(217, 232, 242) : new Color(250, 224, 200));
        g.fillRoundRect(0, 0, w, h, 20, 20);
        if (photo != null) {
            double scale = Math.min((double) w / photo.getWidth(), (double) h / photo.getHeight());
            int iw = (int) (photo.getWidth() * scale), ih = (int) (photo.getHeight() * scale);
            g.drawImage(photo, (w-iw)/2, (h-ih)/2, iw, ih, null);
        } else {
            g.translate(w / 2.0, h / 2.0);
            double scale = Math.min(w / 210.0, h / 140.0); g.scale(scale, scale);
            g.setStroke(new BasicStroke(3));
            if ("Drinks".equals(category)) {
                g.setColor(Theme.WHITE); g.fillRoundRect(-32, -45, 64, 100, 12, 12);
                g.setColor(Theme.INK); g.drawRoundRect(-32, -45, 64, 100, 12, 12);
                g.setColor(new Color(135, 83, 53)); g.fillRoundRect(-26, -22, 52, 70, 8, 8);
                g.setColor(Theme.RED); g.drawLine(10, 0, 28, -65);
            } else {
                g.setColor(Theme.WHITE); g.fillOval(-85, -45, 170, 100);
                g.setColor(Theme.INK); g.drawOval(-85, -45, 170, 100);
                g.setColor("Desserts".equals(category) ? new Color(152, 107, 173) : new Color(209, 140, 57));
                for (int i = 0; i < 3; i++) {
                    g.fillRoundRect(-57+i*37, -25+(i%2)*15, 47, 48, 18, 18);
                    g.setColor(Theme.INK); g.drawRoundRect(-57+i*37, -25+(i%2)*15, 47, 48, 18, 18);
                    g.setColor("Desserts".equals(category) ? new Color(152, 107, 173) : new Color(209, 140, 57));
                }
                g.setColor(Theme.GREEN); g.fillOval(-40, -34, 20, 11); g.fillOval(29, 20, 22, 10);
            }
        }
        g.dispose();
    }
}

package com.dmx.caro.client.view;

import com.dmx.caro.common.shop.CosmeticItem;
import com.dmx.caro.common.shop.CosmeticType;
import com.dmx.caro.common.shop.ShopCatalog;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.Icon;

/**
 * Tai va ve cac skin quan X / O / ban co. Skin co file PNG (tai tu internet, dat trong
 * {@code assets/skins/}) se ve bang anh; cac skin con lai ve bang Java2D. Dung chung cho
 * ban co va cua hang de hien thi nhat quan.
 */
public final class SkinAssets {
    private static final Map<String, BufferedImage> IMAGE_CACHE = new HashMap<>();

    private SkinAssets() {
    }

    // ----------------------------------------------------------------- mau sac vector

    public static Color xColor(String skinId) {
        return switch (skinId == null ? "" : skinId) {
            case "x_neon" -> new Color(0, 229, 255);
            case "x_gold" -> new Color(255, 199, 64);
            default -> new Color(193, 62, 62);
        };
    }

    public static Color oColor(String skinId) {
        return switch (skinId == null ? "" : skinId) {
            case "o_neon" -> new Color(255, 64, 180);
            case "o_gold" -> new Color(255, 199, 64);
            default -> new Color(47, 102, 180);
        };
    }

    public static boolean isNeon(String skinId) {
        return "x_neon".equals(skinId) || "o_neon".equals(skinId);
    }

    public static Color boardFill(String boardSkinId) {
        return switch (boardSkinId == null ? "" : boardSkinId) {
            case "board_dark" -> new Color(40, 42, 48);
            case "board_emerald" -> new Color(26, 84, 66);
            case "board_ocean" -> new Color(28, 58, 96);
            case "board_sakura" -> new Color(250, 228, 236);
            default -> new Color(245, 224, 188);
        };
    }

    public static Color boardGrid(String boardSkinId) {
        return switch (boardSkinId == null ? "" : boardSkinId) {
            case "board_dark" -> new Color(92, 98, 110);
            case "board_emerald" -> new Color(60, 132, 104);
            case "board_ocean" -> new Color(72, 112, 152);
            case "board_sakura" -> new Color(212, 152, 176);
            default -> new Color(122, 92, 59);
        };
    }

    // ----------------------------------------------------------------- anh PNG

    /** Nap anh skin tu assets/skins (co cache). Tra ve null neu file khong ton tai. */
    public static BufferedImage image(String itemId) {
        CosmeticItem item = ShopCatalog.byId(itemId);
        if (item == null || !item.hasImage()) {
            return null;
        }
        if (IMAGE_CACHE.containsKey(itemId)) {
            return IMAGE_CACHE.get(itemId);
        }
        BufferedImage image = null;
        try {
            File file = new File("assets/skins/" + item.imageFile());
            if (file.exists()) {
                image = ImageIO.read(file);
            }
        } catch (Exception ignored) {
            image = null;
        }
        IMAGE_CACHE.put(itemId, image); // cache ca truong hop null de khoi doc lai
        return image;
    }

    // ----------------------------------------------------------------- ve quan co tren ban

    public static void paintMark(Graphics2D g2, String skinId, char token, int cellX, int cellY, int cellSize) {
        BufferedImage image = image(skinId);
        if (image != null) {
            int inset = Math.max(4, cellSize / 8);
            int size = cellSize - inset * 2;
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(image, cellX + inset, cellY + inset, size, size, null);
            return;
        }
        if (Character.toUpperCase(token) == 'X') {
            paintVectorX(g2, skinId, cellX, cellY, cellSize);
        } else {
            paintVectorO(g2, skinId, cellX, cellY, cellSize);
        }
    }

    private static void paintVectorX(Graphics2D g2, String skinId, int x, int y, int cellSize) {
        int inset = Math.max(10, cellSize / 5);
        float width = Math.max(3.2f, cellSize / 9f);
        if (isNeon(skinId)) {
            g2.setColor(new Color(0, 229, 255, 70));
            g2.setStroke(new BasicStroke(width + 6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(x + inset, y + inset, x + cellSize - inset, y + cellSize - inset);
            g2.drawLine(x + inset, y + cellSize - inset, x + cellSize - inset, y + inset);
        }
        g2.setColor(xColor(skinId));
        g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(x + inset, y + inset, x + cellSize - inset, y + cellSize - inset);
        g2.drawLine(x + inset, y + cellSize - inset, x + cellSize - inset, y + inset);
    }

    private static void paintVectorO(Graphics2D g2, String skinId, int x, int y, int cellSize) {
        int inset = Math.max(10, cellSize / 5);
        float width = Math.max(3.2f, cellSize / 9f);
        int diameter = cellSize - inset * 2;
        if (isNeon(skinId)) {
            g2.setColor(new Color(255, 64, 180, 70));
            g2.setStroke(new BasicStroke(width + 6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawOval(x + inset, y + inset, diameter, diameter);
        }
        g2.setColor(oColor(skinId));
        g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawOval(x + inset, y + inset, diameter, diameter);
    }

    // ----------------------------------------------------------------- icon xem truoc trong shop

    public static Icon previewIcon(String itemId, int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component component, Graphics graphics, int px, int py) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                CosmeticItem item = ShopCatalog.byId(itemId);
                CosmeticType type = item == null ? CosmeticType.X_SKIN : item.type();
                if (type == CosmeticType.BOARD_SKIN) {
                    g2.setColor(boardFill(itemId));
                    g2.fillRoundRect(px, py, size, size, 8, 8);
                    g2.setColor(boardGrid(itemId));
                    g2.setStroke(new BasicStroke(1.4f));
                    for (int i = 1; i < 3; i++) {
                        int gx = px + i * size / 3;
                        int gy = py + i * size / 3;
                        g2.drawLine(px, gy, px + size, gy);
                        g2.drawLine(gx, py, gx, py + size);
                    }
                    g2.setColor(new Color(0, 0, 0, 60));
                    g2.drawRoundRect(px, py, size - 1, size - 1, 8, 8);
                } else {
                    char token = type == CosmeticType.X_SKIN ? 'X' : 'O';
                    paintMark(g2, itemId, token, px, py, size);
                }
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }
}

package com.dmx.caro.common.shop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Danh muc cua hang dung chung cho ca server va client de hai ben thong nhat
 * id, gia va kieu vat pham. Day la nguon su that duy nhat ve cosmetic.
 */
public final class ShopCatalog {
    public static final String DEFAULT_X_SKIN = "x_classic";
    public static final String DEFAULT_O_SKIN = "o_classic";
    public static final String DEFAULT_BOARD_SKIN = "board_wood";

    private static final List<CosmeticItem> ITEMS = List.of(
            // ----- Skin quan X -----
            new CosmeticItem("x_classic", "X Co dien", CosmeticType.X_SKIN, 0, null),
            new CosmeticItem("x_neon", "X Neon", CosmeticType.X_SKIN, 150, null),
            new CosmeticItem("x_gold", "X Vang kim", CosmeticType.X_SKIN, 400, null),
            new CosmeticItem("x_fire", "X Hoa long", CosmeticType.X_SKIN, 250, "x_fire.png"),
            new CosmeticItem("x_bolt", "X Tia set", CosmeticType.X_SKIN, 250, "x_bolt.png"),
            new CosmeticItem("x_crown", "X Vuong mien", CosmeticType.X_SKIN, 500, "x_crown.png"),
            new CosmeticItem("x_dragon", "X Rong thieng", CosmeticType.X_SKIN, 600, "x_dragon.png"),

            // ----- Skin quan O -----
            new CosmeticItem("o_classic", "O Co dien", CosmeticType.O_SKIN, 0, null),
            new CosmeticItem("o_neon", "O Neon", CosmeticType.O_SKIN, 150, null),
            new CosmeticItem("o_gold", "O Vang kim", CosmeticType.O_SKIN, 400, null),
            new CosmeticItem("o_heart", "O Trai tim", CosmeticType.O_SKIN, 250, "o_heart.png"),
            new CosmeticItem("o_star", "O Ngoi sao", CosmeticType.O_SKIN, 250, "o_star.png"),
            new CosmeticItem("o_snow", "O Bong tuyet", CosmeticType.O_SKIN, 500, "o_snow.png"),
            new CosmeticItem("o_gem", "O Kim cuong", CosmeticType.O_SKIN, 600, "o_gem.png"),

            // ----- Skin ban co -----
            new CosmeticItem("board_wood", "Ban go co dien", CosmeticType.BOARD_SKIN, 0, null),
            new CosmeticItem("board_dark", "Ban bong dem", CosmeticType.BOARD_SKIN, 200, null),
            new CosmeticItem("board_emerald", "Ban ngoc luc bao", CosmeticType.BOARD_SKIN, 200, null),
            new CosmeticItem("board_ocean", "Ban dai duong", CosmeticType.BOARD_SKIN, 200, null),
            new CosmeticItem("board_sakura", "Ban hoa anh dao", CosmeticType.BOARD_SKIN, 350, null));

    private static final Map<String, CosmeticItem> BY_ID = buildIndex();

    private ShopCatalog() {
    }

    private static Map<String, CosmeticItem> buildIndex() {
        Map<String, CosmeticItem> index = new LinkedHashMap<>();
        for (CosmeticItem item : ITEMS) {
            index.put(item.id(), item);
        }
        return index;
    }

    public static List<CosmeticItem> allItems() {
        return ITEMS;
    }

    public static List<CosmeticItem> itemsOfType(CosmeticType type) {
        List<CosmeticItem> result = new ArrayList<>();
        for (CosmeticItem item : ITEMS) {
            if (item.type() == type) {
                result.add(item);
            }
        }
        return result;
    }

    public static CosmeticItem byId(String id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static boolean exists(String id) {
        return id != null && BY_ID.containsKey(id);
    }

    /** CSV cac vat pham mac dinh ma tai khoan moi so huu san. */
    public static String defaultOwnedCsv() {
        StringBuilder builder = new StringBuilder();
        for (CosmeticItem item : ITEMS) {
            if (item.isDefault()) {
                if (builder.length() > 0) {
                    builder.append(',');
                }
                builder.append(item.id());
            }
        }
        return builder.toString();
    }

    /** Skin mac dinh hop le cho mot loai vat pham (dung khi du lieu loi/thieu). */
    public static String defaultFor(CosmeticType type) {
        return switch (type) {
            case X_SKIN -> DEFAULT_X_SKIN;
            case O_SKIN -> DEFAULT_O_SKIN;
            case BOARD_SKIN -> DEFAULT_BOARD_SKIN;
        };
    }

    /** Kiem tra id co dung loai voi slot khong (vd khong cho gan skin O vao slot X). */
    public static boolean isValidForType(String id, CosmeticType type) {
        CosmeticItem item = byId(id);
        return item != null && item.type() == type;
    }
}

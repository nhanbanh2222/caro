package com.dmx.caro.common.model;

import com.dmx.caro.common.protocol.NetworkMessage;
import com.dmx.caro.common.shop.ShopCatalog;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Anh chup ho so nguoi choi gui qua lai giua server va client (bat bien).
 * Cac truong duoc nhung vao mot {@link NetworkMessage} voi tien to "p_".
 */
public final class PlayerProfile {
    private final String username;
    private final String displayName;
    private final int score;
    private final int coins;
    private final int wins;
    private final int losses;
    private final int draws;
    private final List<String> ownedItems;
    private final String xSkin;
    private final String oSkin;
    private final String boardSkin;

    public PlayerProfile(
            String username,
            String displayName,
            int score,
            int coins,
            int wins,
            int losses,
            int draws,
            List<String> ownedItems,
            String xSkin,
            String oSkin,
            String boardSkin) {
        this.username = username;
        this.displayName = displayName;
        this.score = score;
        this.coins = coins;
        this.wins = wins;
        this.losses = losses;
        this.draws = draws;
        this.ownedItems = ownedItems == null ? List.of() : List.copyOf(ownedItems);
        this.xSkin = orDefault(xSkin, ShopCatalog.DEFAULT_X_SKIN);
        this.oSkin = orDefault(oSkin, ShopCatalog.DEFAULT_O_SKIN);
        this.boardSkin = orDefault(boardSkin, ShopCatalog.DEFAULT_BOARD_SKIN);
    }

    public void writeTo(NetworkMessage.Builder builder) {
        builder.field("p_username", username)
                .field("p_displayName", displayName)
                .field("p_score", score)
                .field("p_coins", coins)
                .field("p_wins", wins)
                .field("p_losses", losses)
                .field("p_draws", draws)
                .field("p_owned", String.join(",", ownedItems))
                .field("p_xSkin", xSkin)
                .field("p_oSkin", oSkin)
                .field("p_boardSkin", boardSkin);
    }

    public static PlayerProfile fromMessage(NetworkMessage message) {
        return new PlayerProfile(
                message.optional("p_username", ""),
                message.optional("p_displayName", ""),
                message.optionalInt("p_score", 1000),
                message.optionalInt("p_coins", 0),
                message.optionalInt("p_wins", 0),
                message.optionalInt("p_losses", 0),
                message.optionalInt("p_draws", 0),
                parseCsv(message.optional("p_owned", "")),
                message.optional("p_xSkin", ShopCatalog.DEFAULT_X_SKIN),
                message.optional("p_oSkin", ShopCatalog.DEFAULT_O_SKIN),
                message.optional("p_boardSkin", ShopCatalog.DEFAULT_BOARD_SKIN));
    }

    private static List<String> parseCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String token : Arrays.asList(csv.split(","))) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public boolean owns(String itemId) {
        return ownedItems.contains(itemId);
    }

    public int gamesPlayed() {
        return wins + losses + draws;
    }

    public String username() {
        return username;
    }

    public String displayName() {
        return displayName;
    }

    public int score() {
        return score;
    }

    public int coins() {
        return coins;
    }

    public int wins() {
        return wins;
    }

    public int losses() {
        return losses;
    }

    public int draws() {
        return draws;
    }

    public List<String> ownedItems() {
        return ownedItems;
    }

    public String xSkin() {
        return xSkin;
    }

    public String oSkin() {
        return oSkin;
    }

    public String boardSkin() {
        return boardSkin;
    }
}

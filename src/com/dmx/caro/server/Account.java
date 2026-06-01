package com.dmx.caro.server;

import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.shop.CosmeticType;
import com.dmx.caro.common.shop.ShopCatalog;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tai khoan luu tren server. Tat ca thao tac doc/ghi deu thuc hien khi giu khoa
 * cua {@link AccountRepository}, vi vay lop nay khong tu dong bo hoa.
 */
final class Account {
    private final String username;
    private String displayName;
    private String salt;
    private String passwordHash;
    private int score;
    private int coins;
    private int wins;
    private int losses;
    private int draws;
    private final Set<String> owned;
    private String xSkin;
    private String oSkin;
    private String boardSkin;
    private final String createdAt;

    Account(
            String username,
            String displayName,
            String salt,
            String passwordHash,
            int score,
            int coins,
            int wins,
            int losses,
            int draws,
            Set<String> owned,
            String xSkin,
            String oSkin,
            String boardSkin,
            String createdAt) {
        this.username = username;
        this.displayName = displayName;
        this.salt = salt;
        this.passwordHash = passwordHash;
        this.score = score;
        this.coins = coins;
        this.wins = wins;
        this.losses = losses;
        this.draws = draws;
        this.owned = new LinkedHashSet<>(owned);
        this.xSkin = xSkin;
        this.oSkin = oSkin;
        this.boardSkin = boardSkin;
        this.createdAt = createdAt;
    }

    PlayerProfile toProfile() {
        return new PlayerProfile(
                username,
                displayName,
                score,
                coins,
                wins,
                losses,
                draws,
                new ArrayList<>(owned),
                xSkin,
                oSkin,
                boardSkin);
    }

    String equippedFor(CosmeticType type) {
        return switch (type) {
            case X_SKIN -> xSkin;
            case O_SKIN -> oSkin;
            case BOARD_SKIN -> boardSkin;
        };
    }

    void equip(CosmeticType type, String itemId) {
        switch (type) {
            case X_SKIN -> xSkin = itemId;
            case O_SKIN -> oSkin = itemId;
            case BOARD_SKIN -> boardSkin = itemId;
        }
    }

    /** Sua chua skin dang gan neu khong con hop le, tra ve true neu co thay doi. */
    boolean repairEquips() {
        boolean changed = false;
        if (!ShopCatalog.isValidForType(xSkin, CosmeticType.X_SKIN) || !owned.contains(xSkin)) {
            xSkin = ShopCatalog.DEFAULT_X_SKIN;
            changed = true;
        }
        if (!ShopCatalog.isValidForType(oSkin, CosmeticType.O_SKIN) || !owned.contains(oSkin)) {
            oSkin = ShopCatalog.DEFAULT_O_SKIN;
            changed = true;
        }
        if (!ShopCatalog.isValidForType(boardSkin, CosmeticType.BOARD_SKIN) || !owned.contains(boardSkin)) {
            boardSkin = ShopCatalog.DEFAULT_BOARD_SKIN;
            changed = true;
        }
        return changed;
    }

    String username() {
        return username;
    }

    String displayName() {
        return displayName;
    }

    String salt() {
        return salt;
    }

    String passwordHash() {
        return passwordHash;
    }

    int score() {
        return score;
    }

    void setScore(int score) {
        this.score = Math.max(0, score);
    }

    /** Gan tron thong so sau khi tinh ket qua tran dau. */
    void apply(int score, int coins, int wins, int losses, int draws) {
        this.score = Math.max(0, score);
        this.coins = Math.max(0, coins);
        this.wins = wins;
        this.losses = losses;
        this.draws = draws;
    }

    int coins() {
        return coins;
    }

    void addCoins(int delta) {
        this.coins = Math.max(0, this.coins + delta);
    }

    int wins() {
        return wins;
    }

    int losses() {
        return losses;
    }

    int draws() {
        return draws;
    }

    void recordWin() {
        wins++;
    }

    void recordLoss() {
        losses++;
    }

    void recordDraw() {
        draws++;
    }

    Set<String> owned() {
        return owned;
    }

    boolean owns(String itemId) {
        return owned.contains(itemId);
    }

    void grant(String itemId) {
        owned.add(itemId);
    }

    String xSkin() {
        return xSkin;
    }

    String oSkin() {
        return oSkin;
    }

    String boardSkin() {
        return boardSkin;
    }

    String createdAt() {
        return createdAt;
    }
}

package com.dmx.caro.server;

import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.shop.CosmeticType;

/**
 * Tru tuong hoa noi luu tru tai khoan. Hien co hai cai dat:
 * {@link AccountRepository} (XML) va {@link SqlAccountStore} (SQL Server).
 * Diem khoi diem cua moi nguoi choi la {@value #START_SCORE}.
 */
public interface AccountStore {
    int START_SCORE = 1000;
    int START_COINS = 300;
    int WIN_COINS = 60;
    int LOSS_COINS = 20;
    int DRAW_COINS = 35;
    int ELO_K = 32;
    int LEADERBOARD_LIMIT = 20;

    /** Ket qua chung cho dang ky / dang nhap / mua / trang bi. */
    record Outcome(boolean ok, String message, PlayerProfile profile) {
        public static Outcome fail(String message) {
            return new Outcome(false, message, null);
        }

        public static Outcome success(String message, PlayerProfile profile) {
            return new Outcome(true, message, profile);
        }
    }

    record LeaderboardData(String rows, int myRank) {
    }

    Outcome register(String username, String password, String displayName);

    Outcome authenticate(String username, String password);

    PlayerProfile profileOf(String username);

    String displayNameOf(String username);

    int scoreOf(String username);

    String equippedSkin(String username, CosmeticType type);

    Outcome buy(String username, String itemId);

    Outcome equip(String username, CosmeticType type, String itemId);

    void applyMatchResult(String usernameX, String usernameO, PlayerSymbol winner);

    LeaderboardData leaderboard(String meUsername);
}

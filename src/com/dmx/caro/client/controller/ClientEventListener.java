package com.dmx.caro.client.controller;

import com.dmx.caro.client.model.ChatLine;
import com.dmx.caro.client.model.LeaderboardEntry;
import com.dmx.caro.common.model.GameSnapshot;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import java.util.List;

public interface ClientEventListener {
    /** Bat tay bao mat hoan tat; chua dang nhap. */
    void onConnected(int boardSize, int winLength, int maxChatLength);

    /** Ket qua dang ky hoac dang nhap. {@code profile} khac null khi thanh cong. */
    void onAuthResult(boolean accepted, String message, PlayerProfile profile, boolean wasRegister);

    /** Ho so cap nhat (sau tran dau, mua hang, trang bi...). */
    void onProfileUpdate(PlayerProfile profile);

    void onLeaderboard(List<LeaderboardEntry> entries, int myRank);

    void onShopResult(boolean accepted, String message, PlayerProfile profile);

    void onEquipResult(boolean accepted, String message, PlayerProfile profile);

    void onRematchQueued(String message);

    void onMatchFound(
            String opponent,
            int opponentScore,
            String sessionId,
            PlayerSymbol mySymbol,
            int boardSize,
            int winLength,
            String xSkin,
            String oSkin);

    void onGameSnapshot(GameSnapshot snapshot, String statusMessage);

    void onChat(ChatLine line);

    void onError(String message);

    void onDisconnected(String message);
}

package com.dmx.caro.common.protocol;

import com.dmx.caro.common.config.AppConfig;
import com.dmx.caro.common.model.BoardStateCodec;
import com.dmx.caro.common.model.GameSnapshot;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.shop.CosmeticType;

public final class Messages {
    private Messages() {
    }

    public static NetworkMessage hello(String version) {
        return NetworkMessage.type(MessageType.HELLO)
                .field("version", version)
                .build();
    }

    public static NetworkMessage serverHello(String serverName, String publicKey, AppConfig config) {
        return NetworkMessage.type(MessageType.SERVER_HELLO)
                .field("serverName", serverName)
                .field("publicKey", publicKey)
                .field("boardSize", config.boardSize())
                .field("winLength", config.winLength())
                .field("heartbeatSeconds", config.heartbeatSeconds())
                .field("maxChatLength", config.maxChatLength())
                .build();
    }

    public static NetworkMessage keyExchange(String encryptedBundle) {
        return NetworkMessage.type(MessageType.KEY_EXCHANGE)
                .field("bundle", encryptedBundle)
                .build();
    }

    public static NetworkMessage keyAck(String message) {
        return NetworkMessage.type(MessageType.KEY_ACK)
                .field("message", message)
                .build();
    }

    public static NetworkMessage register(String username, String password, String displayName) {
        return NetworkMessage.type(MessageType.REGISTER)
                .field("username", username)
                .field("password", password)
                .field("displayName", displayName)
                .build();
    }

    public static NetworkMessage registerResult(boolean accepted, String message, PlayerProfile profile) {
        return authResult(MessageType.REGISTER_RESULT, accepted, message, profile);
    }

    public static NetworkMessage login(String username, String password) {
        return NetworkMessage.type(MessageType.LOGIN)
                .field("username", username)
                .field("password", password)
                .build();
    }

    public static NetworkMessage loginResult(boolean accepted, String message, PlayerProfile profile) {
        return authResult(MessageType.LOGIN_RESULT, accepted, message, profile);
    }

    private static NetworkMessage authResult(MessageType type, boolean accepted, String message, PlayerProfile profile) {
        NetworkMessage.Builder builder = NetworkMessage.type(type)
                .field("accepted", accepted)
                .field("message", message);
        if (profile != null) {
            profile.writeTo(builder);
        }
        return builder.build();
    }

    public static NetworkMessage profileUpdate(PlayerProfile profile) {
        NetworkMessage.Builder builder = NetworkMessage.type(MessageType.PROFILE_UPDATE);
        profile.writeTo(builder);
        return builder.build();
    }

    public static NetworkMessage findMatch() {
        return NetworkMessage.type(MessageType.FIND_MATCH).build();
    }

    public static NetworkMessage leaderboardRequest() {
        return NetworkMessage.type(MessageType.LEADERBOARD).build();
    }

    /**
     * {@code rows} la danh sach dong, moi dong "rank|displayName|score|wins|losses",
     * cac dong cach nhau bang ';'.
     */
    public static NetworkMessage leaderboardResult(String rows, int myRank) {
        return NetworkMessage.type(MessageType.LEADERBOARD_RESULT)
                .field("rows", rows)
                .field("myRank", myRank)
                .build();
    }

    public static NetworkMessage shopBuy(String itemId) {
        return NetworkMessage.type(MessageType.SHOP_BUY)
                .field("itemId", itemId)
                .build();
    }

    public static NetworkMessage shopBuyResult(boolean accepted, String message, PlayerProfile profile) {
        return authResult(MessageType.SHOP_BUY_RESULT, accepted, message, profile);
    }

    public static NetworkMessage equip(CosmeticType slot, String itemId) {
        return NetworkMessage.type(MessageType.EQUIP)
                .field("slot", slot.name())
                .field("itemId", itemId)
                .build();
    }

    public static NetworkMessage equipResult(boolean accepted, String message, PlayerProfile profile) {
        return authResult(MessageType.EQUIP_RESULT, accepted, message, profile);
    }

    public static NetworkMessage rematch() {
        return NetworkMessage.type(MessageType.REMATCH).build();
    }

    public static NetworkMessage rematchResult(boolean accepted, String message) {
        return NetworkMessage.type(MessageType.REMATCH_RESULT)
                .field("accepted", accepted)
                .field("message", message)
                .build();
    }

    public static NetworkMessage matchFound(
            String sessionId,
            PlayerSymbol playerSymbol,
            String opponent,
            int opponentScore,
            int boardSize,
            int winLength,
            String xSkin,
            String oSkin) {
        return NetworkMessage.type(MessageType.MATCH_FOUND)
                .field("sessionId", sessionId)
                .field("symbol", playerSymbol.wireValue())
                .field("opponent", opponent)
                .field("opponentScore", opponentScore)
                .field("boardSize", boardSize)
                .field("winLength", winLength)
                .field("xSkin", xSkin)
                .field("oSkin", oSkin)
                .build();
    }

    public static NetworkMessage move(String sessionId, int row, int col, int moveNumber) {
        return NetworkMessage.type(MessageType.MOVE)
                .field("sessionId", sessionId)
                .field("row", row)
                .field("col", col)
                .field("moveNumber", moveNumber)
                .build();
    }

    public static NetworkMessage chat(String sessionId, String from, String text, String sentAt) {
        return NetworkMessage.type(MessageType.CHAT)
                .field("sessionId", sessionId)
                .field("from", from)
                .field("text", text)
                .field("sentAt", sentAt)
                .build();
    }

    public static NetworkMessage heartbeat(long timestamp) {
        return NetworkMessage.type(MessageType.HEARTBEAT)
                .field("timestamp", timestamp)
                .build();
    }

    public static NetworkMessage gameState(
            GameSnapshot snapshot,
            String nextTurnPlayer,
            String winnerPlayer,
            String statusMessage) {
        NetworkMessage.Builder builder = NetworkMessage.type(MessageType.GAME_STATE)
                .field("sessionId", snapshot.sessionId())
                .field("boardSize", snapshot.boardSize())
                .field("board", snapshot.boardState())
                .field("status", snapshot.status().name())
                .field("moveCount", snapshot.moveCount())
                .field("reason", snapshot.reason())
                .field("winningLine", BoardStateCodec.encodePositions(snapshot.winningLine()))
                .field("statusMessage", statusMessage)
                .field("nextTurnPlayer", nextTurnPlayer)
                .field("winnerPlayer", winnerPlayer);

        if (snapshot.nextTurnSymbol() != null) {
            builder.field("nextTurnSymbol", snapshot.nextTurnSymbol().wireValue());
        }
        if (snapshot.winnerSymbol() != null) {
            builder.field("winnerSymbol", snapshot.winnerSymbol().wireValue());
        }
        if (snapshot.lastMove() != null) {
            builder.field("lastRow", snapshot.lastMove().row());
            builder.field("lastCol", snapshot.lastMove().col());
        }
        return builder.build();
    }

    public static NetworkMessage gameOver(GameSnapshot snapshot, String winnerPlayer, String reason) {
        return NetworkMessage.type(MessageType.GAME_OVER)
                .field("sessionId", snapshot.sessionId())
                .field("boardSize", snapshot.boardSize())
                .field("board", snapshot.boardState())
                .field("status", snapshot.status().name())
                .field("moveCount", snapshot.moveCount())
                .field("reason", reason)
                .field("winningLine", BoardStateCodec.encodePositions(snapshot.winningLine()))
                .field("winnerSymbol", snapshot.winnerSymbol() == null ? "" : snapshot.winnerSymbol().wireValue())
                .field("winnerPlayer", winnerPlayer)
                .field("lastRow", snapshot.lastMove() == null ? -1 : snapshot.lastMove().row())
                .field("lastCol", snapshot.lastMove() == null ? -1 : snapshot.lastMove().col())
                .build();
    }

    public static NetworkMessage error(String code, String message) {
        return NetworkMessage.type(MessageType.ERROR)
                .field("code", code)
                .field("message", message)
                .build();
    }
}

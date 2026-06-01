package com.dmx.caro.server;

import com.dmx.caro.common.config.AppConfig;
import com.dmx.caro.common.crypto.CryptoEngine;
import com.dmx.caro.common.crypto.SessionKeys;
import com.dmx.caro.common.model.GameSnapshot;
import com.dmx.caro.common.model.GameStatus;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.net.SecureChannel;
import com.dmx.caro.common.protocol.MessageType;
import com.dmx.caro.common.protocol.Messages;
import com.dmx.caro.common.protocol.NetworkMessage;
import com.dmx.caro.common.protocol.ProtocolException;
import com.dmx.caro.common.shop.CosmeticType;
import java.io.IOException;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ClientHandler implements Runnable {
    private final Socket socket;
    private final GameServer server;
    private final AppConfig config;
    private final KeyPair serverKeyPair;
    private final SecureChannel channel;
    private final AtomicBoolean closed;

    private volatile String username;
    private volatile String displayName;
    private volatile GameRoom room;
    private volatile long lastHeartbeatAt;
    private volatile boolean loggedIn;
    private volatile boolean encryptionReady;

    public ClientHandler(Socket socket, GameServer server, AppConfig config, KeyPair serverKeyPair) throws IOException {
        this.socket = socket;
        this.server = server;
        this.config = config;
        this.serverKeyPair = serverKeyPair;
        this.channel = new SecureChannel(socket);
        this.closed = new AtomicBoolean(false);
        this.lastHeartbeatAt = System.currentTimeMillis();
    }

    @Override
    public void run() {
        try {
            performHandshake();
            authenticate();

            while (!closed.get()) {
                NetworkMessage message = channel.readMessage();
                handleMessage(message);
            }
        } catch (IOException | GeneralSecurityException | ProtocolException exception) {
            if (!closed.get()) {
                System.err.println("Connection closed for " + safeUsername() + ": " + exception.getMessage());
            }
        } finally {
            cleanup();
        }
    }

    public boolean isReadyForMatch() {
        return loggedIn && room == null && !closed.get();
    }

    public void attachRoom(GameRoom room) {
        this.room = room;
    }

    public void onMatchFound() {
        GameRoom activeRoom = room;
        if (activeRoom == null) {
            return;
        }

        try {
            AccountStore accounts = server.accounts();
            PlayerSymbol symbol = activeRoom.symbolOf(this);
            ClientHandler opponent = activeRoom.opponentOf(this);
            String opponentUser = opponent == null ? "" : opponent.username();
            String xSkin = accounts.equippedSkin(activeRoom.playerName(PlayerSymbol.X), CosmeticType.X_SKIN);
            String oSkin = accounts.equippedSkin(activeRoom.playerName(PlayerSymbol.O), CosmeticType.O_SKIN);
            sendSecure(Messages.matchFound(
                    activeRoom.sessionId(),
                    symbol,
                    accounts.displayNameOf(opponentUser),
                    accounts.scoreOf(opponentUser),
                    activeRoom.boardSize(),
                    activeRoom.winLength(),
                    xSkin,
                    oSkin));
        } catch (Exception exception) {
            closeSilently();
        }
    }

    public void broadcastInitialSnapshot() {
        GameRoom activeRoom = room;
        if (activeRoom == null) {
            return;
        }
        try {
            broadcastSnapshot(activeRoom.snapshot("Match started."));
        } catch (Exception exception) {
            closeSilently();
        }
    }

    /** Day ho so moi nhat ve client (best-effort, bo qua loi gui). */
    public void pushProfileSafe(PlayerProfile profile) {
        if (profile == null || closed.get()) {
            return;
        }
        try {
            sendSecure(Messages.profileUpdate(profile));
        } catch (Exception ignored) {
            // Doi thu co the da ngat ket noi; bo qua.
        }
    }

    public String username() {
        return username;
    }

    private void performHandshake() throws IOException, ProtocolException, GeneralSecurityException {
        NetworkMessage hello = channel.readMessage();
        ensureType(hello, MessageType.HELLO);

        channel.sendPlain(Messages.serverHello(
                "Caro Online Server",
                CryptoEngine.encodePublicKey(serverKeyPair.getPublic()),
                config));

        NetworkMessage keyExchange = channel.readMessage();
        ensureType(keyExchange, MessageType.KEY_EXCHANGE);
        SessionKeys sessionKeys = CryptoEngine.decryptSessionKeys(
                keyExchange.required("bundle"),
                serverKeyPair.getPrivate());
        channel.setSessionKeys(sessionKeys);
        encryptionReady = true;
        sendSecure(Messages.keyAck("Secure channel established."));
    }

    /** Lap lai cho toi khi dang ky hoac dang nhap thanh cong (hoac client ngat ket noi). */
    private void authenticate() throws IOException, ProtocolException, GeneralSecurityException {
        while (!closed.get()) {
            NetworkMessage message = channel.readMessage();
            switch (message.type()) {
                case REGISTER -> {
                    if (tryRegister(message)) {
                        return;
                    }
                }
                case LOGIN -> {
                    if (tryLogin(message)) {
                        return;
                    }
                }
                case HEARTBEAT -> handleHeartbeat(message);
                default -> sendSecure(Messages.error("AUTH_REQUIRED", "Vui long dang ky hoac dang nhap truoc."));
            }
        }
    }

    private boolean tryRegister(NetworkMessage message) throws IOException, GeneralSecurityException {
        AccountStore.Outcome outcome = server.accounts().register(
                message.optional("username", ""),
                message.optional("password", ""),
                message.optional("displayName", ""));
        if (!outcome.ok()) {
            sendSecure(Messages.registerResult(false, outcome.message(), null));
            return false;
        }
        if (!claimSession(outcome.profile())) {
            sendSecure(Messages.registerResult(false, "Tai khoan dang duoc dang nhap o noi khac.", null));
            return false;
        }
        sendSecure(Messages.registerResult(true, outcome.message(), outcome.profile()));
        return true;
    }

    private boolean tryLogin(NetworkMessage message) throws IOException, GeneralSecurityException {
        AccountStore.Outcome outcome = server.accounts().authenticate(
                message.optional("username", ""),
                message.optional("password", ""));
        if (!outcome.ok()) {
            sendSecure(Messages.loginResult(false, outcome.message(), null));
            return false;
        }
        if (!claimSession(outcome.profile())) {
            sendSecure(Messages.loginResult(false, "Tai khoan dang duoc dang nhap o noi khac.", null));
            return false;
        }
        sendSecure(Messages.loginResult(true, outcome.message(), outcome.profile()));
        return true;
    }

    /** Khoa phien (mot tai khoan chi dang nhap mot noi) va luu thong tin nguoi choi. */
    private boolean claimSession(PlayerProfile profile) {
        if (!server.registerUsername(profile.username())) {
            return false;
        }
        this.username = profile.username();
        this.displayName = profile.displayName();
        this.loggedIn = true;
        return true;
    }

    private void handleMessage(NetworkMessage message) throws IOException, GeneralSecurityException {
        switch (message.type()) {
            case FIND_MATCH -> handleFindMatch();
            case LEADERBOARD -> handleLeaderboard();
            case SHOP_BUY -> handleShopBuy(message);
            case EQUIP -> handleEquip(message);
            case MOVE -> handleMove(message);
            case CHAT -> handleChat(message);
            case HEARTBEAT -> handleHeartbeat(message);
            case REMATCH -> handleRematch();
            default -> sendSecure(Messages.error("UNSUPPORTED", "Unsupported message type: " + message.type()));
        }
    }

    private void handleFindMatch() throws IOException, GeneralSecurityException {
        if (!loggedIn) {
            sendSecure(Messages.error("AUTH_REQUIRED", "Ban chua dang nhap."));
            return;
        }
        GameRoom activeRoom = room;
        if (activeRoom != null && !activeRoom.isFinished()) {
            sendSecure(Messages.error("IN_GAME", "Ban dang trong mot van dau."));
            return;
        }
        room = null;
        server.enqueueForMatchmaking(this);
    }

    private void handleLeaderboard() throws IOException, GeneralSecurityException {
        AccountStore.LeaderboardData data = server.accounts().leaderboard(username);
        sendSecure(Messages.leaderboardResult(data.rows(), data.myRank()));
    }

    private void handleShopBuy(NetworkMessage message) throws IOException, GeneralSecurityException {
        AccountStore.Outcome outcome = server.accounts().buy(username, message.optional("itemId", ""));
        sendSecure(Messages.shopBuyResult(outcome.ok(), outcome.message(), outcome.profile()));
    }

    private void handleEquip(NetworkMessage message) throws IOException, GeneralSecurityException {
        CosmeticType slot = CosmeticType.fromWireValue(message.optional("slot", ""));
        AccountStore.Outcome outcome = server.accounts().equip(username, slot, message.optional("itemId", ""));
        sendSecure(Messages.equipResult(outcome.ok(), outcome.message(), outcome.profile()));
    }

    private void handleMove(NetworkMessage message) throws IOException, GeneralSecurityException {
        GameRoom activeRoom = room;
        if (activeRoom == null) {
            sendSecure(Messages.error("NO_SESSION", "Ban hien chua o trong van choi nao."));
            return;
        }
        if (!activeRoom.sessionId().equals(message.required("sessionId"))) {
            sendSecure(Messages.error("BAD_SESSION", "Nuoc di thuoc ve mot phien khong hop le."));
            return;
        }

        int row = message.requiredInt("row");
        int col = message.requiredInt("col");
        MoveResult result = activeRoom.playMove(this, row, col);
        if (!result.accepted()) {
            sendSecure(Messages.error("INVALID_MOVE", result.message()));
            return;
        }

        GameSnapshot snapshot = result.snapshot();
        broadcastSnapshot(snapshot);
        if (snapshot.status() != GameStatus.IN_PROGRESS) {
            broadcastGameOver(snapshot);
            server.onRoomFinished(activeRoom);
        }
    }

    private void handleChat(NetworkMessage message) throws IOException, GeneralSecurityException {
        GameRoom activeRoom = room;
        if (activeRoom == null) {
            sendSecure(Messages.error("NO_SESSION", "Tro chuyen chi kha dung khi dang trong tran."));
            return;
        }

        String text = message.optional("text", "").trim();
        if (text.isBlank()) {
            return;
        }
        if (text.length() > config.maxChatLength()) {
            sendSecure(Messages.error("CHAT_TOO_LONG", "Tin nhan vuot qua do dai cho phep."));
            return;
        }

        String sentAt = Instant.now().toString();
        NetworkMessage chat = Messages.chat(activeRoom.sessionId(), displayName, text, sentAt);
        sendSecure(chat);
        ClientHandler opponent = activeRoom.opponentOf(this);
        if (opponent != null) {
            opponent.sendSecure(chat);
        }
    }

    private void handleHeartbeat(NetworkMessage message) throws IOException, GeneralSecurityException {
        lastHeartbeatAt = System.currentTimeMillis();
        sendSecure(Messages.heartbeat(message.optionalLong("timestamp", lastHeartbeatAt)));
    }

    private void handleRematch() throws IOException, GeneralSecurityException {
        GameRoom activeRoom = room;
        if (!loggedIn) {
            sendSecure(Messages.rematchResult(false, "Ban chua dang nhap."));
            return;
        }
        if (activeRoom != null && !activeRoom.isFinished()) {
            sendSecure(Messages.rematchResult(false, "Ban chi co the ghep tran lai sau khi van dau ket thuc."));
            return;
        }

        room = null;
        sendSecure(Messages.rematchResult(true, "Da dua ban vao hang cho ghep tran lai."));
        server.enqueueForMatchmaking(this);
    }

    private void broadcastSnapshot(GameSnapshot snapshot) throws IOException, GeneralSecurityException {
        GameRoom activeRoom = room;
        if (activeRoom == null) {
            return;
        }
        String nextTurnPlayer = snapshot.nextTurnSymbol() == null ? "" : activeRoom.playerName(snapshot.nextTurnSymbol());
        String winnerPlayer = snapshot.winnerSymbol() == null ? "" : activeRoom.playerName(snapshot.winnerSymbol());
        String statusMessage = buildStatusMessage(snapshot, nextTurnPlayer, winnerPlayer);
        NetworkMessage update = Messages.gameState(snapshot, nextTurnPlayer, winnerPlayer, statusMessage);
        sendSecure(update);

        ClientHandler opponent = activeRoom.opponentOf(this);
        if (opponent != null) {
            opponent.sendSecure(update);
        }
    }

    private void broadcastGameOver(GameSnapshot snapshot) throws IOException, GeneralSecurityException {
        GameRoom activeRoom = room;
        if (activeRoom == null) {
            return;
        }
        String winnerPlayer = snapshot.winnerSymbol() == null ? "" : activeRoom.playerName(snapshot.winnerSymbol());
        String reason = switch (snapshot.status()) {
            case WON -> winnerPlayer + " chien thang.";
            case DRAW -> "Van co ket thuc voi ket qua hoa.";
            case DISCONNECTED -> "Mot nguoi choi da ngat ket noi.";
            default -> snapshot.reason();
        };
        NetworkMessage gameOver = Messages.gameOver(snapshot, winnerPlayer, reason);
        sendSecure(gameOver);
        ClientHandler opponent = activeRoom.opponentOf(this);
        if (opponent != null) {
            opponent.sendSecure(gameOver);
        }
    }

    private String buildStatusMessage(GameSnapshot snapshot, String nextTurnPlayer, String winnerPlayer) {
        return switch (snapshot.status()) {
            case IN_PROGRESS -> "Luot: " + nextTurnPlayer;
            case WON -> "Nguoi thang: " + winnerPlayer;
            case DRAW -> "Van co hoa.";
            case DISCONNECTED -> "Doi thu da ngat ket noi.";
            case WAITING -> "Dang cho nguoi choi.";
        };
    }

    public void sendSecure(NetworkMessage message) throws IOException, GeneralSecurityException {
        channel.sendSecure(message);
    }

    private void ensureType(NetworkMessage message, MessageType expected) throws ProtocolException {
        if (message.type() != expected) {
            throw new ProtocolException("Expected " + expected + " but received " + message.type());
        }
    }

    private void cleanup() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }

        server.removeFromMatchmaking(this);
        server.unregisterUsername(username);

        GameRoom activeRoom = room;
        if (activeRoom != null) {
            ClientHandler opponent = activeRoom.opponentOf(this);
            GameSnapshot snapshot = activeRoom.disconnect(this);
            try {
                if (opponent != null && !opponent.closed.get()) {
                    opponent.sendSecure(Messages.gameState(
                            snapshot,
                            "",
                            snapshot.winnerSymbol() == null ? "" : activeRoom.playerName(snapshot.winnerSymbol()),
                            "Doi thu da ngat ket noi."));
                    opponent.sendSecure(Messages.gameOver(snapshot,
                            snapshot.winnerSymbol() == null ? "" : activeRoom.playerName(snapshot.winnerSymbol()),
                            "Doi thu da ngat ket noi."));
                }
            } catch (Exception ignored) {
                // Best effort cleanup.
            } finally {
                server.onRoomFinished(activeRoom);
            }
        }

        closeSilently();
    }

    private void closeSilently() {
        closed.set(true);
        try {
            socket.close();
        } catch (IOException ignored) {
            // Ignore close errors during shutdown.
        }
    }

    private String safeUsername() {
        return username == null ? socket.getRemoteSocketAddress().toString() : username;
    }
}

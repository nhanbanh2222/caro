package com.dmx.caro.client.net;

import com.dmx.caro.client.controller.ClientEventListener;
import com.dmx.caro.client.model.ChatLine;
import com.dmx.caro.client.model.LeaderboardEntry;
import com.dmx.caro.common.config.AppConfig;
import com.dmx.caro.common.crypto.CryptoEngine;
import com.dmx.caro.common.crypto.SessionKeys;
import com.dmx.caro.common.model.GameSnapshot;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.net.SecureChannel;
import com.dmx.caro.common.protocol.MessageType;
import com.dmx.caro.common.protocol.Messages;
import com.dmx.caro.common.protocol.NetworkMessage;
import com.dmx.caro.common.protocol.ProtocolException;
import com.dmx.caro.common.shop.CosmeticType;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ClientConnection implements AutoCloseable {
    private final AppConfig config;
    private final ClientEventListener listener;
    private final ExecutorService readerExecutor;
    private final ScheduledExecutorService heartbeatExecutor;
    private final AtomicBoolean closed;

    private Socket socket;
    private SecureChannel channel;
    private volatile int boardSize;
    private volatile int winLength;
    private volatile int heartbeatSeconds;
    private volatile int maxChatLength;

    public ClientConnection(AppConfig config, ClientEventListener listener) {
        this.config = Objects.requireNonNull(config);
        this.listener = Objects.requireNonNull(listener);
        this.readerExecutor = Executors.newSingleThreadExecutor();
        this.heartbeatExecutor = Executors.newSingleThreadScheduledExecutor();
        this.closed = new AtomicBoolean(false);
    }

    /** Bat tay bao mat (RSA + AES/HMAC) roi mo vong doc va heartbeat. Chua dang nhap. */
    public void connect(String host, int port)
            throws IOException, GeneralSecurityException, ProtocolException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), config.connectTimeoutMillis());
        socket.setSoTimeout(config.readTimeoutMillis());
        channel = new SecureChannel(socket);

        channel.sendPlain(Messages.hello("1.0"));
        NetworkMessage serverHello = channel.readMessage();
        ensureType(serverHello, MessageType.SERVER_HELLO);

        boardSize = serverHello.requiredInt("boardSize");
        winLength = serverHello.requiredInt("winLength");
        heartbeatSeconds = serverHello.requiredInt("heartbeatSeconds");
        maxChatLength = serverHello.requiredInt("maxChatLength");

        PublicKey serverPublicKey = CryptoEngine.decodePublicKey(serverHello.required("publicKey"));
        SessionKeys sessionKeys = CryptoEngine.generateSessionKeys();
        channel.sendPlain(Messages.keyExchange(CryptoEngine.encryptSessionKeys(sessionKeys, serverPublicKey)));
        channel.setSessionKeys(sessionKeys);

        NetworkMessage keyAck = channel.readMessage();
        ensureType(keyAck, MessageType.KEY_ACK);
        listener.onConnected(boardSize, winLength, maxChatLength);

        startReaderLoop();
        startHeartbeatLoop();
    }

    public int maxChatLength() {
        return maxChatLength;
    }

    public void register(String username, String password, String displayName)
            throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.register(username, password, displayName));
    }

    public void login(String username, String password) throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.login(username, password));
    }

    public void findMatch() throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.findMatch());
    }

    public void requestLeaderboard() throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.leaderboardRequest());
    }

    public void buyItem(String itemId) throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.shopBuy(itemId));
    }

    public void equipItem(CosmeticType slot, String itemId) throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.equip(slot, itemId));
    }

    public void sendMove(String sessionId, int row, int col, int moveNumber) throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.move(sessionId, row, col, moveNumber));
    }

    public void sendChat(String sessionId, String from, String text) throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.chat(sessionId, from, text, Instant.now().toString()));
    }

    public void requestRematch() throws IOException, GeneralSecurityException {
        channel.sendSecure(Messages.rematch());
    }

    private void startReaderLoop() {
        readerExecutor.submit(() -> {
            try {
                while (!closed.get()) {
                    handleServerMessage(channel.readMessage());
                }
            } catch (Exception exception) {
                if (!closed.get()) {
                    listener.onDisconnected("Mat ket noi: " + exception.getMessage());
                }
            } finally {
                close();
            }
        });
    }

    private void startHeartbeatLoop() {
        heartbeatExecutor.scheduleAtFixedRate(() -> {
            if (closed.get()) {
                return;
            }
            try {
                channel.sendSecure(Messages.heartbeat(System.currentTimeMillis()));
            } catch (Exception exception) {
                listener.onDisconnected("Heartbeat that bai: " + exception.getMessage());
                close();
            }
        }, heartbeatSeconds, heartbeatSeconds, TimeUnit.SECONDS);
    }

    private void handleServerMessage(NetworkMessage message) {
        switch (message.type()) {
            case REGISTER_RESULT -> listener.onAuthResult(
                    message.requiredBoolean("accepted"),
                    message.optional("message", ""),
                    message.requiredBoolean("accepted") ? PlayerProfile.fromMessage(message) : null,
                    true);
            case LOGIN_RESULT -> listener.onAuthResult(
                    message.requiredBoolean("accepted"),
                    message.optional("message", ""),
                    message.requiredBoolean("accepted") ? PlayerProfile.fromMessage(message) : null,
                    false);
            case PROFILE_UPDATE -> listener.onProfileUpdate(PlayerProfile.fromMessage(message));
            case LEADERBOARD_RESULT -> listener.onLeaderboard(
                    parseLeaderboard(message.optional("rows", "")),
                    message.optionalInt("myRank", 0));
            case SHOP_BUY_RESULT -> listener.onShopResult(
                    message.requiredBoolean("accepted"),
                    message.optional("message", ""),
                    message.requiredBoolean("accepted") ? PlayerProfile.fromMessage(message) : null);
            case EQUIP_RESULT -> listener.onEquipResult(
                    message.requiredBoolean("accepted"),
                    message.optional("message", ""),
                    message.requiredBoolean("accepted") ? PlayerProfile.fromMessage(message) : null);
            case MATCH_FOUND -> listener.onMatchFound(
                    message.required("opponent"),
                    message.optionalInt("opponentScore", 1000),
                    message.required("sessionId"),
                    PlayerSymbol.fromWireValue(message.required("symbol")),
                    message.requiredInt("boardSize"),
                    message.requiredInt("winLength"),
                    message.optional("xSkin", ""),
                    message.optional("oSkin", ""));
            case REMATCH_RESULT -> {
                if (message.requiredBoolean("accepted")) {
                    listener.onRematchQueued(message.required("message"));
                } else {
                    listener.onError(message.required("message"));
                }
            }
            case GAME_STATE -> listener.onGameSnapshot(
                    GameSnapshot.fromMessage(message),
                    message.optional("statusMessage", ""));
            case GAME_OVER -> listener.onGameSnapshot(
                    GameSnapshot.fromMessage(message),
                    message.optional("reason", "Game over."));
            case CHAT -> listener.onChat(new ChatLine(
                    message.required("from"),
                    message.required("text"),
                    message.optional("sentAt", "")));
            case ERROR -> listener.onError(message.required("message"));
            case HEARTBEAT -> {
                // Heartbeat ACK, nothing else to do.
            }
            default -> listener.onError("Unexpected message: " + message.type());
        }
    }

    private List<LeaderboardEntry> parseLeaderboard(String rows) {
        List<LeaderboardEntry> entries = new ArrayList<>();
        if (rows == null || rows.isBlank()) {
            return entries;
        }
        for (String row : rows.split(";")) {
            String[] cols = row.split("\\|", -1);
            if (cols.length < 5) {
                continue;
            }
            try {
                entries.add(new LeaderboardEntry(
                        Integer.parseInt(cols[0].trim()),
                        cols[1],
                        Integer.parseInt(cols[2].trim()),
                        Integer.parseInt(cols[3].trim()),
                        Integer.parseInt(cols[4].trim())));
            } catch (NumberFormatException ignored) {
                // Bo qua dong loi.
            }
        }
        return entries;
    }

    private void ensureType(NetworkMessage message, MessageType expected) throws ProtocolException {
        if (message.type() != expected) {
            throw new ProtocolException("Expected " + expected + " but received " + message.type());
        }
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        heartbeatExecutor.shutdownNow();
        readerExecutor.shutdownNow();
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // Ignore close failures during shutdown.
            }
        }
    }
}

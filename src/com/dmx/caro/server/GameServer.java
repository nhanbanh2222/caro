package com.dmx.caro.server;

import com.dmx.caro.common.config.AppConfig;
import com.dmx.caro.common.crypto.CryptoEngine;
import com.dmx.caro.common.model.GameStatus;
import com.dmx.caro.common.model.PlayerSymbol;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.time.Instant;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GameServer implements AutoCloseable {
    private final AppConfig config;
    private final GameHistoryRepository historyRepository;
    private final AccountStore accountRepository;
    private final KeyPair serverKeyPair;
    private final ExecutorService clientExecutor;
    private final Queue<ClientHandler> waitingPlayers;
    private final Set<String> activeUsernames;
    private final Set<GameRoom> activeRooms;
    private final AtomicBoolean running;

    private ServerSocket serverSocket;

    public GameServer(AppConfig config) throws GeneralSecurityException {
        this.config = Objects.requireNonNull(config);
        this.historyRepository = new GameHistoryRepository(config.historyFile());
        this.accountRepository = createAccountStore(config);
        this.serverKeyPair = CryptoEngine.generateRsaKeyPair();
        this.clientExecutor = Executors.newCachedThreadPool();
        this.waitingPlayers = new ConcurrentLinkedQueue<>();
        this.activeUsernames = ConcurrentHashMap.newKeySet();
        this.activeRooms = ConcurrentHashMap.newKeySet();
        this.running = new AtomicBoolean(false);
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            return;
        }

        serverSocket = new ServerSocket(config.serverPort());
        System.out.printf("[%s] Caro server listening on %d%n", Instant.now(), config.serverPort());

        while (running.get()) {
            try {
                Socket socket = serverSocket.accept();
                socket.setSoTimeout(config.readTimeoutMillis());
                ClientHandler handler = new ClientHandler(socket, this, config, serverKeyPair);
                clientExecutor.submit(handler);
            } catch (SocketException exception) {
                if (running.get()) {
                    System.err.println("Server socket error: " + exception.getMessage());
                }
            }
        }
    }

    public AccountStore accounts() {
        return accountRepository;
    }

    /** Chon noi luu tru: SQL Server (uu tien) hoac XML; neu SQL loi thi tu fallback ve XML. */
    private static AccountStore createAccountStore(AppConfig config) {
        if ("sql".equals(config.storageMode())) {
            try {
                AccountStore store = new SqlAccountStore(config.dbUrl(), config.dbUser(), config.dbPassword());
                System.out.println("[storage] Su dung SQL Server: " + config.dbUrl());
                return store;
            } catch (Exception exception) {
                System.err.println("[storage] Khong ket noi duoc SQL Server (" + exception.getMessage()
                        + "). Chuyen sang luu tru XML tai " + config.accountsFile() + ".");
            }
        }
        return new AccountRepository(config.accountsFile());
    }

    public boolean registerUsername(String username) {
        return activeUsernames.add(username.toLowerCase());
    }

    public void unregisterUsername(String username) {
        if (username != null) {
            activeUsernames.remove(username.toLowerCase());
        }
    }

    public void enqueueForMatchmaking(ClientHandler handler) {
        ClientHandler opponent = null;

        synchronized (waitingPlayers) {
            waitingPlayers.remove(handler);

            while ((opponent = waitingPlayers.poll()) != null) {
                if (opponent.isReadyForMatch() && opponent != handler) {
                    break;
                }
                opponent = null;
            }

            if (opponent == null) {
                waitingPlayers.offer(handler);
                return;
            }
        }

        startRoom(opponent, handler);
    }

    public void removeFromMatchmaking(ClientHandler handler) {
        waitingPlayers.remove(handler);
    }

    public void onRoomFinished(GameRoom room) {
        if (room == null) {
            return;
        }
        if (activeRooms.remove(room)) {
            room.playerX().attachRoom(null);
            room.playerO().attachRoom(null);
            applyMatchResult(room);
            try {
                historyRepository.append(room);
            } catch (IOException exception) {
                System.err.println("Unable to persist game history for session " + room.sessionId() + ": " + exception.getMessage());
            }
        }
    }

    /** Cap nhat diem Elo/xu cho hai nguoi choi va day ho so moi ve client. */
    private void applyMatchResult(GameRoom room) {
        PlayerSymbol winner = switch (room.status()) {
            case WON -> room.winnerSymbol();
            case DRAW -> null;
            case DISCONNECTED -> room.winnerSymbol(); // co the null neu van chua thuc su bat dau
            default -> room.winnerSymbol();
        };
        boolean isDraw = room.status() == GameStatus.DRAW;
        // Bo qua neu ngat ket noi nhung khong xac dinh duoc nguoi thang (van chua tinh diem).
        if (!isDraw && winner == null) {
            return;
        }

        String usernameX = room.playerName(PlayerSymbol.X);
        String usernameO = room.playerName(PlayerSymbol.O);
        accountRepository.applyMatchResult(usernameX, usernameO, isDraw ? null : winner);

        room.playerX().pushProfileSafe(accountRepository.profileOf(usernameX));
        room.playerO().pushProfileSafe(accountRepository.profileOf(usernameO));
    }

    public void shutdownRoom(GameRoom room) {
        if (room != null) {
            activeRooms.remove(room);
        }
    }

    private void startRoom(ClientHandler first, ClientHandler second) {
        GameRoom room = new GameRoom(config.boardSize(), config.winLength(), first, second);
        activeRooms.add(room);
        first.attachRoom(room);
        second.attachRoom(room);
        first.onMatchFound();
        second.onMatchFound();
        first.broadcastInitialSnapshot();
    }

    @Override
    public void close() throws IOException {
        running.set(false);
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
        clientExecutor.shutdownNow();
    }

    public static void main(String[] args) {
        try {
            AppConfig config = AppConfig.load(java.nio.file.Path.of("config", "app-config.xml"));
            try (GameServer server = new GameServer(config)) {
                server.start();
            }
        } catch (Exception exception) {
            System.err.println("Fatal server error: " + exception.getMessage());
            exception.printStackTrace(System.err);
        }
    }
}

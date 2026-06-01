package com.dmx.caro.client.controller;

import com.dmx.caro.client.model.ChatLine;
import com.dmx.caro.client.model.ClientGameModel;
import com.dmx.caro.client.model.LeaderboardEntry;
import com.dmx.caro.client.net.ClientConnection;
import com.dmx.caro.client.view.MainWindow;
import com.dmx.caro.common.config.AppConfig;
import com.dmx.caro.common.model.GameSnapshot;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.shop.CosmeticType;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.SwingUtilities;

public final class GameClientController implements ClientEventListener, AutoCloseable {
    private final AppConfig config;
    private final ClientGameModel model;
    private final MainWindow view;
    private final ExecutorService worker;

    private volatile ClientConnection connection;

    public GameClientController(AppConfig config, ClientGameModel model, MainWindow view) {
        this.config = config;
        this.model = model;
        this.view = view;
        this.worker = Executors.newSingleThreadExecutor();
    }

    public void initialize() {
        view.bindLoginAction(this::login);
        view.bindRegisterAction(this::register);
        view.bindFindMatchAction(this::findMatch);
        view.bindLeaderboardRefreshAction(this::refreshLeaderboard);
        view.bindBuyAction(this::buyItem);
        view.bindEquipAction(this::equipItem);
        view.bindMoveAction(this::playMove);
        view.bindSendChatAction(this::sendChat);
        view.bindRematchAction(this::findMatch);
        view.bindBackToLobbyAction(this::backToLobby);
        view.bindLogoutAction(this::logout);
        view.showAccountScreen();
        view.refresh();
    }

    private void logout() {
        ClientConnection active = connection;
        connection = null;
        if (active != null) {
            active.close();
        }
        model.markDisconnected("Đã đăng xuất.");
        view.setBusy(false);
        view.showAccountScreen();
        view.refresh();
    }

    // ----------------------------------------------------------------- xac thuc

    private void login() {
        String username = view.loginUsername();
        String password = view.loginPassword();
        if (username.isBlank() || password.isBlank()) {
            view.showError("Vui lòng nhập tên đăng nhập và mật khẩu.");
            return;
        }
        view.setBusy(true);
        ensureConnectedThen(conn -> conn.login(username, password));
    }

    private void register() {
        String username = view.registerUsername();
        String password = view.registerPassword();
        String confirm = view.registerConfirm();
        String displayName = view.registerDisplayName();
        if (username.isBlank() || password.isBlank()) {
            view.showError("Vui lòng nhập tên đăng nhập và mật khẩu.");
            return;
        }
        if (!password.equals(confirm)) {
            view.showError("Mật khẩu xác nhận không khớp.");
            return;
        }
        view.setBusy(true);
        ensureConnectedThen(conn -> conn.register(username, password, displayName));
    }

    /** Bao dam da bat tay xong roi chay {@code action} (gui goi xac thuc). */
    private void ensureConnectedThen(NetworkAction action) {
        worker.submit(() -> {
            try {
                ClientConnection active = connection;
                if (active == null) {
                    active = new ClientConnection(config, this);
                    active.connect(config.serverHost(), config.serverPort());
                    connection = active;
                }
                action.run(active);
            } catch (Exception exception) {
                runOnEdt(() -> {
                    connection = null;
                    model.markDisconnected("Kết nối thất bại");
                    view.setBusy(false);
                    view.showError("Không thể kết nối máy chủ: " + exception.getMessage());
                    view.showAccountScreen();
                    view.refresh();
                });
            }
        });
    }

    // ----------------------------------------------------------------- sanh, shop, bxh

    private void findMatch() {
        ClientConnection active = connection;
        if (active == null) {
            onError("Bạn chưa kết nối.");
            return;
        }
        view.showWaiting();
        worker.submit(() -> {
            try {
                active.findMatch();
            } catch (Exception exception) {
                onError("Không thể tìm trận: " + exception.getMessage());
            }
        });
    }

    private void refreshLeaderboard() {
        ClientConnection active = connection;
        if (active == null) {
            return;
        }
        worker.submit(() -> {
            try {
                active.requestLeaderboard();
            } catch (Exception exception) {
                onError("Không thể tải bảng xếp hạng: " + exception.getMessage());
            }
        });
    }

    private void buyItem(String itemId) {
        ClientConnection active = connection;
        if (active == null) {
            return;
        }
        worker.submit(() -> {
            try {
                active.buyItem(itemId);
            } catch (Exception exception) {
                onError("Không thể mua vật phẩm: " + exception.getMessage());
            }
        });
    }

    private void equipItem(CosmeticType slot, String itemId) {
        ClientConnection active = connection;
        if (active == null) {
            return;
        }
        worker.submit(() -> {
            try {
                active.equipItem(slot, itemId);
            } catch (Exception exception) {
                onError("Không thể trang bị vật phẩm: " + exception.getMessage());
            }
        });
    }

    private void backToLobby() {
        model.prepareLobby();
        model.markConnected(true, "Đang ở sảnh.");
        view.showLobby();
        view.refresh();
        refreshLeaderboard();
    }

    // ----------------------------------------------------------------- trong tran

    private void playMove(int row, int col) {
        ClientConnection active = connection;
        if (active == null) {
            return;
        }
        worker.submit(() -> {
            try {
                active.sendMove(model.sessionId(), row, col, model.moveCount() + 1);
            } catch (Exception exception) {
                onError("Không gửi được nước đi: " + exception.getMessage());
            }
        });
    }

    private void sendChat() {
        String text = view.chatText();
        if (text.isBlank()) {
            return;
        }
        ClientConnection active = connection;
        if (active == null) {
            onError("Bạn chưa kết nối.");
            return;
        }
        if (text.length() > active.maxChatLength()) {
            onError("Tin nhắn vượt quá độ dài cho phép.");
            return;
        }

        view.clearChatInput();
        worker.submit(() -> {
            try {
                active.sendChat(model.sessionId(), model.displayName(), text);
            } catch (Exception exception) {
                onError("Không gửi được tin nhắn: " + exception.getMessage());
            }
        });
    }

    // ----------------------------------------------------------------- callbacks

    @Override
    public void onConnected(int boardSize, int winLength, int maxChatLength) {
        runOnEdt(() -> {
            model.setServerSettings(boardSize, winLength);
            model.markConnected(true, "Đã kết nối máy chủ.");
        });
    }

    @Override
    public void onAuthResult(boolean accepted, String message, PlayerProfile profile, boolean wasRegister) {
        runOnEdt(() -> {
            view.setBusy(false);
            if (!accepted) {
                view.showError(message);
                return;
            }
            model.setProfile(profile);
            model.markConnected(true, message);
            view.onAuthenticated();
            view.showLobby();
            view.refresh();
            refreshLeaderboard();
        });
    }

    @Override
    public void onProfileUpdate(PlayerProfile profile) {
        runOnEdt(() -> {
            model.setProfile(profile);
            view.refreshProfileAndShop();
            view.refresh();
        });
    }

    @Override
    public void onLeaderboard(List<LeaderboardEntry> entries, int myRank) {
        runOnEdt(() -> view.refreshLeaderboard(entries, myRank));
    }

    @Override
    public void onShopResult(boolean accepted, String message, PlayerProfile profile) {
        runOnEdt(() -> {
            if (accepted && profile != null) {
                model.setProfile(profile);
                view.refreshProfileAndShop();
                view.refresh();
                view.showInfo(message);
            } else {
                view.refreshProfileAndShop();
                view.showError(message);
            }
        });
    }

    @Override
    public void onEquipResult(boolean accepted, String message, PlayerProfile profile) {
        runOnEdt(() -> {
            if (accepted && profile != null) {
                model.setProfile(profile);
                view.refreshProfileAndShop();
                view.refresh();
            } else {
                view.refreshProfileAndShop();
                view.showError(message);
            }
        });
    }

    @Override
    public void onRematchQueued(String message) {
        runOnEdt(() -> {
            model.prepareLobby();
            model.markConnected(true, message);
            view.showWaiting();
            view.refresh();
        });
    }

    @Override
    public void onMatchFound(
            String opponent,
            int opponentScore,
            String sessionId,
            PlayerSymbol mySymbol,
            int boardSize,
            int winLength,
            String xSkin,
            String oSkin) {
        runOnEdt(() -> {
            model.prepareMatch(sessionId, opponent, boardSize, winLength, mySymbol);
            model.setOpponentScore(opponentScore);
            model.setMatchSkins(xSkin, oSkin);
            model.markConnected(true, "Đã ghép trận với " + opponent + ".");
            view.showMatch();
            view.focusChatInput();
            view.refresh();
        });
    }

    @Override
    public void onGameSnapshot(GameSnapshot snapshot, String statusMessage) {
        runOnEdt(() -> {
            model.applySnapshot(snapshot, statusMessage);
            view.refresh();
        });
    }

    @Override
    public void onChat(ChatLine line) {
        runOnEdt(() -> view.appendChat(line));
    }

    @Override
    public void onError(String message) {
        runOnEdt(() -> {
            model.markConnected(model.connected(), message);
            view.refresh();
            view.showError(message);
        });
    }

    @Override
    public void onDisconnected(String message) {
        runOnEdt(() -> {
            model.markDisconnected(message);
            connection = null;
            view.setBusy(false);
            view.setRematchEnabled(false);
            view.showAccountScreen();
            view.refresh();
        });
    }

    @Override
    public void close() {
        if (connection != null) {
            connection.close();
        }
        worker.shutdownNow();
    }

    private void runOnEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }

    @FunctionalInterface
    private interface NetworkAction {
        void run(ClientConnection connection) throws Exception;
    }
}

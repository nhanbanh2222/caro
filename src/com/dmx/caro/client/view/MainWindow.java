package com.dmx.caro.client.view;

import com.dmx.caro.client.model.ChatLine;
import com.dmx.caro.client.model.ClientGameModel;
import com.dmx.caro.client.model.LeaderboardEntry;
import com.dmx.caro.common.model.GameStatus;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.shop.CosmeticItem;
import com.dmx.caro.common.shop.CosmeticType;
import com.dmx.caro.common.shop.ShopCatalog;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicScrollBarUI;

public final class MainWindow extends JFrame {
    // ----- mau sac chu dao -----
    private static final Color BG = new Color(30, 31, 34);
    private static final Color CARD = new Color(43, 45, 49);
    private static final Color ACCENT = new Color(88, 101, 242);
    private static final Color ACCENT_HOVER = new Color(71, 82, 196);
    private static final Color TEXT = new Color(242, 243, 245);
    private static final Color SUBTEXT = new Color(148, 155, 164);
    private static final Color BORDER = new Color(79, 84, 92);
    private static final Color GREEN = new Color(35, 165, 90);
    private static final Color RED = new Color(242, 63, 67);
    private static final Color GOLD = new Color(255, 199, 64);

    private static final String SCREEN_ACCOUNT = "account";
    private static final String SCREEN_LOBBY = "lobby";
    private static final String SCREEN_WAITING = "waiting";
    private static final String SCREEN_MATCH = "match";

    private final ClientGameModel model;
    private final BoardPanel boardPanel;

    private final CardLayout screenLayout = new CardLayout();
    private final JPanel screens = new JPanel(screenLayout);

    // ----- thanh dieu huong + chip ho so -----
    private final JPanel profileChip = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
    private final JLabel navNameLabel = new JLabel();
    private final JLabel navScoreLabel = new JLabel();
    private final JLabel navCoinLabel = new JLabel();
    private final JButton logoutButton = createSecondaryButton("Đăng xuất");

    // ----- man hinh tai khoan -----
    private final CardLayout authLayout = new CardLayout();
    private final JPanel authCards = new JPanel(authLayout);
    private final NavButton loginToggle = new NavButton("Đăng nhập");
    private final NavButton registerToggle = new NavButton("Đăng ký");
    private final ModernTextField loginUser = new ModernTextField("", 16);
    private final ModernPasswordField loginPass = new ModernPasswordField(16);
    private final JButton loginButton = createPrimaryButton("Đăng nhập");
    private final ModernTextField regUser = new ModernTextField("", 16);
    private final ModernTextField regDisplay = new ModernTextField("", 16);
    private final ModernPasswordField regPass = new ModernPasswordField(16);
    private final ModernPasswordField regConfirm = new ModernPasswordField(16);
    private final JButton registerButton = createPrimaryButton("Tạo tài khoản");

    // ----- man hinh sanh -----
    private final JLabel lobbyNameLabel = createValueLabel();
    private final JLabel lobbyScoreLabel = createValueLabel();
    private final JLabel lobbyCoinLabel = createValueLabel();
    private final JLabel lobbyRecordLabel = createValueLabel();
    private final JLabel lobbyRankLabel = createValueLabel();
    private final JButton findMatchButton = createPrimaryButton("🔍  Tìm trận");
    private final CardLayout lobbySectionLayout = new CardLayout();
    private final JPanel lobbySections = new JPanel(lobbySectionLayout);
    private final NavButton boardToggle = new NavButton("Bảng xếp hạng");
    private final NavButton shopToggle = new NavButton("Cửa hàng");
    private final JPanel leaderboardList = new JPanel();
    private final JLabel leaderboardRankLabel = createValueLabel();
    private final JButton leaderboardRefresh = createSecondaryButton("Làm mới");
    private final JLabel shopCoinLabel = createValueLabel();
    private final JPanel shopContent = new JPanel();
    private final List<JButton> shopButtons = new ArrayList<>();
    private boolean shopBusy;

    // ----- man hinh cho ghep tran -----
    private final JLabel waitingNameLabel = createValueLabel();

    // ----- man hinh tran dau -----
    private final JLabel turnLabel = createValueLabel();
    private final JLabel sessionLabel = createValueLabel();
    private final JLabel playerLabel = createValueLabel();
    private final JLabel opponentLabel = createValueLabel();
    private final JLabel statusLabel = createValueLabel();
    private final JTextArea chatArea = new JTextArea();
    private final ModernTextField chatInput = new ModernTextField("", 16);
    private final JButton sendButton = createPrimaryButton("Gửi");
    private final JButton emojiButton = createSecondaryButton("☺");
    private final JButton rematchButton = createPrimaryButton("Tìm trận mới");
    private final JButton backToLobbyButton = createSecondaryButton("Về sảnh");

    // ----- hanh dong duoc controller gan -----
    private Runnable loginAction = () -> {};
    private Runnable registerAction = () -> {};
    private Runnable findMatchAction = () -> {};
    private Runnable leaderboardRefreshAction = () -> {};
    private Runnable sendChatAction = () -> {};
    private Runnable rematchAction = () -> {};
    private Runnable backToLobbyAction = () -> {};
    private Runnable logoutAction = () -> {};
    private Consumer<String> buyAction = id -> {};
    private BiConsumer<CosmeticType, String> equipAction = (slot, id) -> {};

    public MainWindow(ClientGameModel model) {
        super("Caro Online Multiplayer");
        this.model = model;
        this.boardPanel = new BoardPanel(model);
        this.emojiButton.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 16));
        initialize();
    }

    private void initialize() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1220, 820));
        setLocationByPlatform(true);

        JPanel root = new GradientPanel();
        root.setLayout(new BorderLayout(14, 14));
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        root.add(buildNavBar(), BorderLayout.NORTH);

        screens.setOpaque(false);
        screens.add(buildAccountScreen(), SCREEN_ACCOUNT);
        screens.add(buildLobbyScreen(), SCREEN_LOBBY);
        screens.add(buildWaitingScreen(), SCREEN_WAITING);
        screens.add(buildMatchScreen(), SCREEN_MATCH);
        root.add(screens, BorderLayout.CENTER);

        setContentPane(root);
        wireActions();
        showAccountScreen();
    }

    // ================================================================= NAV BAR

    private JPanel buildNavBar() {
        JPanel navBar = new JPanel(new BorderLayout());
        navBar.setOpaque(false);
        navBar.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

        JPanel logoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        logoPanel.setOpaque(false);
        JLabel logoText = new JLabel("CARO ONLINE");
        logoText.setFont(new Font("Segoe UI", Font.BOLD, 16));
        logoText.setForeground(TEXT);
        JLabel dot = new JLabel("●");
        dot.setFont(new Font("Segoe UI", Font.BOLD, 14));
        dot.setForeground(GREEN);
        logoPanel.add(logoText);
        logoPanel.add(dot);

        profileChip.setOpaque(false);
        navNameLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        navNameLabel.setForeground(TEXT);
        navScoreLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        navScoreLabel.setForeground(ACCENT);
        navCoinLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        navCoinLabel.setForeground(GOLD);
        profileChip.add(navNameLabel);
        profileChip.add(navScoreLabel);
        profileChip.add(navCoinLabel);
        profileChip.add(logoutButton);
        profileChip.setVisible(false);

        navBar.add(logoPanel, BorderLayout.WEST);
        navBar.add(profileChip, BorderLayout.EAST);
        return navBar;
    }

    // ================================================================= ACCOUNT SCREEN

    private JPanel buildAccountScreen() {
        JPanel container = new JPanel(new GridBagLayout());
        container.setOpaque(false);

        ModernCardPanel panel = new ModernCardPanel();
        panel.setLayout(new BorderLayout(0, 18));
        // Cao đủ cho form đăng ký (4 ô + nút); form đăng nhập sẽ có thêm khoảng đệm dưới.
        panel.setPreferredSize(new Dimension(560, 580));
        panel.setBorder(BorderFactory.createEmptyBorder(28, 32, 28, 32));

        JLabel title = new JLabel("Cờ Caro Trực Tuyến");
        title.setFont(new Font("Segoe UI", Font.BOLD, 28));
        title.setForeground(TEXT);

        JPanel toggleRow = new JPanel(new GridLayout(1, 2, 8, 0));
        toggleRow.setOpaque(false);
        loginToggle.addActionListener(e -> showAuthCard("login"));
        registerToggle.addActionListener(e -> showAuthCard("register"));
        toggleRow.add(loginToggle);
        toggleRow.add(registerToggle);

        JPanel header = new JPanel(new BorderLayout(0, 16));
        header.setOpaque(false);
        header.add(title, BorderLayout.NORTH);
        header.add(toggleRow, BorderLayout.SOUTH);

        authCards.setOpaque(false);
        authCards.add(buildLoginCard(), "login");
        authCards.add(buildRegisterCard(), "register");

        panel.add(header, BorderLayout.NORTH);
        panel.add(authCards, BorderLayout.CENTER);
        container.add(panel);
        return container;
    }

    private JPanel buildLoginCard() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(Box.createVerticalGlue());
        panel.add(fieldBlock("Tên đăng nhập", loginUser));
        panel.add(Box.createVerticalStrut(12));
        panel.add(fieldBlock("Mật khẩu", loginPass));
        panel.add(Box.createVerticalStrut(20));
        loginButton.setAlignmentX(LEFT_ALIGNMENT);
        panel.add(loginButton);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private JPanel buildRegisterCard() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(Box.createVerticalGlue());
        panel.add(fieldBlock("Tên đăng nhập (3-16 ký tự chữ/số/_)", regUser));
        panel.add(Box.createVerticalStrut(10));
        panel.add(fieldBlock("Tên hiển thị trong game", regDisplay));
        panel.add(Box.createVerticalStrut(10));
        panel.add(fieldBlock("Mật khẩu (ít nhất 4 ký tự)", regPass));
        panel.add(Box.createVerticalStrut(10));
        panel.add(fieldBlock("Xác nhận mật khẩu", regConfirm));
        panel.add(Box.createVerticalStrut(18));
        registerButton.setAlignmentX(LEFT_ALIGNMENT);
        panel.add(registerButton);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private JPanel fieldBlock(String caption, JComponent field) {
        JPanel block = new JPanel();
        block.setOpaque(false);
        block.setLayout(new BoxLayout(block, BoxLayout.Y_AXIS));
        block.setAlignmentX(LEFT_ALIGNMENT);
        block.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
        JLabel label = createCaptionLabel(caption);
        label.setAlignmentX(LEFT_ALIGNMENT);
        field.setAlignmentX(LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        block.add(label);
        block.add(Box.createVerticalStrut(6));
        block.add(field);
        return block;
    }

    // ================================================================= LOBBY SCREEN

    private JPanel buildLobbyScreen() {
        JPanel panel = new JPanel(new BorderLayout(18, 0));
        panel.setOpaque(false);
        panel.add(buildLobbySidebar(), BorderLayout.WEST);
        panel.add(buildLobbyMain(), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildLobbySidebar() {
        ModernCardPanel panel = new ModernCardPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setPreferredSize(new Dimension(320, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(22, 22, 22, 22));

        JLabel title = new JLabel("Hồ sơ người chơi");
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(TEXT);
        title.setAlignmentX(LEFT_ALIGNMENT);

        panel.add(title);
        panel.add(Box.createVerticalStrut(18));
        panel.add(profileRow("Tên hiển thị", lobbyNameLabel));
        panel.add(profileRow("Điểm xếp hạng", lobbyScoreLabel));
        panel.add(profileRow("Xu", lobbyCoinLabel));
        panel.add(profileRow("Thắng / Thua / Hòa", lobbyRecordLabel));
        panel.add(profileRow("Hạng hiện tại", lobbyRankLabel));
        panel.add(Box.createVerticalGlue());

        findMatchButton.setAlignmentX(LEFT_ALIGNMENT);
        findMatchButton.setFont(new Font("Segoe UI", Font.BOLD, 16));
        findMatchButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
        panel.add(findMatchButton);
        return panel;
    }

    private JPanel profileRow(String key, JLabel value) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        JLabel keyLabel = createInfoTitle(key);
        value.setHorizontalAlignment(SwingConstants.RIGHT);
        value.setFont(new Font("Segoe UI", Font.BOLD, 14));
        row.add(keyLabel, BorderLayout.WEST);
        row.add(value, BorderLayout.CENTER);
        row.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(79, 84, 92, 80)));
        return row;
    }

    private JPanel buildLobbyMain() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        JPanel toggleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        toggleRow.setOpaque(false);
        boardToggle.addActionListener(e -> showLobbySection("board"));
        shopToggle.addActionListener(e -> showLobbySection("shop"));
        toggleRow.add(boardToggle);
        toggleRow.add(shopToggle);

        lobbySections.setOpaque(false);
        lobbySections.add(buildLeaderboardPanel(), "board");
        lobbySections.add(buildShopPanel(), "shop");

        panel.add(toggleRow, BorderLayout.NORTH);
        panel.add(lobbySections, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildLeaderboardPanel() {
        ModernCardPanel panel = new ModernCardPanel();
        panel.setLayout(new BorderLayout(0, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JLabel title = new JLabel("Bảng xếp hạng (Top 20)");
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(TEXT);

        leaderboardRankLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(title, BorderLayout.WEST);
        JPanel headRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        headRight.setOpaque(false);
        headRight.add(leaderboardRankLabel);
        headRight.add(leaderboardRefresh);
        head.add(headRight, BorderLayout.EAST);

        leaderboardList.setOpaque(false);
        leaderboardList.setLayout(new BoxLayout(leaderboardList, BoxLayout.Y_AXIS));
        JScrollPane scroll = modernScroll(leaderboardList);

        panel.add(head, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildShopPanel() {
        ModernCardPanel panel = new ModernCardPanel();
        panel.setLayout(new BorderLayout(0, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JLabel title = new JLabel("Cửa hàng skin");
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(TEXT);
        shopCoinLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        shopCoinLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        shopCoinLabel.setForeground(GOLD);

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(title, BorderLayout.WEST);
        head.add(shopCoinLabel, BorderLayout.EAST);

        shopContent.setOpaque(false);
        shopContent.setLayout(new BoxLayout(shopContent, BoxLayout.Y_AXIS));
        JScrollPane scroll = modernScroll(shopContent);

        panel.add(head, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    // ================================================================= WAITING SCREEN

    private JPanel buildWaitingScreen() {
        JPanel container = new JPanel(new GridBagLayout());
        container.setOpaque(false);

        ModernCardPanel panel = new ModernCardPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setPreferredSize(new Dimension(520, 240));
        panel.setBorder(BorderFactory.createEmptyBorder(32, 36, 32, 36));

        JLabel title = new JLabel("Đang tìm đối thủ...");
        title.setFont(new Font("Segoe UI", Font.BOLD, 26));
        title.setForeground(TEXT);
        title.setAlignmentX(LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel("Hệ thống sẽ tự ghép cặp khi có người chơi khác sẵn sàng.");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        subtitle.setForeground(SUBTEXT);
        subtitle.setAlignmentX(LEFT_ALIGNMENT);

        waitingNameLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        waitingNameLabel.setForeground(ACCENT);
        waitingNameLabel.setAlignmentX(LEFT_ALIGNMENT);

        panel.add(title);
        panel.add(Box.createVerticalStrut(12));
        panel.add(subtitle);
        panel.add(Box.createVerticalStrut(24));
        panel.add(waitingNameLabel);

        container.add(panel);
        return container;
    }

    // ================================================================= MATCH SCREEN

    private JPanel buildMatchScreen() {
        JPanel content = new JPanel(new BorderLayout(18, 18));
        content.setOpaque(false);

        ModernCardPanel left = new ModernCardPanel();
        left.setLayout(new BorderLayout());
        left.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        left.add(boardPanel, BorderLayout.CENTER);

        ModernCardPanel right = new ModernCardPanel();
        right.setLayout(new BorderLayout(0, 12));
        right.setPreferredSize(new Dimension(360, 0));
        right.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        right.add(buildMatchInfo(), BorderLayout.NORTH);
        right.add(buildChatPanel(), BorderLayout.CENTER);

        content.add(left, BorderLayout.CENTER);
        content.add(right, BorderLayout.EAST);
        return content;
    }

    private JPanel buildMatchInfo() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setOpaque(false);

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.add(createInfoRow("Bạn", playerLabel));
        info.add(Box.createVerticalStrut(8));
        info.add(createInfoRow("Đối thủ", opponentLabel));
        info.add(Box.createVerticalStrut(8));
        info.add(createInfoRow("Phiên đấu", sessionLabel));
        info.add(Box.createVerticalStrut(8));
        info.add(createInfoRow("Lượt đi", turnLabel));
        info.add(Box.createVerticalStrut(8));
        info.add(createInfoRow("Trạng thái", statusLabel));

        JPanel actions = new JPanel(new GridLayout(1, 2, 10, 0));
        actions.setOpaque(false);
        actions.add(rematchButton);
        actions.add(backToLobbyButton);

        panel.add(info, BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildChatPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        JLabel label = new JLabel("Trò chuyện");
        label.setFont(new Font("Segoe UI", Font.BOLD, 18));
        label.setForeground(TEXT);

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 14));
        chatArea.setBackground(BG);
        chatArea.setForeground(TEXT);
        chatArea.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        chatInput.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 14));

        JScrollPane scrollPane = new JScrollPane(chatArea);
        scrollPane.setBorder(BorderFactory.createLineBorder(BORDER));
        scrollPane.getViewport().setBackground(BG);
        scrollPane.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scrollPane.getHorizontalScrollBar().setUI(new ModernScrollBarUI());

        JPanel inputPanel = new JPanel(new BorderLayout(8, 0));
        inputPanel.setOpaque(false);
        inputPanel.add(emojiButton, BorderLayout.WEST);
        inputPanel.add(chatInput, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        panel.add(label, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(inputPanel, BorderLayout.SOUTH);
        return panel;
    }

    // ================================================================= ACTIONS / WIRING

    private void wireActions() {
        loginButton.addActionListener(e -> loginAction.run());
        loginPass.addActionListener(e -> loginAction.run());
        registerButton.addActionListener(e -> registerAction.run());
        regConfirm.addActionListener(e -> registerAction.run());
        findMatchButton.addActionListener(e -> findMatchAction.run());
        leaderboardRefresh.addActionListener(e -> leaderboardRefreshAction.run());
        sendButton.addActionListener(e -> sendChatAction.run());
        chatInput.addActionListener(e -> sendChatAction.run());
        rematchButton.addActionListener(e -> rematchAction.run());
        backToLobbyButton.addActionListener(e -> backToLobbyAction.run());
        logoutButton.addActionListener(e -> logoutAction.run());
        emojiButton.addActionListener(e -> showEmojiMenu());
    }

    private void showEmojiMenu() {
        if (!chatInput.isEnabled()) {
            return;
        }
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        menu.setBackground(BG);
        menu.setBorder(BorderFactory.createLineBorder(BORDER));
        JPanel grid = new JPanel(new GridLayout(0, 4, 6, 6));
        grid.setOpaque(false);
        grid.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        String[] emojis = {"😊", "😂", "🤣", "😮", "❤️", "😡", "👍", "👎", "🔥", "👑", "❌", "⭕"};
        for (String emoji : emojis) {
            JButton button = new JButton(emoji);
            button.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 16));
            button.setForeground(Color.WHITE);
            button.setBackground(CARD);
            button.setFocusPainted(false);
            button.setBorderPainted(false);
            button.setPreferredSize(new Dimension(46, 42));
            button.addActionListener(ae -> {
                chatInput.replaceSelection(emoji);
                chatInput.requestFocusInWindow();
                menu.setVisible(false);
            });
            grid.add(button);
        }
        menu.add(grid);
        menu.show(emojiButton, -6, -menu.getPreferredSize().height);
    }

    public void bindLoginAction(Runnable action) {
        this.loginAction = action;
    }

    public void bindRegisterAction(Runnable action) {
        this.registerAction = action;
    }

    public void bindFindMatchAction(Runnable action) {
        this.findMatchAction = action;
    }

    public void bindLeaderboardRefreshAction(Runnable action) {
        this.leaderboardRefreshAction = action;
    }

    public void bindBuyAction(Consumer<String> action) {
        this.buyAction = action;
    }

    public void bindEquipAction(BiConsumer<CosmeticType, String> action) {
        this.equipAction = action;
    }

    public void bindMoveAction(BiConsumer<Integer, Integer> action) {
        boardPanel.setMoveListener(action);
    }

    public void bindSendChatAction(Runnable action) {
        this.sendChatAction = action;
    }

    public void bindRematchAction(Runnable action) {
        this.rematchAction = action;
    }

    public void bindBackToLobbyAction(Runnable action) {
        this.backToLobbyAction = action;
    }

    public void bindLogoutAction(Runnable action) {
        this.logoutAction = action;
    }

    // ================================================================= INPUT GETTERS

    public String loginUsername() {
        return loginUser.getText().trim();
    }

    public String loginPassword() {
        return new String(loginPass.getPassword());
    }

    public String registerUsername() {
        return regUser.getText().trim();
    }

    public String registerDisplayName() {
        return regDisplay.getText().trim();
    }

    public String registerPassword() {
        return new String(regPass.getPassword());
    }

    public String registerConfirm() {
        return new String(regConfirm.getPassword());
    }

    public String chatText() {
        return chatInput.getText().trim();
    }

    public void clearChatInput() {
        chatInput.setText("");
    }

    public void focusChatInput() {
        chatInput.requestFocusInWindow();
    }

    // ================================================================= SCREEN SWITCHING

    public void showAccountScreen() {
        profileChip.setVisible(false);
        setBusy(false);
        showAuthCard("login");
        screenLayout.show(screens, SCREEN_ACCOUNT);
        loginUser.requestFocusInWindow();
    }

    public void onAuthenticated() {
        profileChip.setVisible(true);
        loginPass.setText("");
        regPass.setText("");
        regConfirm.setText("");
    }

    public void showLobby() {
        showLobbySection("board");
        refreshProfileAndShop();
        screenLayout.show(screens, SCREEN_LOBBY);
    }

    public void showWaiting() {
        waitingNameLabel.setText(model.displayName() + " (" + model.score() + " điểm)");
        screenLayout.show(screens, SCREEN_WAITING);
    }

    public void showMatch() {
        chatInput.setEnabled(true);
        sendButton.setEnabled(true);
        emojiButton.setEnabled(true);
        screenLayout.show(screens, SCREEN_MATCH);
    }

    private void showAuthCard(String card) {
        loginToggle.setSelected(card.equals("login"));
        registerToggle.setSelected(!card.equals("login"));
        authLayout.show(authCards, card);
    }

    private void showLobbySection(String section) {
        boardToggle.setSelected(section.equals("board"));
        shopToggle.setSelected(section.equals("shop"));
        lobbySectionLayout.show(lobbySections, section);
    }

    // ================================================================= STATE / REFRESH

    public void setBusy(boolean busy) {
        loginButton.setEnabled(!busy);
        registerButton.setEnabled(!busy);
        loginUser.setEnabled(!busy);
        loginPass.setEnabled(!busy);
        regUser.setEnabled(!busy);
        regDisplay.setEnabled(!busy);
        regPass.setEnabled(!busy);
        regConfirm.setEnabled(!busy);
    }

    /** Tạm khóa các nút cửa hàng trong lúc chờ phản hồi từ server. */
    public void setShopBusy(boolean busy) {
        this.shopBusy = busy;
        if (busy) {
            for (JButton button : shopButtons) {
                button.setEnabled(false);
            }
        }
        // Khi hết bận, trạng thái nút được dựng lại đúng (đủ xu / đã sở hữu / đang dùng)
        // bởi refreshProfileAndShop().
    }

    public void setRematchEnabled(boolean enabled) {
        rematchButton.setEnabled(enabled);
    }

    public void refresh() {
        PlayerProfile profile = model.profile();
        if (profile != null) {
            navNameLabel.setText(profile.displayName());
            navScoreLabel.setText("🏆 " + profile.score());
            navCoinLabel.setText("🪙 " + profile.coins());
        }

        playerLabel.setText(model.displayName().isBlank() ? "-" : model.displayName() + symbolSuffix());
        opponentLabel.setText(model.opponent().isBlank()
                ? "Đang chờ..."
                : model.opponent() + " (" + model.opponentScore() + ")");
        sessionLabel.setText(model.sessionId().isBlank() ? "-" : shorten(model.sessionId()));
        turnLabel.setText(turnText());
        statusLabel.setText(model.statusMessage());
        statusLabel.setForeground(statusColor());

        boolean finished = canLeaveMatch();
        rematchButton.setEnabled(finished);
        backToLobbyButton.setEnabled(finished);
        repaint();
    }

    public void refreshProfileAndShop() {
        this.shopBusy = false;
        PlayerProfile profile = model.profile();
        if (profile != null) {
            lobbyNameLabel.setText(profile.displayName());
            lobbyScoreLabel.setText(String.valueOf(profile.score()));
            lobbyCoinLabel.setText(profile.coins() + " 🪙");
            lobbyRecordLabel.setText(profile.wins() + " / " + profile.losses() + " / " + profile.draws());
            shopCoinLabel.setText("Số dư: " + profile.coins() + " 🪙");
            navNameLabel.setText(profile.displayName());
            navScoreLabel.setText("🏆 " + profile.score());
            navCoinLabel.setText("🪙 " + profile.coins());
        }
        rebuildShop();
    }

    public void refreshLeaderboard(List<LeaderboardEntry> entries, int myRank) {
        leaderboardRankLabel.setText(myRank > 0 ? "Hạng của bạn: #" + myRank : "Chưa xếp hạng");
        leaderboardList.removeAll();
        leaderboardList.add(leaderboardHeaderRow());
        if (entries.isEmpty()) {
            JLabel empty = new JLabel("Chưa có dữ liệu xếp hạng.");
            empty.setForeground(SUBTEXT);
            empty.setBorder(BorderFactory.createEmptyBorder(14, 8, 14, 8));
            empty.setAlignmentX(LEFT_ALIGNMENT);
            leaderboardList.add(empty);
        }
        for (LeaderboardEntry entry : entries) {
            leaderboardList.add(leaderboardRow(entry, entry.rank() == myRank));
        }
        leaderboardList.revalidate();
        leaderboardList.repaint();
    }

    private JPanel leaderboardHeaderRow() {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        row.add(headerCell("#", 40, SwingConstants.CENTER), BorderLayout.WEST);
        row.add(headerCell("Người chơi", 0, SwingConstants.LEFT), BorderLayout.CENTER);
        JPanel right = new JPanel(new GridLayout(1, 2, 10, 0));
        right.setOpaque(false);
        right.setPreferredSize(new Dimension(160, 24));
        right.add(headerCell("Điểm", 0, SwingConstants.RIGHT));
        right.add(headerCell("T-B", 0, SwingConstants.RIGHT));
        row.add(right, BorderLayout.EAST);
        return row;
    }

    private JLabel headerCell(String text, int width, int align) {
        JLabel label = new JLabel(text, align);
        label.setFont(new Font("Segoe UI", Font.BOLD, 12));
        label.setForeground(SUBTEXT);
        if (width > 0) {
            label.setPreferredSize(new Dimension(width, 24));
        }
        return label;
    }

    private JPanel leaderboardRow(LeaderboardEntry entry, boolean isMe) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(true);
        row.setBackground(isMe ? new Color(88, 101, 242, 45) : new Color(0, 0, 0, 0));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        row.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));

        JLabel rank = new JLabel(medal(entry.rank()), SwingConstants.CENTER);
        rank.setPreferredSize(new Dimension(40, 24));
        rank.setFont(new Font("Segoe UI", Font.BOLD, 14));
        rank.setForeground(entry.rank() <= 3 ? GOLD : TEXT);

        JLabel name = new JLabel(entry.displayName());
        name.setFont(new Font("Segoe UI", isMe ? Font.BOLD : Font.PLAIN, 14));
        name.setForeground(TEXT);

        JPanel right = new JPanel(new GridLayout(1, 2, 10, 0));
        right.setOpaque(false);
        right.setPreferredSize(new Dimension(160, 24));
        JLabel score = new JLabel(String.valueOf(entry.score()), SwingConstants.RIGHT);
        score.setFont(new Font("Segoe UI", Font.BOLD, 14));
        score.setForeground(ACCENT);
        JLabel record = new JLabel(entry.wins() + "-" + entry.losses(), SwingConstants.RIGHT);
        record.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        record.setForeground(SUBTEXT);
        right.add(score);
        right.add(record);

        row.add(rank, BorderLayout.WEST);
        row.add(name, BorderLayout.CENTER);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    private String medal(int rank) {
        return switch (rank) {
            case 1 -> "🥇";
            case 2 -> "🥈";
            case 3 -> "🥉";
            default -> String.valueOf(rank);
        };
    }

    // ----- xay dung cua hang dong -----

    private void rebuildShop() {
        shopContent.removeAll();
        shopButtons.clear();
        PlayerProfile profile = model.profile();
        shopContent.add(buildShopSection("Skin quân X", CosmeticType.X_SKIN, profile));
        shopContent.add(Box.createVerticalStrut(8));
        shopContent.add(buildShopSection("Skin quân O", CosmeticType.O_SKIN, profile));
        shopContent.add(Box.createVerticalStrut(8));
        shopContent.add(buildShopSection("Skin bàn cờ", CosmeticType.BOARD_SKIN, profile));
        shopContent.revalidate();
        shopContent.repaint();
    }

    private JPanel buildShopSection(String title, CosmeticType type, PlayerProfile profile) {
        JPanel section = new JPanel(new BorderLayout(0, 8));
        section.setOpaque(false);
        section.setAlignmentX(LEFT_ALIGNMENT);

        JLabel label = new JLabel(title);
        label.setFont(new Font("Segoe UI", Font.BOLD, 15));
        label.setForeground(TEXT);

        JPanel grid = new JPanel(new GridLayout(0, 4, 14, 14));
        grid.setOpaque(false);
        for (CosmeticItem item : ShopCatalog.itemsOfType(type)) {
            grid.add(buildItemCard(item, profile));
        }

        section.add(label, BorderLayout.NORTH);
        section.add(grid, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildItemCard(CosmeticItem item, PlayerProfile profile) {
        boolean owned = profile != null && profile.owns(item.id());
        boolean equipped = profile != null && item.id().equals(equippedId(profile, item.type()));

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(BG);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(equipped ? GREEN : BORDER, equipped ? 2 : 1, true),
                BorderFactory.createEmptyBorder(12, 10, 12, 10)));
        card.setPreferredSize(new Dimension(170, 178));

        JLabel preview = new JLabel(SkinAssets.previewIcon(item.id(), 48));
        preview.setAlignmentX(CENTER_ALIGNMENT);

        JLabel name = new JLabel(item.displayName());
        name.setFont(new Font("Segoe UI", Font.BOLD, 13));
        name.setForeground(TEXT);
        name.setAlignmentX(CENTER_ALIGNMENT);

        JLabel price = new JLabel(item.isDefault() ? "Miễn phí" : item.price() + " 🪙");
        price.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        price.setForeground(item.isDefault() ? SUBTEXT : GOLD);
        price.setAlignmentX(CENTER_ALIGNMENT);

        JButton action = buildItemButton(item, profile, owned, equipped);
        action.setAlignmentX(CENTER_ALIGNMENT);
        shopButtons.add(action);

        card.add(preview);
        card.add(Box.createVerticalStrut(8));
        card.add(name);
        card.add(Box.createVerticalStrut(4));
        card.add(price);
        card.add(Box.createVerticalGlue());
        card.add(action);
        return card;
    }

    private JButton buildItemButton(CosmeticItem item, PlayerProfile profile, boolean owned, boolean equipped) {
        if (equipped) {
            JButton button = createSecondaryButton("Đang dùng");
            button.setEnabled(false);
            return button;
        }
        if (owned) {
            JButton button = createPrimaryButton("Trang bị");
            button.setEnabled(!shopBusy);
            button.addActionListener(e -> {
                setShopBusy(true);
                equipAction.accept(item.type(), item.id());
            });
            return button;
        }
        boolean affordable = profile != null && profile.coins() >= item.price();
        JButton button = createPrimaryButton("Mua");
        button.setEnabled(affordable && !shopBusy);
        button.addActionListener(e -> {
            setShopBusy(true);
            buyAction.accept(item.id());
        });
        return button;
    }

    private String equippedId(PlayerProfile profile, CosmeticType type) {
        return switch (type) {
            case X_SKIN -> profile.xSkin();
            case O_SKIN -> profile.oSkin();
            case BOARD_SKIN -> profile.boardSkin();
        };
    }

    // ================================================================= CHAT + HELPERS

    public void appendChat(ChatLine line) {
        if (!chatArea.getText().isBlank()) {
            chatArea.append("\n");
        }
        chatArea.append("[" + line.timestamp() + "] " + line.sender() + ": " + line.text());
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Caro Client", JOptionPane.ERROR_MESSAGE);
    }

    public void showInfo(String message) {
        JOptionPane.showMessageDialog(this, message, "Caro Client", JOptionPane.INFORMATION_MESSAGE);
    }

    private String symbolSuffix() {
        PlayerSymbol symbol = model.mySymbol();
        return symbol == null ? "" : " (" + symbol.name() + ")";
    }

    private String turnText() {
        if (!model.connected()) {
            return "Ngoại tuyến";
        }
        if (model.status() != GameStatus.IN_PROGRESS) {
            return switch (model.status()) {
                case WAITING -> "Đang chờ";
                case WON -> "Kết thúc";
                case DRAW -> "Hòa";
                case DISCONNECTED -> "Ngắt kết nối";
                case IN_PROGRESS -> "";
            };
        }
        return model.isMyTurn() ? "Đến lượt bạn" : "Đến lượt đối thủ";
    }

    private Color statusColor() {
        return switch (model.status()) {
            case WON -> GREEN;
            case DRAW -> SUBTEXT;
            case DISCONNECTED -> RED;
            default -> TEXT;
        };
    }

    private boolean canLeaveMatch() {
        return !model.sessionId().isBlank() && switch (model.status()) {
            case WON, DRAW, DISCONNECTED -> true;
            default -> false;
        };
    }

    private String shorten(String sessionId) {
        return sessionId.length() <= 8 ? sessionId : sessionId.substring(0, 8).toUpperCase();
    }

    private JScrollPane modernScroll(JComponent view) {
        JScrollPane scroll = new JScrollPane(view);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        return scroll;
    }

    private JPanel createInfoRow(String label, JLabel value) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JLabel keyLabel = createInfoTitle(label);
        value.setHorizontalAlignment(SwingConstants.RIGHT);
        value.setFont(new Font("Segoe UI", Font.BOLD, 14));
        row.add(keyLabel, BorderLayout.WEST);
        row.add(value, BorderLayout.CENTER);
        row.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(79, 84, 92, 80)));
        return row;
    }

    private JLabel createInfoTitle(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(SUBTEXT);
        label.setFont(new Font("Segoe UI", Font.BOLD, 13));
        return label;
    }

    private JLabel createCaptionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.BOLD, 12));
        label.setForeground(SUBTEXT);
        return label;
    }

    private JLabel createValueLabel() {
        JLabel label = new JLabel("-");
        label.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        label.setForeground(TEXT);
        return label;
    }

    private JButton createPrimaryButton(String text) {
        return new ModernButton(text, ACCENT, ACCENT_HOVER, Color.WHITE);
    }

    private JButton createSecondaryButton(String text) {
        return new ModernButton(text, new Color(79, 84, 92), new Color(60, 63, 65), TEXT);
    }

    // ================================================================= STYLED COMPONENTS

    private static void paintRoundedField(JComponent component, Graphics g, boolean focused) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(BG);
        g2.fillRoundRect(0, 0, component.getWidth() - 1, component.getHeight() - 1, 10, 10);
        if (focused) {
            g2.setColor(ACCENT);
            g2.setStroke(new java.awt.BasicStroke(1.5f));
        } else {
            g2.setColor(BORDER);
            g2.setStroke(new java.awt.BasicStroke(1f));
        }
        g2.drawRoundRect(0, 0, component.getWidth() - 1, component.getHeight() - 1, 10, 10);
        g2.dispose();
    }

    private static final class NavButton extends JButton {
        private final Color activeBg = ACCENT;
        private final Color inactiveBg = new Color(43, 45, 49);
        private final Color hoverBg = ACCENT_HOVER;
        private boolean selected;
        private boolean hovered;

        NavButton(String text) {
            super(text);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        public void setSelected(boolean selected) {
            this.selected = selected;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (selected) {
                g2.setColor(activeBg);
                setForeground(Color.WHITE);
            } else {
                g2.setColor(hovered ? hoverBg : inactiveBg);
                setForeground(hovered ? Color.WHITE : SUBTEXT);
            }
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class ModernCardPanel extends JPanel {
        ModernCardPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(CARD);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            g2.setColor(new Color(79, 84, 92, 140));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class GradientPanel extends JPanel {
        GradientPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setPaint(new GradientPaint(0, 0, new Color(30, 31, 34), getWidth(), getHeight(), new Color(20, 20, 22)));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
            super.paintComponent(graphics);
        }
    }

    private static final class ModernButton extends JButton {
        private final Color baseColor;
        private final Color hoverColor;
        private boolean hovered;

        ModernButton(String text, Color baseColor, Color hoverColor, Color textColor) {
            super(text);
            this.baseColor = baseColor;
            this.hoverColor = hoverColor;
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setForeground(textColor);
            setFont(new Font("Segoe UI", Font.BOLD, 14));
            setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(!isEnabled() ? new Color(55, 57, 62) : (hovered ? hoverColor : baseColor));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class ModernTextField extends JTextField {
        private boolean focused;

        ModernTextField(String text, int columns) {
            super(text, columns);
            setOpaque(false);
            setForeground(TEXT);
            setCaretColor(TEXT);
            setFont(new Font("Segoe UI", Font.PLAIN, 14));
            setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            addFocusListener(new FocusListener() {
                @Override
                public void focusGained(FocusEvent e) {
                    focused = true;
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    focused = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            paintRoundedField(this, g, focused);
            super.paintComponent(g);
        }
    }

    private static final class ModernPasswordField extends JPasswordField {
        private boolean focused;

        ModernPasswordField(int columns) {
            super(columns);
            setOpaque(false);
            setForeground(TEXT);
            setCaretColor(TEXT);
            setEchoChar('•');
            setFont(new Font("Segoe UI", Font.PLAIN, 14));
            setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            addFocusListener(new FocusListener() {
                @Override
                public void focusGained(FocusEvent e) {
                    focused = true;
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    focused = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            paintRoundedField(this, g, focused);
            super.paintComponent(g);
        }
    }

    private static final class ModernScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            scrollbar.setOpaque(false);
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, java.awt.Rectangle trackBounds) {
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, java.awt.Rectangle thumbBounds) {
            if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(148, 155, 164, 110));
            g2.fillRoundRect(thumbBounds.x, thumbBounds.y, thumbBounds.width, thumbBounds.height, 6, 6);
            g2.dispose();
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private JButton zeroButton() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension(0, 0));
            button.setMinimumSize(new Dimension(0, 0));
            button.setMaximumSize(new Dimension(0, 0));
            return button;
        }
    }
}

package com.dmx.caro.server;

import com.dmx.caro.common.crypto.PasswordHasher;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.shop.CosmeticItem;
import com.dmx.caro.common.shop.CosmeticType;
import com.dmx.caro.common.shop.ShopCatalog;
import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Luu tru tai khoan tren SQL Server (database CaroOnline, bang dbo.Accounts).
 * Dung java.sql + driver mssql-jdbc (nap qua classpath). Moi thao tac mo mot ket noi
 * rieng nen an toan voi nhieu luong; quy mo nho nen khong can connection pool.
 */
public final class SqlAccountStore implements AccountStore {
    private static final String COLS =
            "Username, DisplayName, Score, Coins, Wins, Losses, Draws, OwnedItems, XSkin, OSkin, BoardSkin";

    private final String url;
    private final String user;
    private final String password;

    /** Kiem tra ket noi ngay khi khoi tao; nem SQLException neu khong ket noi duoc. */
    public SqlAccountStore(String url, String user, String password) throws SQLException {
        this.url = url;
        this.user = user;
        this.password = password;
        try (Connection connection = open();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM dbo.Accounts")) {
            rs.next();
        }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    // ----------------------------------------------------------------- dang ky / dang nhap

    @Override
    public Outcome register(String rawUsername, String rawPassword, String rawDisplayName) {
        String username = AccountRules.sanitizeUsername(rawUsername);
        if (username == null) {
            return Outcome.fail("Ten dang nhap phai dai 3-16 ky tu chu, so hoac dau gach duoi.");
        }
        String passwordError = AccountRules.validatePassword(rawPassword);
        if (passwordError != null) {
            return Outcome.fail(passwordError);
        }
        String displayName = AccountRules.sanitizeDisplayName(rawDisplayName);
        if (displayName == null) {
            displayName = username;
        }

        try {
            String salt = PasswordHasher.newSalt();
            String hash = PasswordHasher.hash(rawPassword, salt);
            String owned = ShopCatalog.defaultOwnedCsv();
            try (Connection connection = open();
                 PreparedStatement ps = connection.prepareStatement(
                         "INSERT INTO dbo.Accounts (Username, DisplayName, Salt, PasswordHash, Score, Coins, "
                                 + "Wins, Losses, Draws, OwnedItems, XSkin, OSkin, BoardSkin) "
                                 + "VALUES (?,?,?,?,?,?,0,0,0,?,?,?,?)")) {
                ps.setString(1, username);
                ps.setString(2, displayName);
                ps.setString(3, salt);
                ps.setString(4, hash);
                ps.setInt(5, START_SCORE);
                ps.setInt(6, START_COINS);
                ps.setString(7, owned);
                ps.setString(8, ShopCatalog.DEFAULT_X_SKIN);
                ps.setString(9, ShopCatalog.DEFAULT_O_SKIN);
                ps.setString(10, ShopCatalog.DEFAULT_BOARD_SKIN);
                ps.executeUpdate();
            }
            PlayerProfile profile = new PlayerProfile(username, displayName, START_SCORE, START_COINS,
                    0, 0, 0, AccountRules.parseCsv(owned),
                    ShopCatalog.DEFAULT_X_SKIN, ShopCatalog.DEFAULT_O_SKIN, ShopCatalog.DEFAULT_BOARD_SKIN);
            return Outcome.success("Dang ky thanh cong. Chao mung " + displayName + "!", profile);
        } catch (SQLException exception) {
            if (isDuplicateKey(exception)) {
                return Outcome.fail("Ten dang nhap nay da ton tai. Vui long chon ten khac.");
            }
            return Outcome.fail("Loi CSDL khi dang ky: " + exception.getMessage());
        } catch (GeneralSecurityException exception) {
            return Outcome.fail("Khong the tao tai khoan: " + exception.getMessage());
        }
    }

    @Override
    public Outcome authenticate(String rawUsername, String rawPassword) {
        String username = rawUsername == null ? "" : rawUsername.trim();
        String password = rawPassword == null ? "" : rawPassword;
        try (Connection connection = open();
             PreparedStatement ps = connection.prepareStatement(
                     "SELECT " + COLS + ", Salt, PasswordHash FROM dbo.Accounts WHERE Username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Outcome.fail("Sai ten dang nhap hoac mat khau.");
                }
                if (!PasswordHasher.verify(password, rs.getString("Salt"), rs.getString("PasswordHash"))) {
                    return Outcome.fail("Sai ten dang nhap hoac mat khau.");
                }
                PlayerProfile profile = readProfile(rs);
                return Outcome.success("Chao mung tro lai, " + profile.displayName() + "!", profile);
            }
        } catch (SQLException exception) {
            return Outcome.fail("Loi CSDL khi dang nhap: " + exception.getMessage());
        } catch (GeneralSecurityException exception) {
            return Outcome.fail("Khong the kiem tra mat khau: " + exception.getMessage());
        }
    }

    @Override
    public PlayerProfile profileOf(String username) {
        try (Connection connection = open()) {
            return loadProfile(connection, username);
        } catch (SQLException exception) {
            return null;
        }
    }

    @Override
    public String displayNameOf(String username) {
        PlayerProfile profile = profileOf(username);
        return profile == null ? username : profile.displayName();
    }

    @Override
    public int scoreOf(String username) {
        PlayerProfile profile = profileOf(username);
        return profile == null ? START_SCORE : profile.score();
    }

    @Override
    public String equippedSkin(String username, CosmeticType type) {
        PlayerProfile profile = profileOf(username);
        if (profile == null) {
            return ShopCatalog.defaultFor(type);
        }
        return switch (type) {
            case X_SKIN -> profile.xSkin();
            case O_SKIN -> profile.oSkin();
            case BOARD_SKIN -> profile.boardSkin();
        };
    }

    // ----------------------------------------------------------------- cua hang

    @Override
    public Outcome buy(String username, String itemId) {
        CosmeticItem item = ShopCatalog.byId(itemId);
        if (item == null) {
            return Outcome.fail("Vat pham khong ton tai.");
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                PlayerProfile profile = loadProfileForUpdate(connection, username);
                if (profile == null) {
                    return Outcome.fail("Tai khoan khong ton tai.");
                }
                if (profile.owns(itemId)) {
                    return Outcome.fail("Ban da so huu vat pham nay.");
                }
                if (profile.coins() < item.price()) {
                    return Outcome.fail("Ban khong du xu (can " + item.price() + ", co " + profile.coins() + ").");
                }
                String owned = profile.ownedItems().isEmpty()
                        ? itemId
                        : String.join(",", profile.ownedItems()) + "," + itemId;
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE dbo.Accounts SET Coins = Coins - ?, OwnedItems = ? WHERE Username = ?")) {
                    ps.setInt(1, item.price());
                    ps.setString(2, owned);
                    ps.setString(3, username);
                    ps.executeUpdate();
                }
                PlayerProfile updated = loadProfile(connection, username);
                connection.commit();
                return Outcome.success("Da mua \"" + item.displayName() + "\".", updated);
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) {
            return Outcome.fail("Loi CSDL khi mua: " + exception.getMessage());
        }
    }

    @Override
    public Outcome equip(String username, CosmeticType type, String itemId) {
        if (type == null || !ShopCatalog.isValidForType(itemId, type)) {
            return Outcome.fail("Vat pham khong hop le voi o trang bi nay.");
        }
        String column = switch (type) {
            case X_SKIN -> "XSkin";
            case O_SKIN -> "OSkin";
            case BOARD_SKIN -> "BoardSkin";
        };
        try (Connection connection = open()) {
            PlayerProfile profile = loadProfile(connection, username);
            if (profile == null) {
                return Outcome.fail("Tai khoan khong ton tai.");
            }
            if (!profile.owns(itemId)) {
                return Outcome.fail("Ban chua so huu vat pham nay.");
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE dbo.Accounts SET " + column + " = ? WHERE Username = ?")) {
                ps.setString(1, itemId);
                ps.setString(2, username);
                ps.executeUpdate();
            }
            CosmeticItem item = ShopCatalog.byId(itemId);
            return Outcome.success("Da trang bi \"" + item.displayName() + "\".", loadProfile(connection, username));
        } catch (SQLException exception) {
            return Outcome.fail("Loi CSDL khi trang bi: " + exception.getMessage());
        }
    }

    // ----------------------------------------------------------------- ket qua tran dau (Elo)

    @Override
    public void applyMatchResult(String usernameX, String usernameO, PlayerSymbol winner) {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                PlayerProfile px = loadProfileForUpdate(connection, usernameX);
                PlayerProfile po = loadProfileForUpdate(connection, usernameO);
                if (px == null || po == null) {
                    connection.rollback();
                    return;
                }
                AccountRules.Stat[] updated = AccountRules.applyMatch(
                        new AccountRules.Stat(px.score(), px.coins(), px.wins(), px.losses(), px.draws()),
                        new AccountRules.Stat(po.score(), po.coins(), po.wins(), po.losses(), po.draws()),
                        winner);
                writeStat(connection, usernameX, updated[0]);
                writeStat(connection, usernameO, updated[1]);
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) {
            System.err.println("Khong the cap nhat ket qua tran dau (SQL): " + exception.getMessage());
        }
    }

    private void writeStat(Connection connection, String username, AccountRules.Stat stat) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE dbo.Accounts SET Score = ?, Coins = ?, Wins = ?, Losses = ?, Draws = ? WHERE Username = ?")) {
            ps.setInt(1, stat.score());
            ps.setInt(2, stat.coins());
            ps.setInt(3, stat.wins());
            ps.setInt(4, stat.losses());
            ps.setInt(5, stat.draws());
            ps.setString(6, username);
            ps.executeUpdate();
        }
    }

    // ----------------------------------------------------------------- bang xep hang

    @Override
    public LeaderboardData leaderboard(String meUsername) {
        StringBuilder rows = new StringBuilder();
        int myRank = 0;
        try (Connection connection = open()) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT TOP (" + LEADERBOARD_LIMIT + ") "
                            + "ROW_NUMBER() OVER (ORDER BY Score DESC, Wins DESC, DisplayName) AS Rnk, "
                            + "DisplayName, Score, Wins, Losses FROM dbo.Accounts "
                            + "ORDER BY Score DESC, Wins DESC, DisplayName");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (rows.length() > 0) {
                        rows.append(';');
                    }
                    rows.append(rs.getInt("Rnk")).append('|')
                            .append(rs.getString("DisplayName")).append('|')
                            .append(rs.getInt("Score")).append('|')
                            .append(rs.getInt("Wins")).append('|')
                            .append(rs.getInt("Losses"));
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT Rnk FROM (SELECT Username, ROW_NUMBER() OVER "
                            + "(ORDER BY Score DESC, Wins DESC, DisplayName) AS Rnk FROM dbo.Accounts) t "
                            + "WHERE Username = ?")) {
                ps.setString(1, meUsername);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        myRank = rs.getInt("Rnk");
                    }
                }
            }
        } catch (SQLException exception) {
            System.err.println("Khong the doc bang xep hang (SQL): " + exception.getMessage());
        }
        return new LeaderboardData(rows.toString(), myRank);
    }

    // ----------------------------------------------------------------- tien ich

    private PlayerProfile loadProfile(Connection connection, String username) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT " + COLS + " FROM dbo.Accounts WHERE Username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? readProfile(rs) : null;
            }
        }
    }

    private PlayerProfile loadProfileForUpdate(Connection connection, String username) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT " + COLS + " FROM dbo.Accounts WITH (UPDLOCK, ROWLOCK) WHERE Username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? readProfile(rs) : null;
            }
        }
    }

    private PlayerProfile readProfile(ResultSet rs) throws SQLException {
        return new PlayerProfile(
                rs.getString("Username"),
                rs.getString("DisplayName"),
                rs.getInt("Score"),
                rs.getInt("Coins"),
                rs.getInt("Wins"),
                rs.getInt("Losses"),
                rs.getInt("Draws"),
                AccountRules.parseCsv(rs.getString("OwnedItems")),
                rs.getString("XSkin"),
                rs.getString("OSkin"),
                rs.getString("BoardSkin"));
    }

    private static boolean isDuplicateKey(SQLException exception) {
        int code = exception.getErrorCode();
        return code == 2627 || code == 2601 || "23000".equals(exception.getSQLState());
    }
}

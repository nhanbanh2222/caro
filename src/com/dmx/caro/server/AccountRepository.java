package com.dmx.caro.server;

import com.dmx.caro.common.crypto.PasswordHasher;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.shop.CosmeticItem;
import com.dmx.caro.common.shop.CosmeticType;
import com.dmx.caro.common.shop.ShopCatalog;
import com.dmx.caro.common.util.XmlSupport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Kho tai khoan ben server: nap/luu XML, dang ky, xac thuc, cua hang va tinh diem Elo.
 * Diem khoi diem cua moi nguoi choi la {@value #START_SCORE}.
 */
public final class AccountRepository implements AccountStore {
    private final Path accountsFile;
    private final Map<String, Account> accounts = new LinkedHashMap<>();
    private final Object lock = new Object();

    public AccountRepository(Path accountsFile) {
        this.accountsFile = accountsFile;
        load();
    }

    // ----------------------------------------------------------------- dang ky / dang nhap

    public Outcome register(String rawUsername, String rawPassword, String rawDisplayName) {
        synchronized (lock) {
            String username = AccountRules.sanitizeUsername(rawUsername);
            if (username == null) {
                return Outcome.fail("Ten dang nhap phai dai 3-16 ky tu chu, so hoac dau gach duoi.");
            }
            String passwordError = AccountRules.validatePassword(rawPassword);
            if (passwordError != null) {
                return Outcome.fail(passwordError);
            }
            if (accounts.containsKey(key(username))) {
                return Outcome.fail("Ten dang nhap nay da ton tai. Vui long chon ten khac.");
            }

            String displayName = AccountRules.sanitizeDisplayName(rawDisplayName);
            if (displayName == null) {
                displayName = username;
            }

            try {
                String salt = PasswordHasher.newSalt();
                String hash = PasswordHasher.hash(rawPassword, salt);
                Set<String> owned = new LinkedHashSet<>(AccountRules.parseCsv(ShopCatalog.defaultOwnedCsv()));
                Account account = new Account(
                        username,
                        displayName,
                        salt,
                        hash,
                        START_SCORE,
                        START_COINS,
                        0, 0, 0,
                        owned,
                        ShopCatalog.DEFAULT_X_SKIN,
                        ShopCatalog.DEFAULT_O_SKIN,
                        ShopCatalog.DEFAULT_BOARD_SKIN,
                        Instant.now().toString());
                accounts.put(key(username), account);
                save();
                return Outcome.success("Dang ky thanh cong. Chao mung " + displayName + "!", account.toProfile());
            } catch (GeneralSecurityException exception) {
                return Outcome.fail("Khong the tao tai khoan: " + exception.getMessage());
            }
        }
    }

    public Outcome authenticate(String rawUsername, String rawPassword) {
        synchronized (lock) {
            String username = rawUsername == null ? "" : rawUsername.trim();
            String password = rawPassword == null ? "" : rawPassword;
            Account account = accounts.get(key(username));
            try {
                if (account == null || !PasswordHasher.verify(password, account.salt(), account.passwordHash())) {
                    return Outcome.fail("Sai ten dang nhap hoac mat khau.");
                }
            } catch (GeneralSecurityException exception) {
                return Outcome.fail("Khong the kiem tra mat khau: " + exception.getMessage());
            }
            return Outcome.success("Chao mung tro lai, " + account.displayName() + "!", account.toProfile());
        }
    }

    public PlayerProfile profileOf(String username) {
        synchronized (lock) {
            Account account = accounts.get(key(username));
            return account == null ? null : account.toProfile();
        }
    }

    public String displayNameOf(String username) {
        synchronized (lock) {
            Account account = accounts.get(key(username));
            return account == null ? username : account.displayName();
        }
    }

    public int scoreOf(String username) {
        synchronized (lock) {
            Account account = accounts.get(key(username));
            return account == null ? START_SCORE : account.score();
        }
    }

    public String equippedSkin(String username, CosmeticType type) {
        synchronized (lock) {
            Account account = accounts.get(key(username));
            return account == null ? ShopCatalog.defaultFor(type) : account.equippedFor(type);
        }
    }

    // ----------------------------------------------------------------- cua hang

    public Outcome buy(String username, String itemId) {
        synchronized (lock) {
            Account account = accounts.get(key(username));
            if (account == null) {
                return Outcome.fail("Tai khoan khong ton tai.");
            }
            CosmeticItem item = ShopCatalog.byId(itemId);
            if (item == null) {
                return Outcome.fail("Vat pham khong ton tai.");
            }
            if (account.owns(itemId)) {
                return Outcome.fail("Ban da so huu vat pham nay.");
            }
            if (account.coins() < item.price()) {
                return Outcome.fail("Ban khong du xu (can " + item.price() + ", co " + account.coins() + ").");
            }
            account.addCoins(-item.price());
            account.grant(itemId);
            save();
            return Outcome.success("Da mua \"" + item.displayName() + "\".", account.toProfile());
        }
    }

    public Outcome equip(String username, CosmeticType type, String itemId) {
        synchronized (lock) {
            Account account = accounts.get(key(username));
            if (account == null) {
                return Outcome.fail("Tai khoan khong ton tai.");
            }
            if (type == null || !ShopCatalog.isValidForType(itemId, type)) {
                return Outcome.fail("Vat pham khong hop le voi o trang bi nay.");
            }
            if (!account.owns(itemId)) {
                return Outcome.fail("Ban chua so huu vat pham nay.");
            }
            account.equip(type, itemId);
            save();
            CosmeticItem item = ShopCatalog.byId(itemId);
            return Outcome.success("Da trang bi \"" + item.displayName() + "\".", account.toProfile());
        }
    }

    // ----------------------------------------------------------------- ket qua tran dau (Elo)

    /**
     * Cap nhat diem Elo, xu va thong ke cho hai nguoi choi sau khi tran dau ket thuc.
     * {@code winner} la null neu hoa.
     */
    public void applyMatchResult(String usernameX, String usernameO, PlayerSymbol winner) {
        synchronized (lock) {
            Account ax = accounts.get(key(usernameX));
            Account ao = accounts.get(key(usernameO));
            if (ax == null || ao == null) {
                return;
            }

            AccountRules.Stat[] updated = AccountRules.applyMatch(
                    new AccountRules.Stat(ax.score(), ax.coins(), ax.wins(), ax.losses(), ax.draws()),
                    new AccountRules.Stat(ao.score(), ao.coins(), ao.wins(), ao.losses(), ao.draws()),
                    winner);
            ax.apply(updated[0].score(), updated[0].coins(), updated[0].wins(), updated[0].losses(), updated[0].draws());
            ao.apply(updated[1].score(), updated[1].coins(), updated[1].wins(), updated[1].losses(), updated[1].draws());
            save();
        }
    }

    // ----------------------------------------------------------------- bang xep hang

    public LeaderboardData leaderboard(String meUsername) {
        synchronized (lock) {
            List<Account> ranked = new ArrayList<>(accounts.values());
            ranked.sort(Comparator
                    .comparingInt(Account::score).reversed()
                    .thenComparing(Comparator.comparingInt(Account::wins).reversed())
                    .thenComparing(Account::displayName, String.CASE_INSENSITIVE_ORDER));

            StringBuilder rows = new StringBuilder();
            int myRank = 0;
            for (int index = 0; index < ranked.size(); index++) {
                Account account = ranked.get(index);
                int rank = index + 1;
                if (account.username().equalsIgnoreCase(meUsername)) {
                    myRank = rank;
                }
                if (rank <= LEADERBOARD_LIMIT) {
                    if (rows.length() > 0) {
                        rows.append(';');
                    }
                    rows.append(rank).append('|')
                            .append(account.displayName()).append('|')
                            .append(account.score()).append('|')
                            .append(account.wins()).append('|')
                            .append(account.losses());
                }
            }
            return new LeaderboardData(rows.toString(), myRank);
        }
    }

    // ----------------------------------------------------------------- nap / luu XML

    private void load() {
        synchronized (lock) {
            if (!Files.exists(accountsFile)) {
                return;
            }
            try {
                Document document = XmlSupport.parse(accountsFile);
                Element root = document.getDocumentElement();
                boolean repaired = false;
                for (Element element : XmlSupport.children(root, "account")) {
                    Account account = readAccount(element);
                    if (account == null) {
                        continue;
                    }
                    // Bao dam luon so huu cac vat pham mac dinh va skin gan dang hop le.
                    for (String defaultId : AccountRules.parseCsv(ShopCatalog.defaultOwnedCsv())) {
                        if (!account.owns(defaultId)) {
                            account.grant(defaultId);
                            repaired = true;
                        }
                    }
                    repaired |= account.repairEquips();
                    accounts.put(key(account.username()), account);
                }
                if (repaired) {
                    save();
                }
            } catch (Exception exception) {
                System.err.println("Khong the nap tai khoan tu " + accountsFile + ": " + exception.getMessage());
            }
        }
    }

    private Account readAccount(Element element) {
        String username = element.getAttribute("username");
        if (username == null || username.isBlank()) {
            return null;
        }
        Set<String> owned = new LinkedHashSet<>(AccountRules.parseCsv(element.getAttribute("owned")));
        return new Account(
                username.trim(),
                attrOr(element, "displayName", username.trim()),
                element.getAttribute("salt"),
                element.getAttribute("hash"),
                attrInt(element, "score", START_SCORE),
                attrInt(element, "coins", START_COINS),
                attrInt(element, "wins", 0),
                attrInt(element, "losses", 0),
                attrInt(element, "draws", 0),
                owned,
                attrOr(element, "xSkin", ShopCatalog.DEFAULT_X_SKIN),
                attrOr(element, "oSkin", ShopCatalog.DEFAULT_O_SKIN),
                attrOr(element, "boardSkin", ShopCatalog.DEFAULT_BOARD_SKIN),
                attrOr(element, "createdAt", ""));
    }

    private void save() {
        try {
            Document document = XmlSupport.newDocument();
            Element root = document.createElement("accounts");
            document.appendChild(root);
            for (Account account : accounts.values()) {
                Element element = document.createElement("account");
                element.setAttribute("username", account.username());
                element.setAttribute("displayName", account.displayName());
                element.setAttribute("salt", account.salt());
                element.setAttribute("hash", account.passwordHash());
                element.setAttribute("score", String.valueOf(account.score()));
                element.setAttribute("coins", String.valueOf(account.coins()));
                element.setAttribute("wins", String.valueOf(account.wins()));
                element.setAttribute("losses", String.valueOf(account.losses()));
                element.setAttribute("draws", String.valueOf(account.draws()));
                element.setAttribute("owned", String.join(",", account.owned()));
                element.setAttribute("xSkin", account.xSkin());
                element.setAttribute("oSkin", account.oSkin());
                element.setAttribute("boardSkin", account.boardSkin());
                element.setAttribute("createdAt", account.createdAt());
                root.appendChild(element);
            }
            XmlSupport.write(document, accountsFile);
        } catch (IOException exception) {
            System.err.println("Khong the luu tai khoan vao " + accountsFile + ": " + exception.getMessage());
        }
    }

    // ----------------------------------------------------------------- tien ich

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }

    private static String attrOr(Element element, String name, String fallback) {
        String value = element.getAttribute(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static int attrInt(Element element, String name, int fallback) {
        try {
            String value = element.getAttribute(name);
            return value == null || value.isBlank() ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }
}

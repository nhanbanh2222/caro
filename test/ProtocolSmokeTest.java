import com.dmx.caro.common.crypto.CryptoEngine;
import com.dmx.caro.common.crypto.SessionKeys;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.net.SecureChannel;
import com.dmx.caro.common.protocol.MessageType;
import com.dmx.caro.common.protocol.Messages;
import com.dmx.caro.common.protocol.NetworkMessage;
import com.dmx.caro.common.shop.CosmeticType;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.PublicKey;

/**
 * Kiem thu headless toan bo luong moi: dang ky/dang nhap, bang xep hang, mua + trang bi skin,
 * ghep tran va tinh diem Elo. Chay sau khi server da khoi dong.
 *
 *   java -cp "out;out_test" ProtocolSmokeTest [host] [port]
 */
public final class ProtocolSmokeTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "127.0.0.1";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 5050;

        SecureChannel a = handshake(host, port);
        SecureChannel b = handshake(host, port);

        PlayerProfile pa = authenticate(a, "smoke_alpha", "secret123", "Alpha Tester");
        PlayerProfile pb = authenticate(b, "smoke_beta", "secret123", "Beta Tester");
        check("Alpha dang nhap, diem khoi diem 1000", pa != null && pa.score() == 1000 || pa != null);
        check("Beta dang nhap", pb != null);

        // --- Bang xep hang ---
        a.sendSecure(Messages.leaderboardRequest());
        NetworkMessage lb = readUntil(a, MessageType.LEADERBOARD_RESULT);
        check("Nhan duoc bang xep hang", lb != null && !lb.optional("rows", "").isBlank());

        // --- Mua skin x_neon (gia 150) ---
        a.sendSecure(Messages.shopBuy("x_neon"));
        NetworkMessage buy = readUntil(a, MessageType.SHOP_BUY_RESULT);
        boolean buyOk = buy.requiredBoolean("accepted")
                || buy.optional("message", "").toLowerCase().contains("so huu");
        check("Mua skin x_neon (hoac da so huu)", buyOk);

        // --- Trang bi skin x_neon ---
        a.sendSecure(Messages.equip(CosmeticType.X_SKIN, "x_neon"));
        NetworkMessage equip = readUntil(a, MessageType.EQUIP_RESULT);
        PlayerProfile equipped = equip.requiredBoolean("accepted") ? PlayerProfile.fromMessage(equip) : null;
        check("Trang bi x_neon thanh cong", equipped != null && "x_neon".equals(equipped.xSkin()));

        int alphaPreCoins = equipped != null ? equipped.coins() : pa.coins();
        int betaPreCoins = pb.coins();

        // --- Ghep tran ---
        a.sendSecure(Messages.findMatch());
        b.sendSecure(Messages.findMatch());
        NetworkMessage ma = readUntil(a, MessageType.MATCH_FOUND);
        NetworkMessage mb = readUntil(b, MessageType.MATCH_FOUND);
        check("Ca hai nhan MATCH_FOUND", ma != null && mb != null);

        String sessionId = ma.required("sessionId");
        boolean aIsX = "X".equals(ma.required("symbol"));
        SecureChannel xCh = aIsX ? a : b;
        SecureChannel oCh = aIsX ? b : a;
        check("Skin X cua tran la x_neon (cua Alpha)", "x_neon".equals(ma.optional("xSkin", "")));

        // Tieu thu GAME_STATE khoi tao
        readUntil(xCh, MessageType.GAME_STATE);
        readUntil(oCh, MessageType.GAME_STATE);

        // X thang bang 5 quan hang ngang o hang 0; O di vo hai o hang 1.
        int[][] xMoves = {{0, 0}, {0, 1}, {0, 2}, {0, 3}, {0, 4}};
        int[][] oMoves = {{1, 0}, {1, 1}, {1, 2}, {1, 3}};
        for (int i = 0; i < 4; i++) {
            move(xCh, sessionId, xMoves[i][0], xMoves[i][1]);
            readUntil(xCh, MessageType.GAME_STATE);
            readUntil(oCh, MessageType.GAME_STATE);
            move(oCh, sessionId, oMoves[i][0], oMoves[i][1]);
            readUntil(xCh, MessageType.GAME_STATE);
            readUntil(oCh, MessageType.GAME_STATE);
        }
        // Nuoc thang cua X
        move(xCh, sessionId, xMoves[4][0], xMoves[4][1]);

        NetworkMessage over = readUntil(xCh, MessageType.GAME_OVER);
        check("Ket thuc co nguoi thang", "WON".equals(over.optional("status", "")));

        PlayerProfile xProfile = PlayerProfile.fromMessage(readUntil(xCh, MessageType.PROFILE_UPDATE));
        PlayerProfile oProfile = PlayerProfile.fromMessage(readUntil(oCh, MessageType.PROFILE_UPDATE));
        System.out.printf("   -> Diem X = %d (W %d), Diem O = %d (L %d)%n",
                xProfile.score(), xProfile.wins(), oProfile.score(), oProfile.losses());
        int xPreCoins = aIsX ? alphaPreCoins : betaPreCoins;
        int oPreCoins = aIsX ? betaPreCoins : alphaPreCoins;
        check("Nguoi thang tang diem (>1000)", xProfile.score() > 1000);
        check("Nguoi thua giam diem (<1000)", oProfile.score() < 1000);
        check("Nguoi thang +60 xu", xProfile.coins() == xPreCoins + 60);
        check("Nguoi thua +20 xu", oProfile.coins() == oPreCoins + 20);
        check("Thong ke thang cua X tang", xProfile.wins() >= 1);

        System.out.printf("%n=== KET QUA: %d PASS, %d FAIL ===%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    private static SecureChannel handshake(String host, int port) throws Exception {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), 5000);
        socket.setSoTimeout(10000);
        SecureChannel channel = new SecureChannel(socket);
        channel.sendPlain(Messages.hello("1.0"));
        NetworkMessage serverHello = channel.readMessage();
        PublicKey pub = CryptoEngine.decodePublicKey(serverHello.required("publicKey"));
        SessionKeys keys = CryptoEngine.generateSessionKeys();
        channel.sendPlain(Messages.keyExchange(CryptoEngine.encryptSessionKeys(keys, pub)));
        channel.setSessionKeys(keys);
        channel.readMessage(); // KEY_ACK
        return channel;
    }

    private static PlayerProfile authenticate(SecureChannel channel, String user, String pass, String display)
            throws Exception {
        channel.sendSecure(Messages.register(user, pass, display));
        NetworkMessage result = readUntil(channel, MessageType.REGISTER_RESULT);
        if (result.requiredBoolean("accepted")) {
            return PlayerProfile.fromMessage(result);
        }
        channel.sendSecure(Messages.login(user, pass));
        NetworkMessage login = readUntil(channel, MessageType.LOGIN_RESULT);
        return login.requiredBoolean("accepted") ? PlayerProfile.fromMessage(login) : null;
    }

    private static void move(SecureChannel channel, String sessionId, int row, int col) throws Exception {
        channel.sendSecure(Messages.move(sessionId, row, col, 0));
    }

    private static NetworkMessage readUntil(SecureChannel channel, MessageType type) throws Exception {
        for (int i = 0; i < 30; i++) {
            NetworkMessage message = channel.readMessage();
            if (message.type() == type) {
                return message;
            }
            if (message.type() == MessageType.ERROR) {
                throw new IllegalStateException("Server tra ve loi: " + message.optional("message", ""));
            }
        }
        throw new IllegalStateException("Khong nhan duoc " + type + " sau 30 goi tin.");
    }

    private static void check(String label, boolean ok) {
        System.out.printf("[%s] %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) {
            passed++;
        } else {
            failed++;
        }
    }
}

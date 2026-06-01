import com.dmx.caro.client.controller.ClientEventListener;
import com.dmx.caro.client.model.ChatLine;
import com.dmx.caro.client.model.LeaderboardEntry;
import com.dmx.caro.client.net.ClientConnection;
import com.dmx.caro.common.config.AppConfig;
import com.dmx.caro.common.model.GameSnapshot;
import com.dmx.caro.common.model.PlayerProfile;
import com.dmx.caro.common.model.PlayerSymbol;
import com.dmx.caro.common.shop.CosmeticType;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Kiem thu tang mang phia client (ClientConnection + vong doc bat dong bo + callback)
 * ma giao dien Swing dua vao: dang ky/dang nhap, bang xep hang, mua + trang bi skin.
 */
public final class ClientStackTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load(Path.of("config", "app-config.xml"));
        Recorder rec = new Recorder();
        ClientConnection conn = new ClientConnection(config, rec);

        conn.connect(config.serverHost(), config.serverPort());
        check("onConnected duoc goi", rec.connectLatch.await(5, TimeUnit.SECONDS));

        conn.register("smoke_gamma", "secret123", "Gamma Tester");
        check("Nhan ket qua xac thuc", rec.authLatch.await(5, TimeUnit.SECONDS));
        check("Dang ky hoac dang nhap thanh cong", rec.authProfile != null);

        conn.requestLeaderboard();
        check("Nhan bang xep hang qua callback", rec.lbLatch.await(5, TimeUnit.SECONDS));
        System.out.printf("   -> Bang xep hang co %d dong, hang cua toi: %d%n", rec.lbCount, rec.myRank);

        conn.buyItem("o_neon");
        check("Nhan ket qua mua hang", rec.shopLatch.await(5, TimeUnit.SECONDS));
        check("Mua o_neon (hoac da so huu)",
                rec.shopAccepted || (rec.shopMsg != null && rec.shopMsg.toLowerCase().contains("so huu")));

        conn.equipItem(CosmeticType.O_SKIN, "o_neon");
        check("Nhan ket qua trang bi", rec.equipLatch.await(5, TimeUnit.SECONDS));
        check("Trang bi o_neon thanh cong",
                rec.equipProfile != null && "o_neon".equals(rec.equipProfile.oSkin()));

        conn.close();
        System.out.printf("%n=== KET QUA: %d PASS, %d FAIL ===%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void check(String label, boolean ok) {
        System.out.printf("[%s] %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) {
            passed++;
        } else {
            failed++;
        }
    }

    /** Ghi lai cac su kien tu vong doc bat dong bo de luong chinh kiem tra. */
    private static final class Recorder implements ClientEventListener {
        final CountDownLatch connectLatch = new CountDownLatch(1);
        final CountDownLatch authLatch = new CountDownLatch(1);
        final CountDownLatch lbLatch = new CountDownLatch(1);
        final CountDownLatch shopLatch = new CountDownLatch(1);
        final CountDownLatch equipLatch = new CountDownLatch(1);
        volatile PlayerProfile authProfile;
        volatile int lbCount;
        volatile int myRank;
        volatile boolean shopAccepted;
        volatile String shopMsg;
        volatile PlayerProfile equipProfile;

        @Override
        public void onConnected(int boardSize, int winLength, int maxChatLength) {
            connectLatch.countDown();
        }

        @Override
        public void onAuthResult(boolean accepted, String message, PlayerProfile profile, boolean wasRegister) {
            if (accepted) {
                authProfile = profile;
            }
            authLatch.countDown();
        }

        @Override
        public void onProfileUpdate(PlayerProfile profile) {
        }

        @Override
        public void onLeaderboard(List<LeaderboardEntry> entries, int myRank) {
            this.lbCount = entries.size();
            this.myRank = myRank;
            lbLatch.countDown();
        }

        @Override
        public void onShopResult(boolean accepted, String message, PlayerProfile profile) {
            shopAccepted = accepted;
            shopMsg = message;
            shopLatch.countDown();
        }

        @Override
        public void onEquipResult(boolean accepted, String message, PlayerProfile profile) {
            if (accepted) {
                equipProfile = profile;
            }
            equipLatch.countDown();
        }

        @Override
        public void onRematchQueued(String message) {
        }

        @Override
        public void onMatchFound(String opponent, int opponentScore, String sessionId,
                PlayerSymbol mySymbol, int boardSize, int winLength, String xSkin, String oSkin) {
        }

        @Override
        public void onGameSnapshot(GameSnapshot snapshot, String statusMessage) {
        }

        @Override
        public void onChat(ChatLine line) {
        }

        @Override
        public void onError(String message) {
            System.out.println("   (error callback) " + message);
        }

        @Override
        public void onDisconnected(String message) {
        }
    }
}

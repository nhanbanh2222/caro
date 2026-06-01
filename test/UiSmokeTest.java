import com.dmx.caro.client.model.ClientGameModel;
import com.dmx.caro.client.model.LeaderboardEntry;
import com.dmx.caro.client.view.MainWindow;
import com.dmx.caro.common.model.PlayerProfile;
import java.util.List;
import javax.swing.SwingUtilities;

/**
 * Smoke test giao dien: dung MainWindow voi mot ho so gia, chay cac bo dung UI dong
 * (cua hang, bang xep hang, sanh, tran dau) de bat ngoai le runtime trong khi ve.
 * Khong can server.
 */
public final class UiSmokeTest {
    private static volatile Throwable failure;

    public static void main(String[] args) throws Exception {
        ClientGameModel model = new ClientGameModel();
        model.setProfile(new PlayerProfile(
                "ui_tester", "UI Tester", 1234, 520, 7, 3, 1,
                List.of("x_classic", "o_classic", "board_wood", "x_neon", "o_gem", "board_dark"),
                "x_neon", "o_gem", "board_dark"));

        List<LeaderboardEntry> entries = List.of(
                new LeaderboardEntry(1, "Alice", 1400, 20, 4),
                new LeaderboardEntry(2, "UI Tester", 1234, 7, 3),
                new LeaderboardEntry(3, "Bob", 1100, 9, 8));

        SwingUtilities.invokeAndWait(() -> {
            try {
                MainWindow window = new MainWindow(model);
                window.onAuthenticated();
                window.showLobby();                 // dung shop + ho so
                window.refreshProfileAndShop();      // dung lai shop (đủ xu/đã sở hữu/đang dùng)
                window.refreshLeaderboard(entries, 2);
                window.showWaiting();
                window.showMatch();                  // chuyen sang ban co
                window.refresh();
                window.setSize(1220, 820);
                window.setVisible(true);
            } catch (Throwable t) {
                failure = t;
            }
        });

        // Cho mot vai chu ky ve de bat ngoai le trong paintComponent (ban co + icon skin).
        Thread.sleep(1200);

        SwingUtilities.invokeAndWait(() -> { /* dam bao EDT da xu ly xong */ });

        if (failure != null) {
            System.out.println("[FAIL] Giao dien nem ngoai le:");
            failure.printStackTrace(System.out);
            System.exit(1);
        }
        System.out.println("[PASS] Dung va ve thanh cong toan bo man hinh (sanh, cua hang, BXH, ban co).");
        System.exit(0);
    }
}

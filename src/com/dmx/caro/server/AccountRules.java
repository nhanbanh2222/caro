package com.dmx.caro.server;

import com.dmx.caro.common.model.PlayerSymbol;
import java.util.ArrayList;
import java.util.List;

/**
 * Quy tac dung chung cho moi noi luu tru tai khoan: kiem tra hop le ten/mat khau,
 * va tinh diem Elo + xu + thong ke sau tran dau. Tranh trung lap giua XML va SQL.
 */
final class AccountRules {
    private AccountRules() {
    }

    /** Thong so cua mot nguoi choi (diem, xu, thang/thua/hoa). */
    record Stat(int score, int coins, int wins, int losses, int draws) {
    }

    /**
     * Tinh thong so moi cho hai nguoi choi sau tran dau theo Elo.
     * {@code winner} la null neu hoa. Tra ve [moi cua X, moi cua O].
     */
    static Stat[] applyMatch(Stat x, Stat o, PlayerSymbol winner) {
        double scoreX = winner == null ? 0.5 : (winner == PlayerSymbol.X ? 1.0 : 0.0);
        double scoreO = 1.0 - scoreX;
        double expectedX = 1.0 / (1.0 + Math.pow(10.0, (o.score() - x.score()) / 400.0));
        double expectedO = 1.0 - expectedX;

        int newScoreX = Math.max(0, (int) Math.round(x.score() + AccountStore.ELO_K * (scoreX - expectedX)));
        int newScoreO = Math.max(0, (int) Math.round(o.score() + AccountStore.ELO_K * (scoreO - expectedO)));

        int coinsX = x.coins();
        int coinsO = o.coins();
        int winsX = x.wins();
        int lossesX = x.losses();
        int drawsX = x.draws();
        int winsO = o.wins();
        int lossesO = o.losses();
        int drawsO = o.draws();

        if (winner == null) {
            drawsX++;
            drawsO++;
            coinsX += AccountStore.DRAW_COINS;
            coinsO += AccountStore.DRAW_COINS;
        } else if (winner == PlayerSymbol.X) {
            winsX++;
            lossesO++;
            coinsX += AccountStore.WIN_COINS;
            coinsO += AccountStore.LOSS_COINS;
        } else {
            winsO++;
            lossesX++;
            coinsO += AccountStore.WIN_COINS;
            coinsX += AccountStore.LOSS_COINS;
        }

        return new Stat[] {
                new Stat(newScoreX, coinsX, winsX, lossesX, drawsX),
                new Stat(newScoreO, coinsO, winsO, lossesO, drawsO)
        };
    }

    static String sanitizeUsername(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.matches("[A-Za-z0-9_]{3,16}") ? normalized : null;
    }

    /** Tra ve thong bao loi neu mat khau khong hop le, hoac null neu hop le. */
    static String validatePassword(String password) {
        if (password == null || password.length() < 4) {
            return "Mat khau phai co it nhat 4 ky tu.";
        }
        if (password.length() > 64) {
            return "Mat khau khong duoc dai qua 64 ky tu.";
        }
        return null;
    }

    static String sanitizeDisplayName(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replaceAll("[\\p{Cntrl};|]", " ").trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) {
            return null;
        }
        return cleaned.length() > 20 ? cleaned.substring(0, 20).trim() : cleaned;
    }

    static List<String> parseCsv(String csv) {
        List<String> result = new ArrayList<>();
        if (csv == null || csv.isBlank()) {
            return result;
        }
        for (String token : csv.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }
}

package com.dmx.caro.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Bam mat khau bang PBKDF2-HMAC-SHA256 voi salt ngau nhien cho moi tai khoan.
 * Khong bao gio luu mat khau dang ro tren server.
 */
public final class PasswordHasher {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final int ITERATIONS = 120_000;

    private PasswordHasher() {
    }

    /** Sinh salt ngau nhien duoi dang Base64. */
    public static String newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** Tinh hash Base64 cua mat khau voi salt da cho. */
    public static String hash(String password, String saltBase64) throws GeneralSecurityException {
        byte[] salt = Base64.getDecoder().decode(saltBase64);
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS);
        try {
            byte[] hash = SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } finally {
            spec.clearPassword();
        }
    }

    /** So sanh hang so thoi gian de tranh ro ri thong tin qua thoi gian phan hoi. */
    public static boolean verify(String password, String saltBase64, String expectedHashBase64)
            throws GeneralSecurityException {
        String actual = hash(password, saltBase64);
        return MessageDigest.isEqual(
                actual.getBytes(StandardCharsets.UTF_8),
                expectedHashBase64.getBytes(StandardCharsets.UTF_8));
    }
}

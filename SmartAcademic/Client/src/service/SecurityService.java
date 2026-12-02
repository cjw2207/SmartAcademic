package service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/** Passwords are never stored in clear text. PBKDF2-HMAC-SHA256, random salt. */
public final class SecurityService {
    private static final SecureRandom RNG = new SecureRandom();
    private static final int ITERATIONS = 310_000;
    private static final int KEY_BITS = 256;
    private SecurityService() {}

    public static String hash(char[] password) {
        validatePassword(password);
        byte[] salt = new byte[16]; RNG.nextBytes(salt);
        byte[] derived = derive(password, salt, ITERATIONS);
        return "pbkdf2-sha256$" + ITERATIONS + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(derived);
    }
    public static boolean verify(char[] password, String stored) {
        if(password==null || stored==null)return false;
        try {
            String[] parts = stored.split("\\$");
            if (parts.length != 4 || !"pbkdf2-sha256".equals(parts[0])) return false;
            int rounds = Integer.parseInt(parts[1]);
            if (rounds < 100_000 || rounds > 2_000_000) return false;
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            if (salt.length != 16 || expected.length != 32) return false;
            byte[] actual = derive(password, salt, rounds);
            boolean matches = MessageDigest.isEqual(expected, actual);
            Arrays.fill(actual, (byte)0);
            return matches;
        } catch (RuntimeException ex) { return false; }
    }
    public static void validatePassword(char[] password) {
        if (password == null || password.length < 12 || password.length > 128) throw new IllegalArgumentException("비밀번호는 12~128자여야 합니다. / Password must be 12–128 characters.");
    }
    private static byte[] derive(char[] password, byte[] salt, int rounds) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, rounds, KEY_BITS);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (Exception ex) { throw new IllegalStateException("PBKDF2 unavailable", ex); }
        finally { spec.clearPassword(); }
    }
}

package com.quizapp.service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

// Turns a password into a salted PBKDF2 hash, and checks a typed password against it.
// Only Java's built-in crypto (javax.crypto): no extra library.
// Stored as one line:  pbkdf2-sha256$<iterations>$<salt in Base64>$<hash in Base64>
// The password itself is never stored, so someone who copies the file still doesn't know it.
public final class PasswordHasher {

    static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    static final String PREFIX = "pbkdf2-sha256";
    public static final int DEFAULT_ITERATIONS = 600_000;   // OWASP's advice for PBKDF2-SHA256: slow on purpose
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;

    private static final SecureRandom RANDOM = new SecureRandom();   // unpredictable random numbers, for salts

    private final int iterations;

    public PasswordHasher() {
        this(DEFAULT_ITERATIONS);
    }

    // Tests use fewer iterations so they run fast; the stored line remembers the number used.
    public PasswordHasher(int iterations) {
        this.iterations = iterations;
    }

    // New random salt every time, so the same password gives a different line each time.
    public String hash(char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(password, salt, iterations);
        Base64.Encoder b64 = Base64.getEncoder();
        return PREFIX + "$" + iterations + "$" + b64.encodeToString(salt) + "$" + b64.encodeToString(hash);
    }

    // Repeats the same calculation with the stored salt and iterations and compares the results.
    // A damaged or unknown line simply means "wrong password", never a crash.
    public boolean matches(char[] password, String stored) {
        if (stored == null) {
            return false;
        }
        String[] parts = stored.trim().split("\\$");
        if (parts.length != 4 || !parts[0].equals(PREFIX)) {
            return false;
        }
        try {
            int storedIterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            if (storedIterations < 1 || salt.length == 0 || expected.length == 0) {
                return false;
            }
            byte[] actual = pbkdf2(password, salt, storedIterations);
            // isEqual takes the same time however many bytes match, so timing gives no hints
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {   // not a number, or not valid Base64
            return false;
        }
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 is not available in this Java", e);
        } finally {
            spec.clearPassword();   // wipe the copy of the password from memory
        }
    }
}

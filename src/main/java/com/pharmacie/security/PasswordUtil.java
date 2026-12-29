package com.pharmacie.security;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.regex.Pattern;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import org.mindrot.jbcrypt.BCrypt;

public class PasswordUtil {

    private static final int WORK_FACTOR = 12;
    private static final Pattern BCRYPT_HASH =
        Pattern.compile("\\$2a\\$(?:0[4-9]|1[0-6])\\$[./A-Za-z0-9]{53}");
    private static final String LEGACY_PREFIX = "pbkdf2_sha256$";
    private static final int LEGACY_ITERATIONS = 600_000;
    private static final int LEGACY_KEY_BITS = 256;

    // Hash a password
    public static String hash(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Le mot de passe ne peut pas être vide.");
        }
        return BCrypt.hashpw(
            password,
            BCrypt.gensalt(WORK_FACTOR)
        );
    }

    // Verify a password
    public static boolean verify(String password, String hashedPassword) {
        if (password == null || hashedPassword == null) {
            return false;
        }
        if (hashedPassword.startsWith(LEGACY_PREFIX)) {
            return verifyLegacy(password, hashedPassword);
        }
        if (!BCRYPT_HASH.matcher(hashedPassword).matches()) {
            return false;
        }
        try {
            return BCrypt.checkpw(password, hashedPassword);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static boolean verifyLegacy(String password, String hashedPassword) {
        String[] parts = hashedPassword.split("\\$", -1);
        if (parts.length != 4 || !Integer.toString(LEGACY_ITERATIONS).equals(parts[1])) {
            return false;
        }

        try {
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[2]);
            byte[] expected = decoder.decode(parts[3]);
            if (salt.length == 0 || expected.length != LEGACY_KEY_BITS / Byte.SIZE) {
                return false;
            }

            PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(), salt, LEGACY_ITERATIONS, LEGACY_KEY_BITS);
            try {
                byte[] actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
                return MessageDigest.isEqual(expected, actual);
            } finally {
                spec.clearPassword();
            }
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            return false;
        }
    }
}

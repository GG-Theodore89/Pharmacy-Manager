package com.pharmacie.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * Génère, formate, normalise, hache (SHA-256) et vérifie en temps constant
 * les codes de récupération administrateur à haute entropie (160 bits).
 */
public final class RecoveryCodeUtil {

    public static final int ENTROPY_BYTES = 20; // 160 bits
    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final String HASH_PREFIX = "sha256$";
    private static final int GROUP_SIZE = 4;
    private static final int RAW_CODE_LENGTH = 32; // 160 bits / 5 bits per Base32 char
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private RecoveryCodeUtil() {
    }

    /**
     * Génère un code de récupération unique de 160 bits d'entropie,
     * formaté par groupes de 4 caractères Base32 séparés par des tirets.
     */
    public static String generer() {
        byte[] bytes = new byte[ENTROPY_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return formater(encoderBase32(bytes));
    }

    /**
     * Normalise un code saisi par l'utilisateur (suppression des espaces et tirets, majuscules).
     */
    public static String normaliser(String code) {
        if (code == null) {
            return null;
        }
        String nettoye = code.replace("-", "").replace(" ", "").trim().toUpperCase(Locale.ROOT);
        if (nettoye.isEmpty()) {
            return null;
        }
        return nettoye;
    }

    /**
     * Calcule le hash SHA-256 (préfixé {@code sha256$}) du code normalisé.
     */
    public static String hacher(String code) {
        String normalise = normaliser(code);
        if (normalise == null || normalise.length() != RAW_CODE_LENGTH) {
            throw new IllegalArgumentException("Le format du code de récupération est invalide.");
        }
        for (int i = 0; i < normalise.length(); i++) {
            if (BASE32_ALPHABET.indexOf(normalise.charAt(i)) < 0) {
                throw new IllegalArgumentException("Le format du code de récupération est invalide.");
            }
        }
        return HASH_PREFIX + sha256Hex(normalise);
    }

    /**
     * Vérifie en temps constant si le code fourni correspond au hash SHA-256 stocké.
     */
    public static boolean verifier(String code, String storedHash) {
        if (storedHash == null || !storedHash.startsWith(HASH_PREFIX)) {
            return false;
        }
        String normalise = normaliser(code);
        if (normalise == null || normalise.length() != RAW_CODE_LENGTH) {
            return false;
        }
        for (int i = 0; i < normalise.length(); i++) {
            if (BASE32_ALPHABET.indexOf(normalise.charAt(i)) < 0) {
                return false;
            }
        }
        byte[] attendu = storedHash.substring(HASH_PREFIX.length()).getBytes(StandardCharsets.US_ASCII);
        byte[] calcule = sha256Hex(normalise).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(attendu, calcule);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.US_ASCII));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >>> 4) & 0x0F, 16));
                hex.append(Character.forDigit(b & 0x0F, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Algorithme SHA-256 indisponible.", exception);
        }
    }

    private static String encoderBase32(byte[] data) {
        StringBuilder resultat = new StringBuilder(RAW_CODE_LENGTH);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                resultat.append(BASE32_ALPHABET.charAt((buffer >>> (bitsLeft - 5)) & 0x1F));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            resultat.append(BASE32_ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1F));
        }
        return resultat.toString();
    }

    private static String formater(String brut) {
        StringBuilder formate = new StringBuilder(brut.length() + (brut.length() / GROUP_SIZE));
        for (int i = 0; i < brut.length(); i++) {
            if (i > 0 && i % GROUP_SIZE == 0) {
                formate.append('-');
            }
            formate.append(brut.charAt(i));
        }
        return formate.toString();
    }
}

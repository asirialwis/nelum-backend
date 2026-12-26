package lk.nelum.banking.platform.crypto;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** AES-256-GCM with a fresh random 96-bit IV per call. Output layout: {@code IV || ciphertext || tag}. */
final class AesGcm {

    static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private AesGcm() {
    }

    static byte[] newKey() {
        return randomBytes(KEY_BYTES);
    }

    static byte[] encrypt(byte[] key, byte[] plaintext, byte[] aad) {
        try {
            byte[] iv = randomBytes(IV_BYTES);
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, key, iv, 0, aad).doFinal(plaintext);
            return ByteBuffer.allocate(iv.length + sealed.length).put(iv).put(sealed).array();
        } catch (GeneralSecurityException e) {
            throw new CryptoException("Encryption failed", e);
        }
    }

    static byte[] decrypt(byte[] key, byte[] ivAndCiphertext, byte[] aad) {
        if (ivAndCiphertext.length < IV_BYTES + TAG_BITS / 8) {
            throw new CryptoException("Ciphertext is too short", null);
        }
        try {
            return cipher(Cipher.DECRYPT_MODE, key, ivAndCiphertext, 0, aad)
                    .doFinal(ivAndCiphertext, IV_BYTES, ivAndCiphertext.length - IV_BYTES);
        } catch (GeneralSecurityException e) {
            // Wrong key, wrong context or tampering. Deliberately not distinguished.
            throw new CryptoException("Decryption failed", e);
        }
    }

    private static Cipher cipher(int mode, byte[] key, byte[] ivSource, int ivOffset, byte[] aad)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"),
                new GCMParameterSpec(TAG_BITS, ivSource, ivOffset, IV_BYTES));
        cipher.updateAAD(aad);
        return cipher;
    }

    private static byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        RANDOM.nextBytes(bytes);
        return bytes;
    }
}

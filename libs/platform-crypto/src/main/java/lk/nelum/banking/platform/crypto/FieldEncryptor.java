package lk.nelum.banking.platform.crypto;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

/**
 * Envelope encryption for single database columns.
 *
 * <p>Each value gets its own random DEK (AES-256-GCM); the DEK is stored wrapped by the KEK:
 * {@code v1.<keyId>.<wrappedDek>.<iv+ciphertext+tag>}. Rotating the KEK therefore only means
 * re-wrapping DEKs, and old rows stay readable for as long as the old KEK is configured.
 *
 * <p>The {@code context} (for example {@code customer.nic}) is authenticated but not stored, so a
 * ciphertext copied into a different column will not decrypt.
 */
public class FieldEncryptor {

    private static final String VERSION = "v1";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final KeyWrapper keyWrapper;

    public FieldEncryptor(KeyWrapper keyWrapper) {
        this.keyWrapper = keyWrapper;
    }

    public String encrypt(String plaintext, String context) {
        if (plaintext == null) {
            return null;
        }
        String keyId = keyWrapper.activeKeyId();
        byte[] dek = AesGcm.newKey();
        try {
            byte[] sealed = AesGcm.encrypt(dek, plaintext.getBytes(StandardCharsets.UTF_8), aad(context));
            return String.join(".", VERSION, keyId,
                    ENCODER.encodeToString(keyWrapper.wrap(keyId, dek)), ENCODER.encodeToString(sealed));
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    public String decrypt(String stored, String context) {
        if (stored == null) {
            return null;
        }
        String[] parts = stored.split("\\.");
        if (parts.length != 4 || !VERSION.equals(parts[0])) {
            throw new CryptoException("Unsupported ciphertext format", null);
        }
        byte[] dek = keyWrapper.unwrap(parts[1], DECODER.decode(parts[2]));
        try {
            return new String(AesGcm.decrypt(dek, DECODER.decode(parts[3]), aad(context)), StandardCharsets.UTF_8);
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    private static byte[] aad(String context) {
        return (VERSION + ":" + context).getBytes(StandardCharsets.UTF_8);
    }
}

package lk.nelum.banking.platform.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Keyed hash (HMAC-SHA-256) that makes an encrypted column searchable and unique.
 *
 * <p>A plain hash would not do: a NIC has so few possible values that hashes could be reversed by
 * trying them all. The HMAC key is separate from the encryption keys.
 */
public class BlindIndex {

    private final byte[] key;

    public BlindIndex(byte[] key) {
        if (key.length < 32) {
            throw new IllegalArgumentException("Blind index key must be at least 32 bytes");
        }
        this.key = key.clone();
    }

    public String of(String value, String context) {
        String normalised = value.strip().toUpperCase(Locale.ROOT);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return HexFormat.of().formatHex(
                    mac.doFinal((context + ":" + normalised).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new CryptoException("HMAC failed", e);
        }
    }
}

package lk.nelum.banking.platform.crypto;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Development KEK store: keys come from configuration. Replace with an HSM/KMS client in production. */
public class LocalKeyWrapper implements KeyWrapper {

    private final String activeKeyId;
    private final Map<String, byte[]> keys;

    public LocalKeyWrapper(String activeKeyId, Map<String, byte[]> keys) {
        if (!keys.containsKey(activeKeyId)) {
            throw new IllegalArgumentException("No key configured for active key id '" + activeKeyId + "'");
        }
        keys.forEach((id, key) -> {
            if (key.length != AesGcm.KEY_BYTES) {
                throw new IllegalArgumentException("Key '" + id + "' must be 32 bytes (AES-256)");
            }
        });
        this.activeKeyId = activeKeyId;
        this.keys = Map.copyOf(keys);
    }

    @Override
    public String activeKeyId() {
        return activeKeyId;
    }

    @Override
    public byte[] wrap(String keyId, byte[] dek) {
        return AesGcm.encrypt(key(keyId), dek, aad(keyId));
    }

    @Override
    public byte[] unwrap(String keyId, byte[] wrappedDek) {
        return AesGcm.decrypt(key(keyId), wrappedDek, aad(keyId));
    }

    private byte[] key(String keyId) {
        byte[] key = keys.get(keyId);
        if (key == null) {
            throw new CryptoException("Unknown key id", null);
        }
        return key;
    }

    private static byte[] aad(String keyId) {
        return ("dek:" + keyId).getBytes(StandardCharsets.UTF_8);
    }
}

package lk.nelum.banking.platform.crypto;

/**
 * Protects data-encryption keys (DEKs) with a key-encryption key (KEK) that callers never see.
 *
 * <p>{@link LocalKeyWrapper} holds the KEK in memory and is meant for development. In production
 * implement this interface against an HSM, a cloud KMS or Vault Transit; nothing else has to change.
 */
public interface KeyWrapper {

    /** Id of the KEK that new data is encrypted under. Stored next to every ciphertext. */
    String activeKeyId();

    byte[] wrap(String keyId, byte[] dek);

    byte[] unwrap(String keyId, byte[] wrappedDek);
}

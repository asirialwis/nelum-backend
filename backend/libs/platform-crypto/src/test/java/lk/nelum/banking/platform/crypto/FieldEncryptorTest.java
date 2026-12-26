package lk.nelum.banking.platform.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class FieldEncryptorTest {

    private static final String NIC = "199012345678";
    private final byte[] k1 = AesGcm.newKey();
    private final byte[] k2 = AesGcm.newKey();
    private final FieldEncryptor encryptor = new FieldEncryptor(new LocalKeyWrapper("k1", Map.of("k1", k1)));

    @Test
    void roundTripsUnicode() {
        String name = "අසිරි / அசிரி";
        assertThat(encryptor.decrypt(encryptor.encrypt(name, "customer.name"), "customer.name")).isEqualTo(name);
    }

    @Test
    void sameValueNeverProducesTheSameCiphertext() {
        assertThat(encryptor.encrypt(NIC, "customer.nic")).isNotEqualTo(encryptor.encrypt(NIC, "customer.nic"));
    }

    @Test
    void ciphertextCannotBeMovedToAnotherColumn() {
        String stored = encryptor.encrypt(NIC, "customer.nic");
        assertThatThrownBy(() -> encryptor.decrypt(stored, "customer.phone")).isInstanceOf(CryptoException.class);
    }

    @Test
    void tamperingIsDetected() {
        String stored = encryptor.encrypt(NIC, "customer.nic");
        int i = stored.lastIndexOf('.') + 20;
        char flipped = stored.charAt(i) == 'A' ? 'B' : 'A';
        String tampered = stored.substring(0, i) + flipped + stored.substring(i + 1);
        assertThatThrownBy(() -> encryptor.decrypt(tampered, "customer.nic")).isInstanceOf(CryptoException.class);
    }

    @Test
    void rotationKeepsOldDataReadableAndEncryptsNewDataWithTheNewKey() {
        String old = encryptor.encrypt(NIC, "customer.nic");
        FieldEncryptor rotated = new FieldEncryptor(new LocalKeyWrapper("k2", Map.of("k1", k1, "k2", k2)));

        assertThat(rotated.decrypt(old, "customer.nic")).isEqualTo(NIC);
        assertThat(rotated.encrypt(NIC, "customer.nic")).startsWith("v1.k2.");
    }

    @Test
    void blindIndexIsStableNormalisedAndContextBound() {
        BlindIndex index = new BlindIndex(k1);
        assertThat(index.of(" 901234567v", "nic")).isEqualTo(index.of("901234567V", "nic")).hasSize(64);
        assertThat(index.of("901234567V", "nic")).isNotEqualTo(index.of("901234567V", "email"));
    }
}

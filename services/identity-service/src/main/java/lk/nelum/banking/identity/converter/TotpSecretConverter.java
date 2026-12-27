package lk.nelum.banking.identity.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lk.nelum.banking.platform.crypto.FieldEncryptor;
import org.springframework.stereotype.Component;

@Component
@Converter
public class TotpSecretConverter implements AttributeConverter<String, String> {

    private static final String CONTEXT = "user.totp-secret";
    private final FieldEncryptor encryptor;

    public TotpSecretConverter(FieldEncryptor encryptor) {
        this.encryptor = encryptor;
    }

    @Override
    public String convertToDatabaseColumn(String value) {
        return encryptor.encrypt(value, CONTEXT);
    }

    @Override
    public String convertToEntityAttribute(String stored) {
        return encryptor.decrypt(stored, CONTEXT);
    }
}

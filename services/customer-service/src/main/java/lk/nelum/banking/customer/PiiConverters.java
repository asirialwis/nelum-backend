package lk.nelum.banking.customer;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lk.nelum.banking.platform.crypto.FieldEncryptor;
import org.springframework.stereotype.Component;

/** One converter per column, because the column name is part of what the ciphertext authenticates. */
final class PiiConverters {

    private PiiConverters() {
    }

    abstract static class Pii implements AttributeConverter<String, String> {

        private final FieldEncryptor encryptor;
        private final String context;

        Pii(FieldEncryptor encryptor, String context) {
            this.encryptor = encryptor;
            this.context = context;
        }

        @Override
        public String convertToDatabaseColumn(String value) {
            return encryptor.encrypt(value, context);
        }

        @Override
        public String convertToEntityAttribute(String stored) {
            return encryptor.decrypt(stored, context);
        }
    }

    @Component
    @Converter
    static class FullName extends Pii {
        FullName(FieldEncryptor encryptor) {
            super(encryptor, "customer.full-name");
        }
    }

    @Component
    @Converter
    static class Nic extends Pii {
        Nic(FieldEncryptor encryptor) {
            super(encryptor, "customer.nic");
        }
    }

    @Component
    @Converter
    static class Email extends Pii {
        Email(FieldEncryptor encryptor) {
            super(encryptor, "customer.email");
        }
    }

    @Component
    @Converter
    static class Phone extends Pii {
        Phone(FieldEncryptor encryptor) {
            super(encryptor, "customer.phone");
        }
    }

    @Component
    @Converter
    static class Address extends Pii {
        Address(FieldEncryptor encryptor) {
            super(encryptor, "customer.address");
        }
    }
}

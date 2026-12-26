package lk.nelum.banking.platform.crypto;

import java.util.Base64;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@EnableConfigurationProperties(CryptoProperties.class)
public class CryptoAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    KeyWrapper keyWrapper(CryptoProperties properties) {
        return new LocalKeyWrapper(properties.activeKeyId(), properties.keys().entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey(), e -> Base64.getDecoder().decode(e.getValue()))));
    }

    @Bean
    FieldEncryptor fieldEncryptor(KeyWrapper keyWrapper) {
        return new FieldEncryptor(keyWrapper);
    }

    @Bean
    BlindIndex blindIndex(CryptoProperties properties) {
        return new BlindIndex(Base64.getDecoder().decode(properties.blindIndexKey()));
    }
}

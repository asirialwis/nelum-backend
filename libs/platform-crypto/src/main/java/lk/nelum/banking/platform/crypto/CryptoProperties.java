package lk.nelum.banking.platform.crypto;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param activeKeyId   KEK used for new data
 * @param keys          base64 AES-256 KEKs by id; keep retired keys here until their data is re-encrypted
 * @param blindIndexKey base64 HMAC key
 */
@ConfigurationProperties("nelum.crypto")
public record CryptoProperties(String activeKeyId, Map<String, String> keys, String blindIndexKey) {
}

package lk.nelum.banking.customer.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MaskingTest {

    @Test
    void hidesAllButTheLastCharacters() {
        assertThat(Masking.keepLast("199000000001", 4)).isEqualTo("••••••••0001");
        assertThat(Masking.keepLast("123", 4)).isEqualTo("123");
    }

    @Test
    void hidesTheMailboxButKeepsTheDomain() {
        assertThat(Masking.email("nimal@example.com")).isEqualTo("n•••@example.com");
        assertThat(Masking.email("broken")).isEqualTo("•••");
    }
}

package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SncrRangeExpanderTest {

    @Test
    void expandsTheRangeKeepingThePrefixAndTheZeroPadding() {
        List<String> numbers = SncrRangeExpander.expand(new NumberRange("2602.6-53.0000998", "2602.6-53.0001001", 4));

        assertThat(numbers).containsExactly("2602.6-53.0000998", "2602.6-53.0000999", "2602.6-53.0001000",
                "2602.6-53.0001001");
    }

    @Test
    void aFullBlockHasOneThousandNumbers() {
        List<String> numbers = SncrRangeExpander.expand(new NumberRange("2602.6-53.0000001", "2602.6-53.0001000",
                1000));

        assertThat(numbers).hasSize(1000).startsWith("2602.6-53.0000001").endsWith("2602.6-53.0001000");
    }

    @Test
    void aSingleNumberRangeIsAllowed() {
        assertThat(SncrRangeExpander.expand(new NumberRange("2602.6-53.0000005", "2602.6-53.0000005", 1)))
                .containsExactly("2602.6-53.0000005");
    }

    @Test
    void invertedRangeIsRejected() {
        assertThatThrownBy(() -> SncrRangeExpander.expand(new NumberRange("2602.6-53.0000010", "2602.6-53.0000001", 1)))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void rangeAboveTheBlockLimitIsRejected() {
        assertThatThrownBy(() -> SncrRangeExpander.expand(new NumberRange("2602.6-53.0000001", "2602.6-53.0001001",
                1001))).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void differentPrefixesAreRejected() {
        assertThatThrownBy(() -> SncrRangeExpander.expand(new NumberRange("2602.6-53.0000001", "2603.6-53.0000009",
                9))).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void missingOrMalformedBoundsAreRejected() {
        assertThatThrownBy(() -> SncrRangeExpander.expand(null)).isInstanceOf(ServiceUnavailableException.class);
        assertThatThrownBy(() -> SncrRangeExpander.expand(new NumberRange(null, "x", 1)))
                .isInstanceOf(ServiceUnavailableException.class);
        assertThatThrownBy(() -> SncrRangeExpander.expand(new NumberRange("abc", "abd", 1)))
                .isInstanceOf(ServiceUnavailableException.class);
    }
}

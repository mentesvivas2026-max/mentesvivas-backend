package com.mentesvivas.backend.service.prescription;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationCodeTest {

    private final VerificationCodeGenerator generator = new VerificationCodeGenerator();

    @Test
    void generatedCodeHasThePrefixAndEightUnambiguousCharacters() {
        for (int index = 0; index < 500; index++) {
            assertThat(generator.next()).matches("MV-[A-HJ-NP-Z2-9]{8}");
        }
    }

    @Test
    void generatedCodesDoNotRepeatInPractice() {
        Set<String> codes = new HashSet<>();
        for (int index = 0; index < 1000; index++) {
            codes.add(generator.next());
        }

        assertThat(codes).hasSize(1000);
    }

    @Test
    void displayGroupsTheCodeInTwoBlocksOfFour() {
        assertThat(VerificationCodeFormat.display("MV-8F3K29QA")).isEqualTo("MV-8F3K-29QA");
    }

    @Test
    void displayLeavesLegacyCodesAndNullUntouched() {
        assertThat(VerificationCodeFormat.display("0a1b2c3d4e5f60718293a4b5c6d7e8f9"))
                .isEqualTo("0a1b2c3d4e5f60718293a4b5c6d7e8f9");
        assertThat(VerificationCodeFormat.display(null)).isNull();
    }

    @Test
    void normalizeAcceptsTheDisplayedFormInAnyCase() {
        assertThat(VerificationCodeFormat.normalize("MV-8F3K-29QA")).isEqualTo("MV-8F3K29QA");
        assertThat(VerificationCodeFormat.normalize("  mv-8f3k-29qa ")).isEqualTo("MV-8F3K29QA");
        assertThat(VerificationCodeFormat.normalize("MV-8F3K29QA")).isEqualTo("MV-8F3K29QA");
    }

    @Test
    void normalizeKeepsLegacyCodesCaseSensitive() {
        assertThat(VerificationCodeFormat.normalize("0a1b2c3d4e5f60718293a4b5c6d7e8f9"))
                .isEqualTo("0a1b2c3d4e5f60718293a4b5c6d7e8f9");
        assertThat(VerificationCodeFormat.normalize(null)).isNull();
    }
}

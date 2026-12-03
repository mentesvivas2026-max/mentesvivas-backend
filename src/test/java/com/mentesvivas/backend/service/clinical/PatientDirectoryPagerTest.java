package com.mentesvivas.backend.service.clinical;

import com.mentesvivas.backend.dto.clinical.DoctorPatientListItem;
import com.mentesvivas.backend.dto.clinical.DoctorPatientPageResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PatientDirectoryPagerTest {

    private static DoctorPatientListItem patient(String name) {
        return new DoctorPatientListItem(UUID.randomUUID(), name, null, null, false);
    }

    private final List<DoctorPatientListItem> patients = List.of(patient("José Álvares"), patient("Maria Silva"),
            patient("Ana Souza"), patient("João da Silva"), patient("Zélia Pereira"));

    @Test
    void withoutSearchItReturnsThePageAndTheFullTotal() {
        DoctorPatientPageResponse page = PatientDirectoryPager.page(patients, null, 0, 2);

        assertThat(page.items()).extracting(DoctorPatientListItem::name).containsExactly("José Álvares", "Maria Silva");
        assertThat(page.totalItems()).isEqualTo(5);
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);
    }

    @Test
    void lastPageIsPartial() {
        assertThat(PatientDirectoryPager.page(patients, null, 2, 2).items())
                .extracting(DoctorPatientListItem::name).containsExactly("Zélia Pereira");
    }

    @Test
    void pageBeyondTheEndIsEmptyButKeepsTheTotal() {
        DoctorPatientPageResponse page = PatientDirectoryPager.page(patients, null, 9, 2);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalItems()).isEqualTo(5);
    }

    @Test
    void searchIgnoresAccentsCaseAndExtraSpaces() {
        assertThat(PatientDirectoryPager.page(patients, "  JOSE   alvares ", 0, 10).items())
                .extracting(DoctorPatientListItem::name).containsExactly("José Álvares");
        assertThat(PatientDirectoryPager.page(patients, "zelia", 0, 10).totalItems()).isEqualTo(1);
    }

    @Test
    void searchMatchesPartsOfTheNameAndCountsOnlyTheMatches() {
        DoctorPatientPageResponse page = PatientDirectoryPager.page(patients, "silva", 0, 1);

        assertThat(page.totalItems()).isEqualTo(2);
        assertThat(page.items()).hasSize(1);
        assertThat(PatientDirectoryPager.page(patients, "silva", 1, 1).items())
                .extracting(DoctorPatientListItem::name).containsExactly("João da Silva");
    }

    @Test
    void blankSearchBehavesLikeNoSearch() {
        assertThat(PatientDirectoryPager.page(patients, "   ", 0, 10).totalItems()).isEqualTo(5);
    }

    @Test
    void searchWithoutMatchesIsEmpty() {
        DoctorPatientPageResponse page = PatientDirectoryPager.page(patients, "xyz", 0, 10);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalItems()).isZero();
    }
}

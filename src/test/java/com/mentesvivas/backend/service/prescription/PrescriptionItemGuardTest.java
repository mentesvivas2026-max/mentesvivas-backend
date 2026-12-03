package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.PrescriptionProperties;
import com.mentesvivas.backend.entity.patient.Allergy;
import com.mentesvivas.backend.entity.patient.AllergyCategory;
import com.mentesvivas.backend.entity.patient.AllergySeverity;
import com.mentesvivas.backend.entity.prescription.DrugCatalogEntry;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.exception.patient.ImpossibleValueException;
import com.mentesvivas.backend.exception.patient.ValueNeedsConfirmationException;
import com.mentesvivas.backend.service.medication.MedicationAllergyChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static com.mentesvivas.backend.entity.prescription.PrescriptionType.COMMON;
import static com.mentesvivas.backend.entity.prescription.PrescriptionType.RETENTION_WHITE;
import static com.mentesvivas.backend.entity.prescription.PrescriptionType.SPECIAL_CONTROL_B;
import static com.mentesvivas.backend.entity.prescription.PrescriptionType.SPECIAL_WHITE;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PrescriptionItemGuardTest {

    @Mock
    private DrugLookup drugLookup;

    private PrescriptionItemGuard blocking;
    private PrescriptionItemGuard withOverride;

    @BeforeEach
    void setUp() {
        blocking = new PrescriptionItemGuard(drugLookup, new MedicationAllergyChecker(),
                new PrescriptionProperties(30, 5, false, "https://x/"));
        withOverride = new PrescriptionItemGuard(drugLookup, new MedicationAllergyChecker(),
                new PrescriptionProperties(30, 5, true, "https://x/"));
        lenient().when(drugLookup.find(anyString())).thenReturn(Optional.empty());
    }

    private Allergy allergy(String description) {
        Allergy allergy = new Allergy();
        allergy.setCategory(AllergyCategory.MEDICATION);
        allergy.setDescription(description);
        allergy.setSeverity(AllergySeverity.SEVERE);
        return allergy;
    }

    private DrugCatalogEntry entry(String name, String ingredient, String therapeuticClass, boolean controlled) {
        DrugCatalogEntry entry = new DrugCatalogEntry();
        entry.setName(name);
        entry.setActiveIngredient(ingredient);
        entry.setTherapeuticClass(therapeuticClass);
        entry.setControlled(controlled);
        return entry;
    }

    @Test
    void itemWithoutNameIsIgnored() {
        assertThatCode(() -> blocking.check(null, null, false, List.of(allergy("Dipirona")), COMMON)).doesNotThrowAnyException();
    }

    @Test
    void harmlessItemPasses() {
        assertThatCode(() -> blocking.check("Losartana", null, false, List.of(allergy("Dipirona")), COMMON))
                .doesNotThrowAnyException();
    }

    @Test
    void allergyByNameBlocksWhenOverrideIsNotAllowed() {
        assertThatThrownBy(() -> blocking.check("Dipirona", "paciente tolera", true, List.of(allergy("Dipirona")), COMMON))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Alerta impeditivo");
    }

    @Test
    void allergyByActiveIngredientIsFoundThroughTheCatalog() {
        when(drugLookup.find("Novalgina"))
                .thenReturn(Optional.of(entry("Novalgina", "Dipirona", null, false)));

        assertThatThrownBy(() -> blocking.check("Novalgina", null, false, List.of(allergy("dipirona")), COMMON))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void allergyByTherapeuticClassIsFoundThroughTheCatalog() {
        when(drugLookup.find("Amoxicilina"))
                .thenReturn(Optional.of(entry("Amoxicilina", "Amoxicilina tri-hidratada", "Antibiotico", false)));

        assertThatThrownBy(() -> blocking.check("Amoxicilina", null, false, List.of(allergy("Antibioticos")), COMMON))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void overrideNeedsJustificationAndConfirmation() {
        List<Allergy> allergies = List.of(allergy("Dipirona"));

        assertThatThrownBy(() -> withOverride.check("Dipirona", null, true, allergies, COMMON))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("justificativa");
        assertThatThrownBy(() -> withOverride.check("Dipirona", "beneficio maior que o risco", false, allergies, COMMON))
                .isInstanceOf(ValueNeedsConfirmationException.class);
        assertThatCode(() -> withOverride.check("Dipirona", "beneficio maior que o risco", true, allergies, COMMON))
                .doesNotThrowAnyException();
    }

    @Test
    void controlledDrugIsRefusedWithTheOutOfAppGuidance() {
        when(drugLookup.find("Clonazepam")).thenReturn(Optional.of(entry("Clonazepam", "Clonazepam", null, true)));

        assertThatThrownBy(() -> blocking.check("Clonazepam", null, false, List.of(), COMMON))
                .isInstanceOf(ImpossibleValueException.class)
                .hasMessageContaining("controle especial")
                .hasMessageContaining("tipo B")
                .hasMessageContaining("fora do aplicativo");
    }

    @Test
    void controlledDrugPassesWhenThePrescriptionIsSpecialControlTypeB() {
        when(drugLookup.find("Clonazepam")).thenReturn(Optional.of(entry("Clonazepam", "Clonazepam", null, true)));

        assertThatCode(() -> blocking.check("Clonazepam", null, false, List.of(), SPECIAL_CONTROL_B))
                .doesNotThrowAnyException();
    }

    @Test
    void allergyStillBlocksAControlledDrugInASpecialControlPrescription() {
        when(drugLookup.find("Clonazepam")).thenReturn(Optional.of(entry("Clonazepam", "Clonazepam", null, true)));

        assertThatThrownBy(() -> blocking.check("Clonazepam", null, false, List.of(allergy("Clonazepam")),
                SPECIAL_CONTROL_B)).isInstanceOf(ConflictException.class);
    }

    @Test
    void controlledDrugsAreAcceptedInTheWhiteSpecialControlAndRetentionTypes() {
        when(drugLookup.find("Clonazepam")).thenReturn(Optional.of(entry("Clonazepam", "Clonazepam", null, true)));

        assertThatCode(() -> blocking.check("Clonazepam", null, false, List.of(), SPECIAL_WHITE))
                .doesNotThrowAnyException();
        assertThatCode(() -> blocking.check("Clonazepam", null, false, List.of(), RETENTION_WHITE))
                .doesNotThrowAnyException();
    }
}

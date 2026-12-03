package com.mentesvivas.backend.service.prescription;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.mentesvivas.backend.entity.prescription.DocumentKind;
import com.mentesvivas.backend.entity.prescription.PrescriptionItem;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PrescriptionPdfRendererTest {

    private final PrescriptionPdfRenderer renderer = new PrescriptionPdfRenderer(new QrCodeImage());

    private PrescriptionItem item() {
        PrescriptionItem item = new PrescriptionItem();
        item.setMedicationName("Donepezila");
        item.setPresentation("Comprimido 10 mg");
        item.setDose("1 comprimido");
        item.setRoute("Oral");
        item.setFrequency("12/12h");
        item.setDuration("Uso contínuo");
        item.setQuantity("60");
        item.setInstructions("Tomar após as refeições.");
        return item;
    }

    private PrescriptionPdfData data(PrescriptionType type, String sncrNumber, boolean simulated) {
        return new PrescriptionPdfData(DocumentKind.PRESCRIPTION, type, "Maria Aparecida",
                LocalDate.of(1948, 5, 10), "Dr. Carlos Menezes", "654321", "SP",
                Instant.parse("2026-12-02T15:00:00Z"), Instant.parse("2027-01-01T15:00:00Z"),
                "Manter a rotina de horários.", List.of(item()),
                "https://verifica.mentesvivas.test/receitas/MV-8F3K29QA", "MV-8F3K29QA", sncrNumber, simulated);
    }

    private String text(byte[] pdf) throws IOException {
        PdfReader reader = new PdfReader(pdf);
        try {
            return new PdfTextExtractor(reader).getTextFromPage(1);
        } finally {
            reader.close();
        }
    }

    @Test
    void producesAPdfDocument() {
        byte[] pdf = renderer.render(data(PrescriptionType.COMMON, null, false));

        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(1000);
    }

    @Test
    void showsTheIdentificationDatesAndPrescribedMedication() throws IOException {
        String text = text(renderer.render(data(PrescriptionType.COMMON, null, false)));

        assertThat(text).contains("Receita médica", "Mentes Vivas · Cuidado em Alzheimer", "Receita comum",
                "02/12/2026", "01/01/2027", "Maria Aparecida", "10/05/1948", "Dr. Carlos Menezes",
                "654321 / SP", "MEDICAMENTOS PRESCRITOS", "Donepezila", "Comprimido 10 mg", "12/12h",
                "Uso contínuo", "Tomar após as refeições.", "ORIENTAÇÕES", "Manter a rotina de horários.");
    }

    @Test
    void showsTheShortVerificationCodeAndTheSigningNotice() throws IOException {
        String text = text(renderer.render(data(PrescriptionType.COMMON, null, false)));

        assertThat(text).contains("Verifique a autenticidade", "MV-8F3K-29QA", "Assinado em 02/12/2026",
                "CRM 654321 / SP", "não pode ser alterado");
        assertThat(text).doesNotContain("SNCR");
    }

    @Test
    void specialControlPrescriptionShowsTheTypeLabelAndTheSncrNumber() throws IOException {
        String text = text(renderer.render(data(PrescriptionType.SPECIAL_CONTROL_B, "SIMULADO-ABC123", true)));

        assertThat(text).contains("Controle especial · tipo B (azul)", "Numeração SNCR:", "SIMULADO-ABC123");
    }

    @Test
    void whiteReceiptsShowTheirOwnTypeLabels() throws IOException {
        String special = text(renderer.render(data(PrescriptionType.SPECIAL_WHITE, "SIMULADO-1", true)));
        String retention = text(renderer.render(data(PrescriptionType.RETENTION_WHITE, "SIMULADO-2", true)));

        assertThat(special).contains("Controle especial · receita branca (RCE)");
        assertThat(retention).contains("Sujeita a retenção · receita branca (RET)");
    }

    @Test
    void simulatedDocumentIsMarkedAsATestEnvironment() throws IOException {
        String simulated = text(renderer.render(data(PrescriptionType.COMMON, null, true)));
        String real = text(renderer.render(data(PrescriptionType.COMMON, null, false)));

        assertThat(simulated).contains("AMBIENTE DE TESTE", "Assinatura simulada");
        assertThat(real).doesNotContain("AMBIENTE DE TESTE").doesNotContain("Assinatura simulada");
    }

    @Test
    void theVerificationUrlChangesTheEmbeddedQrCode() {
        PrescriptionPdfData base = data(PrescriptionType.COMMON, null, false);
        PrescriptionPdfData other = new PrescriptionPdfData(base.kind(), base.type(), base.patientName(),
                base.patientBirthDate(), base.doctorName(), base.doctorCrm(), base.doctorCrmState(),
                base.issuedAt(), base.validUntil(), base.orientations(), base.items(),
                "https://verifica.mentesvivas.test/receitas/MV-OUTRO000", base.verificationCode(),
                base.sncrNumber(), false);

        assertThat(renderer.render(base)).isNotEqualTo(renderer.render(other));
    }

    @Test
    void qrCodeImageIsAValidPng() {
        byte[] png = new QrCodeImage().png("https://verifica.mentesvivas.test/receitas/abc");

        assertThat(png[1]).isEqualTo((byte) 'P');
        assertThat(png[2]).isEqualTo((byte) 'N');
        assertThat(png[3]).isEqualTo((byte) 'G');
    }

    @Test
    void examGuideHasItsOwnTitleAndNoTypeLabel() throws IOException {
        PrescriptionPdfData base = data(PrescriptionType.COMMON, null, false);
        PrescriptionPdfData guide = new PrescriptionPdfData(DocumentKind.EXAM_GUIDE, base.type(),
                base.patientName(), base.patientBirthDate(), base.doctorName(), base.doctorCrm(),
                base.doctorCrmState(), base.issuedAt(), base.validUntil(), "Hemograma completo em jejum",
                List.of(), base.verificationUrl(), base.verificationCode(), null, false);

        String text = text(renderer.render(guide));

        assertThat(text).contains("Guia de exames", "Hemograma completo em jejum");
        assertThat(text).doesNotContain("Receita comum").doesNotContain("MEDICAMENTOS PRESCRITOS");
    }

    @Test
    void manyMedicationsFlowOverMoreThanOnePageKeepingTheFooterOnEveryPage() throws IOException {
        PrescriptionPdfData base = data(PrescriptionType.COMMON, null, false);
        PrescriptionPdfData many = new PrescriptionPdfData(base.kind(), base.type(), base.patientName(),
                base.patientBirthDate(), base.doctorName(), base.doctorCrm(), base.doctorCrmState(),
                base.issuedAt(), base.validUntil(), base.orientations(),
                java.util.Collections.nCopies(12, item()), base.verificationUrl(), base.verificationCode(),
                null, false);

        PdfReader reader = new PdfReader(renderer.render(many));
        try {
            assertThat(reader.getNumberOfPages()).isGreaterThan(1);
            assertThat(new PdfTextExtractor(reader).getTextFromPage(reader.getNumberOfPages()))
                    .contains("MV-8F3K-29QA");
        } finally {
            reader.close();
        }
    }
}

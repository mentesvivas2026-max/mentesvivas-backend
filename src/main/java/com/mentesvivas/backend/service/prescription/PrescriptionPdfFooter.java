package com.mentesvivas.backend.service.prescription;

import com.lowagie.text.Chunk;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static com.lowagie.text.Element.ALIGN_CENTER;
import static com.lowagie.text.Element.ALIGN_MIDDLE;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.ACCENT;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.BORDER;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.MUTED;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.TEXT;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.WARNING_BACKGROUND;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.WARNING_TEXT;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.bold;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.borderless;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.regular;

final class PrescriptionPdfFooter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final float QR_SIZE = 84;
    private static final String NOTICE =
            "Documento assinado digitalmente. Após assinado, não pode ser alterado: apenas substituído por uma nova versão.";

    private PrescriptionPdfFooter() {
    }

    static PdfPTable build(PrescriptionPdfData data, byte[] qrPng, float width)
            throws DocumentException, IOException {
        PdfPTable table = new PdfPTable(new float[]{100, 250, 165});
        table.setTotalWidth(width);
        table.setLockedWidth(true);
        table.addCell(qrCell(qrPng));
        table.addCell(verificationCell(data));
        table.addCell(signatureCell(data));
        table.addCell(noticeCell());
        return table;
    }

    private static PdfPCell qrCell(byte[] qrPng) throws DocumentException, IOException {
        Image image = Image.getInstance(qrPng);
        image.scaleToFit(QR_SIZE, QR_SIZE);
        PdfPCell cell = borderless();
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(BORDER);
        cell.setPaddingTop(12);
        cell.addElement(image);
        return cell;
    }

    private static PdfPCell verificationCell(PrescriptionPdfData data) {
        PdfPCell cell = borderless();
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(BORDER);
        cell.setPaddingTop(12);
        cell.addElement(new Phrase("Verifique a autenticidade", bold(10, TEXT)));
        cell.addElement(new Phrase("Escaneie o QR code ou acesse", regular(9, MUTED)));
        cell.addElement(new Phrase(data.verificationUrl(), regular(9, MUTED)));
        Phrase code = new Phrase("Código: ", regular(9, MUTED));
        code.add(new Chunk(VerificationCodeFormat.display(data.verificationCode()), bold(9, TEXT)));
        cell.addElement(code);
        if (data.sncrNumber() != null) {
            Phrase sncr = new Phrase("Numeração SNCR: ", regular(9, MUTED));
            sncr.add(new Chunk(data.sncrNumber(), bold(9, TEXT)));
            cell.addElement(sncr);
        }
        if (data.simulated()) {
            Chunk pill = new Chunk(" Assinatura simulada ", regular(8, WARNING_TEXT));
            pill.setBackground(WARNING_BACKGROUND, 2, 2, 2, 3);
            cell.addElement(new Paragraph(pill));
        }
        return cell;
    }

    private static PdfPCell signatureCell(PrescriptionPdfData data) {
        PdfPCell cell = borderless();
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(BORDER);
        cell.setPaddingTop(12);
        cell.setVerticalAlignment(ALIGN_MIDDLE);
        PdfPTable signature = new PdfPTable(1);
        signature.setWidthPercentage(100);
        PdfPCell lined = borderless();
        lined.setBorder(Rectangle.TOP);
        lined.setBorderColor(ACCENT);
        lined.setBorderWidthTop(1);
        lined.setPaddingTop(6);
        lined.addElement(centered(data.doctorName(), bold(11, TEXT)));
        lined.addElement(centered("CRM %s / %s".formatted(data.doctorCrm(), data.doctorCrmState()),
                regular(10, TEXT)));
        lined.addElement(centered("Assinado em " + formatDate(data), regular(10, TEXT)));
        signature.addCell(lined);
        cell.addElement(spacer());
        cell.addElement(signature);
        return cell;
    }

    private static PdfPCell noticeCell() {
        PdfPCell cell = borderless();
        cell.setColspan(3);
        cell.setPaddingTop(10);
        cell.addElement(centered(NOTICE, regular(8, MUTED)));
        return cell;
    }

    private static Paragraph centered(String text, com.lowagie.text.Font font) {
        Paragraph paragraph = new Paragraph(text, font);
        paragraph.setAlignment(ALIGN_CENTER);
        return paragraph;
    }

    private static Paragraph spacer() {
        Paragraph paragraph = new Paragraph(" ", regular(10, TEXT));
        paragraph.setAlignment(Element.ALIGN_LEFT);
        return paragraph;
    }

    private static String formatDate(PrescriptionPdfData data) {
        return DATE.format(LocalDate.ofInstant(data.issuedAt(), ZONE));
    }
}

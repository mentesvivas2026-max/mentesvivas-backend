package com.mentesvivas.backend.service.prescription;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.mentesvivas.backend.entity.prescription.DocumentKind;
import com.mentesvivas.backend.entity.prescription.PrescriptionItem;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.ACCENT;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.ALERT;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.BORDER;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.CHIP;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.MUTED;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.PAGE_BACKGROUND;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.PANEL;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.PRIMARY;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.TEXT;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.WHITE;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.bold;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.borderless;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.labelled;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.regular;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.rounded;
import static com.mentesvivas.backend.service.prescription.PrescriptionPdfTheme.singleColumn;

@Component
@RequiredArgsConstructor
public class PrescriptionPdfRenderer {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final float MARGIN = 40;
    private static final float TOP_MARGIN = 36;
    private static final float FOOTER_BOTTOM = 28;
    private static final float BADGE = 24;

    private final QrCodeImage qrCode;

    public byte[] render(PrescriptionPdfData data) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            float width = PageSize.A4.getWidth() - 2 * MARGIN;
            PdfPTable footer = PrescriptionPdfFooter.build(data, qrCode.png(data.verificationUrl()), width);
            float reserved = footer.getTotalHeight() + FOOTER_BOTTOM + 16;
            Document document = new Document(PageSize.A4, MARGIN, MARGIN, TOP_MARGIN, reserved);
            PdfWriter writer = PdfWriter.getInstance(document, output);
            writer.setPageEvent(new PageFrame(footer, FOOTER_BOTTOM + footer.getTotalHeight()));
            document.open();
            document.add(header(data, width));
            if (data.simulated()) {
                document.add(testBanner());
            }
            document.add(identification(data));
            addItems(document, data, width);
            addOrientations(document, data);
            document.close();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Nao foi possivel gerar o PDF.", ex);
        }
        return output.toByteArray();
    }

    private PdfPTable header(PrescriptionPdfData data, float width) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{70, 30});
        table.setTotalWidth(width);
        table.setLockedWidth(true);
        table.addCell(headerTitle(data));
        table.addCell(headerDates(data));
        return table;
    }

    private PdfPCell headerTitle(PrescriptionPdfData data) {
        PdfPCell cell = underlined();
        cell.addElement(new Paragraph(title(data.kind()), bold(22, PRIMARY)));
        cell.addElement(new Paragraph("Mentes Vivas · Cuidado em Alzheimer", regular(11, MUTED)));
        if (data.kind() == DocumentKind.PRESCRIPTION) {
            Chunk chip = new Chunk(" " + typeLabel(data.type()) + " ", bold(9, PRIMARY));
            chip.setBackground(CHIP, 3, 3, 3, 4);
            Paragraph label = new Paragraph(chip);
            label.setSpacingBefore(4);
            cell.addElement(label);
        }
        return cell;
    }

    private PdfPCell headerDates(PrescriptionPdfData data) {
        PdfPCell cell = underlined();
        cell.addElement(right("Emitida em", regular(10, MUTED)));
        cell.addElement(right(format(data.issuedAt()), bold(18, ACCENT)));
        cell.addElement(right("Válida até " + format(data.validUntil()), regular(10, MUTED)));
        return cell;
    }

    private PdfPCell underlined() {
        PdfPCell cell = borderless();
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(ACCENT);
        cell.setBorderWidthBottom(2.5f);
        cell.setPaddingBottom(10);
        return cell;
    }

    private Paragraph testBanner() {
        Paragraph banner = new Paragraph("AMBIENTE DE TESTE · assinatura simulada, sem validade jurídica.",
                bold(9, ALERT));
        banner.setSpacingBefore(8);
        return banner;
    }

    private PdfPTable identification(PrescriptionPdfData data) throws DocumentException {
        PdfPTable inner = new PdfPTable(2);
        inner.setWidthPercentage(100);
        inner.addCell(labelled("PACIENTE", data.patientName()));
        inner.addCell(labelled("MÉDICO", data.doctorName()));
        inner.addCell(labelled("DATA DE NASCIMENTO", data.patientBirthDate() == null ? ""
                : DATE.format(data.patientBirthDate())));
        inner.addCell(labelled("CRM", "%s / %s".formatted(data.doctorCrm(), data.doctorCrmState())));
        PdfPTable outer = singleColumn();
        outer.setSpacingBefore(16);
        PdfPCell box = rounded(PANEL, PANEL, 8, 14);
        box.addElement(inner);
        outer.addCell(box);
        return outer;
    }

    private void addItems(Document document, PrescriptionPdfData data, float width) throws DocumentException {
        if (data.items().isEmpty()) {
            return;
        }
        document.add(sectionTitle("MEDICAMENTOS PRESCRITOS"));
        int number = 1;
        for (PrescriptionItem item : data.items()) {
            document.add(itemCard(number++, item, width));
        }
    }

    private PdfPTable itemCard(int number, PrescriptionItem item, float width) throws DocumentException {
        PdfPTable layout = new PdfPTable(new float[]{BADGE + 8, width - 2 * 14 - BADGE - 8});
        layout.setWidthPercentage(100);
        layout.addCell(badge(number));
        layout.addCell(itemDetails(item));
        PdfPTable card = singleColumn();
        card.setSpacingAfter(8);
        card.setKeepTogether(true);
        PdfPCell box = rounded(WHITE, BORDER, 10, 14);
        box.addElement(layout);
        card.addCell(box);
        return card;
    }

    private PdfPCell badge(int number) {
        PdfPCell cell = rounded(CHIP, CHIP, BADGE / 2, 0);
        cell.setFixedHeight(BADGE);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPhrase(new Phrase(String.valueOf(number), bold(10, PRIMARY)));
        PdfPTable holder = new PdfPTable(new float[]{BADGE});
        holder.setTotalWidth(BADGE);
        holder.setLockedWidth(true);
        holder.addCell(cell);
        PdfPCell wrapper = borderless();
        wrapper.addElement(holder);
        return wrapper;
    }

    private PdfPCell itemDetails(PrescriptionItem item) throws DocumentException {
        PdfPCell cell = borderless();
        cell.addElement(new Paragraph(nullToEmpty(item.getMedicationName()), bold(14, TEXT)));
        cell.addElement(new Paragraph(nullToEmpty(item.getPresentation()), regular(11, MUTED)));
        PdfPTable grid = new PdfPTable(new float[]{26, 10, 18, 24, 22});
        grid.setWidthPercentage(100);
        grid.setSpacingBefore(6);
        grid.addCell(labelled("DOSE", item.getDose()));
        grid.addCell(labelled("VIA", item.getRoute()));
        grid.addCell(labelled("FREQUÊNCIA", item.getFrequency()));
        grid.addCell(labelled("DURAÇÃO", item.getDuration()));
        grid.addCell(labelled("QUANTIDADE", item.getQuantity()));
        cell.addElement(grid);
        if (item.getInstructions() != null) {
            Phrase instructions = new Phrase("Instruções: ", bold(10, TEXT));
            instructions.add(new Chunk(item.getInstructions(), regular(10, TEXT)));
            cell.addElement(instructions);
        }
        return cell;
    }

    private void addOrientations(Document document, PrescriptionPdfData data) throws DocumentException {
        if (data.orientations() == null) {
            return;
        }
        document.add(sectionTitle("ORIENTAÇÕES"));
        document.add(new Paragraph(data.orientations(), regular(11, TEXT)));
    }

    private Paragraph sectionTitle(String text) {
        Paragraph title = new Paragraph(text, bold(9, ACCENT));
        title.setSpacingBefore(18);
        title.setSpacingAfter(8);
        return title;
    }

    private Paragraph right(String text, Font font) {
        Paragraph paragraph = new Paragraph(text, font);
        paragraph.setAlignment(Element.ALIGN_RIGHT);
        return paragraph;
    }

    private String title(DocumentKind kind) {
        return switch (kind) {
            case PRESCRIPTION -> "Receita médica";
            case EXAM_GUIDE -> "Guia de exames";
            case CHECKLIST -> "Checklist de cuidado";
        };
    }

    private String typeLabel(PrescriptionType type) {
        return switch (type) {
            case COMMON -> "Receita comum";
            case SPECIAL_CONTROL_B -> "Controle especial · tipo B (azul)";
            case SPECIAL_WHITE -> "Controle especial · receita branca (RCE)";
            case RETENTION_WHITE -> "Sujeita a retenção · receita branca (RET)";
        };
    }

    private String format(Instant instant) {
        return DATE.format(LocalDate.ofInstant(instant, ZONE));
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static final class PageFrame extends PdfPageEventHelper {

        private final PdfPTable footer;
        private final float footerTop;

        private PageFrame(PdfPTable footer, float footerTop) {
            this.footer = footer;
            this.footerTop = footerTop;
        }

        @Override
        public void onStartPage(PdfWriter writer, Document document) {
            PdfContentByte under = writer.getDirectContentUnder();
            under.setColorFill(PAGE_BACKGROUND);
            under.rectangle(0, 0, document.getPageSize().getWidth(), document.getPageSize().getHeight());
            under.fill();
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            footer.writeSelectedRows(0, -1, document.left(), footerTop, writer.getDirectContent());
        }
    }
}

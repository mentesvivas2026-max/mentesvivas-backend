package com.mentesvivas.backend.service.prescription;

import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;

import java.awt.Color;

final class PrescriptionPdfTheme {

    static final Color PAGE_BACKGROUND = new Color(0xF4, 0xF8, 0xFF);
    static final Color PRIMARY = new Color(0x1B, 0x47, 0x93);
    static final Color ACCENT = new Color(0x23, 0x58, 0xC0);
    static final Color PANEL = new Color(0xEA, 0xF1, 0xFB);
    static final Color CHIP = new Color(0xD8, 0xE5, 0xF9);
    static final Color BORDER = new Color(0xC8, 0xD6, 0xEE);
    static final Color TEXT = new Color(0x1A, 0x1F, 0x36);
    static final Color MUTED = new Color(0x6B, 0x72, 0x80);
    static final Color WARNING_BACKGROUND = new Color(0xFE, 0xF3, 0xC7);
    static final Color WARNING_TEXT = new Color(0x92, 0x40, 0x0E);
    static final Color ALERT = new Color(0xB9, 0x1C, 0x1C);
    static final Color WHITE = Color.WHITE;

    private PrescriptionPdfTheme() {
    }

    static Font regular(float size, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, size, Font.NORMAL, color);
    }

    static Font bold(float size, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA_BOLD, size, Font.BOLD, color);
    }

    static PdfPCell borderless() {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(0);
        return cell;
    }

    static PdfPTable singleColumn() {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        return table;
    }

    static PdfPCell labelled(String label, String value) {
        PdfPCell cell = borderless();
        cell.setPaddingBottom(6);
        cell.addElement(new Phrase(label, regular(8, MUTED)));
        cell.addElement(new Phrase(value == null ? "" : value, bold(11, TEXT)));
        return cell;
    }

    static PdfPCell rounded(Color fill, Color stroke, float radius, float padding) {
        PdfPCell cell = borderless();
        cell.setPadding(padding);
        cell.setCellEvent(new RoundedBox(fill, stroke, radius));
        return cell;
    }

    private record RoundedBox(Color fill, Color stroke, float radius) implements PdfPCellEvent {

        @Override
        public void cellLayout(PdfPCell cell, Rectangle position, PdfContentByte[] canvases) {
            PdfContentByte canvas = canvases[PdfPTable.BACKGROUNDCANVAS];
            canvas.saveState();
            canvas.setColorFill(fill);
            canvas.setColorStroke(stroke);
            canvas.setLineWidth(0.8f);
            canvas.roundRectangle(position.getLeft(), position.getBottom(), position.getWidth(),
                    position.getHeight(), radius);
            canvas.fillStroke();
            canvas.restoreState();
        }
    }
}

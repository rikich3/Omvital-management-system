package pe.omvital.oms.reportes.infrastructure;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import pe.omvital.oms.reportes.domain.MonthlyStats;
import pe.omvital.oms.reportes.domain.ReportPorts.ExportFilePort;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** ExportFileAdapter: reportes descargables en Excel (.xlsx) y PDF. */
@Component
class ExportFileAdapter implements ExportFilePort {
    private static final Locale ES = Locale.forLanguageTag("es-PE");

    private static String period(MonthlyStats s) {
        String m = Month.of(s.month).getDisplayName(TextStyle.FULL, ES);
        return Character.toUpperCase(m.charAt(0)) + m.substring(1) + " " + s.year;
    }

    private static Map<String, Object> rows(MonthlyStats s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("Pacientes con paquete", s.totalPatients);
        m.put("Paquetes vendidos", s.totalPackagesSold);
        m.put("Ingreso bruto (ventas)", s.totalIncome);
        m.put("IGV (18%)", s.totalIgv);
        m.put("Descuentos por evaluación", s.totalDiscounts);
        m.put("Comisiones pagadas", s.totalCommissionsPaid);
        m.put("Egresos fijos", s.totalFixedExpenses);
        m.put("Ingreso neto", s.netIncome);
        m.put("Día pico de ingresos", s.peakDay == null ? "—" : s.peakDay);
        return m;
    }

    @Override
    public void xlsx(MonthlyStats s, OutputStream out) {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sh = wb.createSheet("Consolidado");
            CellStyle title = wb.createCellStyle();
            Font tf = wb.createFont();
            tf.setBold(true);
            tf.setFontHeightInPoints((short) 15);
            title.setFont(tf);
            CellStyle money = wb.createCellStyle();
            money.setDataFormat(wb.createDataFormat().getFormat("\"S/\" #,##0.00"));
            CellStyle label = wb.createCellStyle();
            Font lf = wb.createFont();
            lf.setBold(true);
            label.setFont(lf);

            Cell t = sh.createRow(0).createCell(0);
            t.setCellValue("OmVital · Reporte administrativo mensual · " + period(s));
            t.setCellStyle(title);
            sh.createRow(1).createCell(0).setCellValue("Generado: " + s.generatedAt.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + " por " + s.generatedBy);
            int r = 3;
            for (var e : rows(s).entrySet()) {
                Row row = sh.createRow(r++);
                Cell k = row.createCell(0);
                k.setCellValue(e.getKey());
                k.setCellStyle(label);
                Cell v = row.createCell(1);
                if (e.getValue() instanceof BigDecimal b) { v.setCellValue(b.doubleValue()); v.setCellStyle(money); }
                else if (e.getValue() instanceof Integer i) v.setCellValue(i);
                else v.setCellValue(String.valueOf(e.getValue()));
            }
            sh.setColumnWidth(0, 32 * 256);
            sh.setColumnWidth(1, 18 * 256);
            wb.write(out);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    @Override
    public void pdf(MonthlyStats s, OutputStream out) {
        Document doc = new Document(PageSize.A4, 48, 48, 56, 48);
        PdfWriter.getInstance(doc, out);
        doc.open();
        Color teal = new Color(31, 94, 89);
        Color sand = new Color(246, 240, 230);
        doc.add(new Paragraph("OmVital", FontFactory.getFont(FontFactory.TIMES_BOLD, 26, teal)));
        doc.add(new Paragraph("Fisioterapia y rehabilitación · Arequipa", FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY)));
        doc.add(Chunk.NEWLINE);
        doc.add(new Paragraph("Reporte administrativo mensual — " + period(s), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14)));
        doc.add(new Paragraph("Documento oficial inmutable · generado el " + s.generatedAt.format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm")) + " por " + s.generatedBy,
                FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, Color.GRAY)));
        doc.add(Chunk.NEWLINE);
        PdfPTable table = new PdfPTable(new float[]{3, 2});
        table.setWidthPercentage(100);
        boolean odd = true;
        for (var e : rows(s).entrySet()) {
            String val = e.getValue() instanceof BigDecimal b ? "S/ " + String.format(ES, "%,.2f", b) : String.valueOf(e.getValue());
            boolean net = e.getKey().equals("Ingreso neto");
            com.lowagie.text.Font f = FontFactory.getFont(net ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, net ? 12 : 11, net ? teal : Color.DARK_GRAY);
            PdfPCell k = new PdfPCell(new Phrase(e.getKey(), f));
            PdfPCell v = new PdfPCell(new Phrase(val, f));
            v.setHorizontalAlignment(Element.ALIGN_RIGHT);
            for (PdfPCell c : new PdfPCell[]{k, v}) {
                c.setPadding(8);
                c.setBorderColor(new Color(230, 222, 210));
                if (odd) c.setBackgroundColor(sand);
                table.addCell(c);
            }
            odd = !odd;
        }
        doc.add(table);
        doc.add(Chunk.NEWLINE);
        doc.add(new Paragraph("Ingreso neto = ingreso bruto − IGV − comisiones pagadas − egresos fijos desembolsados.",
                FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY)));
        doc.close();
    }
}

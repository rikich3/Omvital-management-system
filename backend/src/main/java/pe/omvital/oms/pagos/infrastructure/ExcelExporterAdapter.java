package pe.omvital.oms.pagos.infrastructure;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import pe.omvital.oms.pagos.domain.PaymentsPorts.CommissionExportPort;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;

/** ExcelExporterAdapter (Apache POI): stream binario .xlsx para el cuadre contable de comisiones. */
@Component
class ExcelExporterAdapter implements CommissionExportPort {

    @Override
    public void write(String title, List<Line> lines, OutputStream out) {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sh = wb.createSheet("Comisiones");
            CellStyle head = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            head.setFont(bold);
            head.setFillForegroundColor(IndexedColors.LIGHT_TURQUOISE.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle money = wb.createCellStyle();
            money.setDataFormat(wb.createDataFormat().getFormat("\"S/\" #,##0.00"));

            Row t = sh.createRow(0);
            Cell tc = t.createCell(0);
            tc.setCellValue(title);
            CellStyle ts = wb.createCellStyle();
            Font big = wb.createFont();
            big.setBold(true);
            big.setFontHeightInPoints((short) 14);
            ts.setFont(big);
            tc.setCellStyle(ts);

            String[] cols = {"Fecha", "Derivador", "Tipo", "Datos de pago", "Paciente", "Monto", "Estado"};
            Row h = sh.createRow(2);
            for (int i = 0; i < cols.length; i++) {
                Cell c = h.createCell(i);
                c.setCellValue(cols[i]);
                c.setCellStyle(head);
            }
            int r = 3;
            BigDecimal total = BigDecimal.ZERO;
            for (Line l : lines) {
                Row row = sh.createRow(r++);
                row.createCell(0).setCellValue(l.date().toString());
                row.createCell(1).setCellValue(l.referrer());
                row.createCell(2).setCellValue(l.type());
                row.createCell(3).setCellValue(l.paymentInfo() == null ? "" : l.paymentInfo());
                row.createCell(4).setCellValue(l.patient() == null ? "" : l.patient());
                Cell m = row.createCell(5);
                m.setCellValue(l.amount().doubleValue());
                m.setCellStyle(money);
                row.createCell(6).setCellValue(l.status());
                if (!"Anulado".equals(l.status())) total = total.add(l.amount());
            }
            Row tr = sh.createRow(r + 1);
            Cell lbl = tr.createCell(4);
            lbl.setCellValue("Total vigente");
            lbl.setCellStyle(head);
            Cell tot = tr.createCell(5);
            tot.setCellValue(total.doubleValue());
            tot.setCellStyle(money);
            for (int i = 0; i < cols.length; i++) sh.autoSizeColumn(i);
            wb.write(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

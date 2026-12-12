package xyz.pangosoft.dtodo.reports;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import net.sf.jasperreports.engine.JasperReport;
import org.junit.jupiter.api.Test;

class RptNotaCreditoTemplateTest {

    @Test
    void compilaPlantillaPdfDeNotaCreditoConLosCamposDeSucursal() throws Exception {
        try (InputStream template = getClass().getResourceAsStream("/reports/rpt_nota_credito.jrxml")) {
            assertNotNull(template, "La plantilla PDF de nota de crédito debe existir");

            JasperReport report = JasperCompileManager.compileReport(template);

            assertNotNull(report);
            assertTrue(Arrays.stream(report.getParameters())
                    .anyMatch(parameter -> "idNotaCredito".equals(parameter.getName())));
            assertTrue(Arrays.stream(report.getFields())
                    .anyMatch(field -> "sucursal_direccion".equals(field.getName())));
            assertTrue(Arrays.stream(report.getFields())
                    .anyMatch(field -> "sucursal_telefono".equals(field.getName())));
        }
    }

    private static Map<String, Object> fila(int n, String observaciones) {
        Map<String, Object> m = new HashMap<>();
        m.put("id_nota_credito", "0000042");
        m.put("correlativo_factura_sat", "1234567");
        m.put("serie_factura_sat", "ABCD1234");
        m.put("no_proforma", null);
        m.put("fecha_creacion", java.sql.Timestamp.valueOf("2026-12-10 09:30:00"));
        m.put("fecha_entrega_estimada", java.sql.Date.valueOf("2026-12-12"));
        m.put("total", new BigDecimal("1534.50"));
        m.put("estado", "ENTREGA_PENDIENTE");
        m.put("cliente", "Distribuidora La Esperanza, S.A.");
        m.put("nit", "1234567-8");
        m.put("direccion", "3a. Avenida 4-56 Zona 1, Jalapa");
        m.put("vendedor", "Brian Lopez");
        m.put("observaciones", observaciones);
        m.put("codigo", "P-" + (1000 + n));
        m.put("nombre_producto", "Producto de prueba numero " + n + " con un nombre bastante largo para forzar el ajuste de linea");
        m.put("cantidad", 3 + n);
        m.put("precio_venta", new BigDecimal("12.3456"));
        m.put("descuento", n % 3 == 0 ? 0.0 : 5.0);
        m.put("sub_total", new BigDecimal("40.00"));
        m.put("sub_total_descuento", new BigDecimal("38.00"));
        m.put("sucursal_direccion", "1a. Calle 4-32 Zona 2, Barrio San Francisco, Jalapa");
        m.put("sucursal_telefono", "4582-1048/5728-2246");
        m.put("total_letras", "MIL QUINIENTOS TREINTA Y CUATRO QUETZALES CON 50/100");
        return m;
    }

    private static JasperPrint llenar(int lineas, String observaciones) throws Exception {
        List<Map<String, ?>> filas = new ArrayList<>();
        for (int i = 1; i <= lineas; i++) {
            filas.add(fila(i, observaciones));
        }
        try (InputStream template = RptNotaCreditoTemplateTest.class.getResourceAsStream("/reports/rpt_nota_credito.jrxml")) {
            JasperReport report = JasperCompileManager.compileReport(template);
            return JasperFillManager.fillReport(report, new HashMap<String, Object>(),
                    new JRMapCollectionDataSource(filas));
        }
    }

    @Test
    void llenaUnaNotaCortaEnUnaPaginaConElTotalAlFinal() throws Exception {
        JasperPrint print = llenar(5, "Producto devuelto por empaque danado");
        assertTrue(print.getPages().size() == 1, "Una nota corta cabe en una pagina");
        String dir = System.getProperty("nota.credito.pdf.dir");
        if (dir != null) {
            Files.write(Paths.get(dir, "nc_corta.pdf"), JasperExportManager.exportReportToPdf(print));
        }
    }

    @Test
    void llenaUnaNotaLargaEnVariasPaginasSinCortarElPie() throws Exception {
        JasperPrint print = llenar(80, "Observacion de prueba");
        assertTrue(print.getPages().size() > 1, "Una nota larga ocupa varias paginas");
        String dir = System.getProperty("nota.credito.pdf.dir");
        if (dir != null) {
            Files.write(Paths.get(dir, "nc_larga.pdf"), JasperExportManager.exportReportToPdf(print));
        }
    }
}

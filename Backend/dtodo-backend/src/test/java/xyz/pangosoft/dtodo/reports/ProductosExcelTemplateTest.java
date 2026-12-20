package xyz.pangosoft.dtodo.reports;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import org.junit.jupiter.api.Test;

class ProductosExcelTemplateTest {

    @Test
    void compilaPlantillaDeProductos() throws Exception {
        try (InputStream template = getClass().getResourceAsStream("/reports/productos_excel.jrxml")) {
            assertNotNull(template, "La plantilla del reporte de productos debe existir");
            JasperReport report = JasperCompileManager.compileReport(template);
            assertNotNull(report);
        }
    }

    private List<Map<String, ?>> filas() {
        Map<String, Object> fila = new HashMap<>();
        fila.put("codigo", "75010001");
        fila.put("nombre", "Cuaderno universitario");
        fila.put("precio_compra", new BigDecimal("8.50"));
        fila.put("precio_venta", new BigDecimal("12.00"));
        fila.put("porcentaje_ganancia", 41.18f);
        fila.put("stock", 4);
        fila.put("marca", "Maped");
        fila.put("tipo", "Librería");
        List<Map<String, ?>> filas = new ArrayList<>();
        filas.add(fila);
        return filas;
    }

    @Test
    void elPrecioDeCompraYElMargenSoloSeImprimenParaElAdministrador() throws Exception {
        try (InputStream template = getClass().getResourceAsStream("/reports/productos_excel.jrxml")) {
            JasperReport report = JasperCompileManager.compileReport(template);
            Map<String, Object> comoOtroRol = new HashMap<>();
            comoOtroRol.put(JRParameter.IS_IGNORE_PAGINATION, true);
            comoOtroRol.put("idSucursal", 1);
            Map<String, Object> comoAdmin = new HashMap<>(comoOtroRol);
            comoAdmin.put("VER_COSTOS", true);

            TextosImpresos sinCostos = new TextosImpresos(JasperFillManager.fillReport(
                    report, comoOtroRol, new JRMapCollectionDataSource(filas())));
            TextosImpresos conCostos = new TextosImpresos(JasperFillManager.fillReport(
                    report, comoAdmin, new JRMapCollectionDataSource(filas())));

            assertTrue(sinCostos.contiene("Precio Venta"));
            assertTrue(sinCostos.contiene("12.00"));
            assertFalse(sinCostos.contiene("Precio Compra"));
            assertFalse(sinCostos.contiene("% Ganancia"));
            assertFalse(sinCostos.contiene("8.50"));
            assertFalse(sinCostos.contiene("41.18"));
            assertTrue(conCostos.contiene("Precio Compra"));
            assertTrue(conCostos.contiene("% Ganancia"));
            assertTrue(conCostos.contiene("8.50"));
        }
    }

    @Test
    void agregaUnaFilaDeTotalesConLasUnidadesYElNumeroDeProductos() throws Exception {
        try (InputStream template = getClass().getResourceAsStream("/reports/productos_excel.jrxml")) {
            JasperReport report = JasperCompileManager.compileReport(template);
            Map<String, Object> parametros = new HashMap<>();
            parametros.put(JRParameter.IS_IGNORE_PAGINATION, true);
            parametros.put("idSucursal", 1);
            List<Map<String, ?>> varias = filas();
            Map<String, Object> otra = new HashMap<>(filas().get(0).entrySet().stream()
                    .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
            otra.put("stock", 6);
            varias.add(otra);

            TextosImpresos impresos = new TextosImpresos(JasperFillManager.fillReport(
                    report, parametros, new JRMapCollectionDataSource(varias)));

            assertTrue(impresos.contiene("Total"));
            assertTrue(impresos.contiene("2 productos"));
            assertTrue(impresos.contiene("10"), "Debe sumar las existencias: 4 + 6");

            net.sf.jasperreports.engine.JasperPrint print = JasperFillManager.fillReport(
                    report, parametros, new JRMapCollectionDataSource(varias));
            java.io.ByteArrayOutputStream salida = new java.io.ByteArrayOutputStream();
            net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter exporter =
                    new net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter();
            exporter.setExporterInput(new net.sf.jasperreports.export.SimpleExporterInput(print));
            exporter.setExporterOutput(new net.sf.jasperreports.export.SimpleOutputStreamExporterOutput(salida));
            net.sf.jasperreports.export.SimpleXlsxReportConfiguration configuracion =
                    new net.sf.jasperreports.export.SimpleXlsxReportConfiguration();
            configuracion.setDetectCellType(true);
            configuracion.setRemoveEmptySpaceBetweenRows(true);
            configuracion.setRemoveEmptySpaceBetweenColumns(true);
            exporter.setConfiguration(configuracion);
            exporter.exportReport();
            try (org.apache.poi.ss.usermodel.Workbook libro =
                         new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(salida.toByteArray()))) {
                org.apache.poi.ss.usermodel.Sheet hoja = libro.getSheetAt(0);
                org.apache.poi.ss.usermodel.Row ultima = hoja.getRow(hoja.getLastRowNum());
                java.util.List<String> celdas = new ArrayList<>();
                for (org.apache.poi.ss.usermodel.Cell celda : ultima) {
                    celdas.add(new org.apache.poi.ss.usermodel.DataFormatter().formatCellValue(celda));
                }
                assertTrue(celdas.contains("Total"), "La última fila es la de totales: " + celdas);
                assertTrue(celdas.contains("10"), "Con las existencias sumadas: " + celdas);
            }
        }
    }
}

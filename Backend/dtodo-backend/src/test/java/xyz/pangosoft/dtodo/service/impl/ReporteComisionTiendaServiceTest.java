package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import xyz.pangosoft.dtodo.dto.ComisionTiendaDto;
import xyz.pangosoft.dtodo.dto.ComisionTiendaDto.Detalle;
import xyz.pangosoft.dtodo.service.IComisionTiendaService;

class ReporteComisionTiendaServiceTest {

    private ReporteComisionTiendaService servicio() {
        IComisionTiendaService comision = mock(IComisionTiendaService.class);
        ComisionTiendaDto avance = new ComisionTiendaDto();
        avance.setAnio(2026);
        avance.setTrimestre(1);
        avance.setDesde(LocalDate.of(2026, 1, 1));
        avance.setHasta(LocalDate.of(2026, 3, 31));
        avance.setPorcentaje(new BigDecimal("0.50"));
        avance.setTrimestreTerminado(true);
        Detalle linea = new Detalle();
        linea.setBeneficiario("Ana Prueba");
        linea.setRol("COLABORADOR");
        linea.setTipo("FACTURA");
        linea.setDocumento("AB-123");
        linea.setFecha(LocalDate.of(2026, 2, 10));
        linea.setCliente("Cliente de ruta");
        linea.setMonto(new BigDecimal("10000.00"));
        linea.setComision(new BigDecimal("50.00"));
        avance.setDetalle(List.of(linea));
        when(comision.avance(2026, 1)).thenReturn(avance);
        return new ReporteComisionTiendaService(comision);
    }

    @Test
    void generaElPdfDelTrimestre() {
        byte[] pdf = servicio().trimestre(2026, 1, "PDF");

        assertTrue(pdf.length > 500);
        assertEquals("%PDF", new String(pdf, 0, 4));
    }

    @Test
    void generaElExcelDelTrimestre() {
        byte[] excel = servicio().trimestre(2026, 1, "XLSX");

        assertTrue(excel.length > 500);
        assertEquals("PK", new String(excel, 0, 2));
    }
}

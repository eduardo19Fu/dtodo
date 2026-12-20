package xyz.pangosoft.dtodo.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import xyz.pangosoft.dtodo.dto.NoDespachadoDto;
import xyz.pangosoft.dtodo.model.enums.MotivoFaltanteEnum;
import xyz.pangosoft.dtodo.service.IEmpaqueService;

class ReporteNoDespachadosServiceTest {

    private ReporteNoDespachadosService servicio() {
        IEmpaqueService empaques = mock(IEmpaqueService.class);
        NoDespachadoDto fila = new NoDespachadoDto();
        fila.setNoProforma("3P");
        fila.setCliente("Cliente");
        fila.setRuta("Ruta 1");
        fila.setProducto("Papel china");
        fila.setCantidadPedida(10);
        fila.setCantidadEmpacada(6);
        fila.setFaltante(4);
        fila.setMotivo(MotivoFaltanteEnum.SIN_EXISTENCIA);
        fila.setFechaCierre(LocalDateTime.of(2026, 11, 20, 10, 0));
        when(empaques.noDespachados(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null)).thenReturn(List.of(fila));
        return new ReporteNoDespachadosService(empaques);
    }

    @Test
    void generaElPdfYElExcelDeLoNoDespachado() {
        byte[] pdf = servicio().generar(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null, "PDF");
        byte[] excel = servicio().generar(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null, "XLSX");

        assertEquals("%PDF", new String(pdf, 0, 4));
        assertEquals("PK", new String(excel, 0, 2));
        assertTrue(pdf.length > 500 && excel.length > 500);
    }

    @Test
    void losMotivosSeMuestranEnEspanol() {
        assertEquals("Sin existencia", ReporteNoDespachadosService.motivo(MotivoFaltanteEnum.SIN_EXISTENCIA));
        assertEquals("Dañado", ReporteNoDespachadosService.motivo(MotivoFaltanteEnum.DANADO));
        assertEquals("No se encontró", ReporteNoDespachadosService.motivo(MotivoFaltanteEnum.NO_ENCONTRADO));
        assertEquals("Otro", ReporteNoDespachadosService.motivo(MotivoFaltanteEnum.OTRO));
    }
}

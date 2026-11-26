package xyz.pangosoft.dtodo.dto;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

@Data
public class DashboardInventarioDto {
    private Long productos;
    private Long sinExistencia;
    private Long bajoMinimo;
    private List<InventarioSucursalDto> menorExistencia = new ArrayList<>();

    public DashboardInventarioDto(Long productos, Long sinExistencia, Long bajoMinimo) {
        this.productos = productos;
        this.sinExistencia = sinExistencia;
        this.bajoMinimo = bajoMinimo;
    }
}

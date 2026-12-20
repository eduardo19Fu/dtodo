package xyz.pangosoft.dtodo.service;

import xyz.pangosoft.dtodo.dto.DashboardPersonalDto;
import xyz.pangosoft.dtodo.dto.DashboardInventarioDto;

public interface IDashboardService {
    DashboardPersonalDto personal(int anio, int mes);
    DashboardInventarioDto inventario();
}

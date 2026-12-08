import { of, throwError } from 'rxjs';

import { NoDespachadoDto } from '../../dtos/empaque-dto';
import { NoDespachadosComponent } from './no-despachados.component';

describe('NoDespachadosComponent', () => {
  let servicio: any;
  let component: NoDespachadosComponent;

  function fila(valores: Partial<NoDespachadoDto> = {}): NoDespachadoDto {
    return Object.assign(new NoDespachadoDto(), {
      idEmpaque: 1, idProforma: 3, noProforma: '3P', idCliente: 7, cliente: 'Cliente', ruta: null, codigo: 'A1', producto: 'Papel china',
      cantidadPedida: 10, cantidadEmpacada: 6, faltante: 4, motivo: 'SIN_EXISTENCIA', observacion: null, fechaCierre: '2026-11-20T10:00:00', sucursal: 'Central'
    }, valores);
  }

  beforeEach(() => {
    servicio = {
      noDespachados: jasmine.createSpy('noDespachados').and.returnValue(of([fila(), fila({ faltante: 6 })])),
      reporteNoDespachados: jasmine.createSpy('reporteNoDespachados')
    };
    component = new NoDespachadosComponent(servicio);
    component.ngOnInit();
  });

  it('carga el mes en curso y suma lo que faltó', () => {
    const filtros = servicio.noDespachados.calls.mostRecent().args[0];
    expect(filtros.desde).toMatch(/^\d{4}-\d{2}-01$/);
    expect(filtros.hasta).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    expect(component.filas.length).toBe(2);
    expect(component.totalFaltante).toBe(10);
  });

  it('no consulta con un período al revés', () => {
    servicio.noDespachados.calls.reset();
    component.desde = '2026-12-10';
    component.hasta = '2026-12-01';

    component.cargar();

    expect(component.fechasValidas).toBeFalse();
    expect(servicio.noDespachados).not.toHaveBeenCalled();
  });

  it('restablecer vuelve al mes en curso y consulta', () => {
    component.desde = '2020-01-01';
    component.hasta = '2020-01-31';
    servicio.noDespachados.calls.reset();

    component.restablecer();

    expect(component.desde).toMatch(/^\d{4}-\d{2}-01$/);
    expect(servicio.noDespachados).toHaveBeenCalled();
  });

  it('marca el error cuando la consulta falla', () => {
    servicio.noDespachados.and.returnValue(throwError({}));

    component.cargar();

    expect(component.errorCarga).toBeTrue();
    expect(component.cargando).toBeFalse();
  });

  it('traduce el motivo', () => {
    expect(component.etiquetaMotivo('DANADO')).toBe('Dañado');
  });
});

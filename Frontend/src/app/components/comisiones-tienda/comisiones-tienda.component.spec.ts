import { of, throwError } from 'rxjs';

import { ColaboradorTiendaDto, ComisionTiendaDto } from '../../dtos/comision-tienda-dto';
import { ComisionesTiendaComponent } from './comisiones-tienda.component';
import Swal from 'sweetalert2';

describe('ComisionesTiendaComponent', () => {
  let servicio: any;
  let component: ComisionesTiendaComponent;

  function avance(valores: Partial<ComisionTiendaDto> = {}): ComisionTiendaDto {
    return Object.assign(new ComisionTiendaDto(), {
      anio: 2026, trimestre: 1, desde: '2026-01-01', hasta: '2026-03-31', porcentaje: 0.5, trimestreTerminado: true, liquidado: false,
      fechaLiquidacion: null, liquidadoPor: null,
      filas: [{ idUsuario: 1, nombre: 'Ana', rol: 'COLABORADOR', facturado: 9000, notasCredito: 0, base: 9000, comision: 45, documentos: 3 }],
      detalle: [], totalFacturado: 9000, totalNotasCredito: 0, totalComision: 45
    }, valores);
  }

  async function esperar(): Promise<void> {
    await Promise.resolve();
    await Promise.resolve();
  }

  beforeEach(() => {
    servicio = {
      avance: jasmine.createSpy('avance').and.returnValue(of(avance())),
      liquidar: jasmine.createSpy('liquidar').and.returnValue(of(avance({ liquidado: true }))),
      deshacer: jasmine.createSpy('deshacer').and.returnValue(of(avance())),
      configuracion: jasmine.createSpy('configuracion').and.returnValue(of({ porcentaje: 0.5, historial: [] })),
      guardarPorcentaje: jasmine.createSpy('guardarPorcentaje').and.returnValue(of({ porcentaje: 0.75, historial: [] })),
      colaboradores: jasmine.createSpy('colaboradores').and.returnValue(of([
        { idUsuario: 1, nombre: 'Ana', usuario: 'ana', activo: true }, { idUsuario: 2, nombre: 'Luis', usuario: 'luis', activo: false }])),
      marcarColaborador: jasmine.createSpy('marcarColaborador').and.callFake((id: number, activo: boolean) =>
        of({ idUsuario: id, nombre: 'x', usuario: 'x', activo })),
      reporte: jasmine.createSpy('reporte')
    };
    component = new ComisionesTiendaComponent(servicio);
    component.anio = 2026;
    component.trimestre = 1;
    component.ngOnInit();
  });

  it('carga el trimestre, el porcentaje y los colaboradores', () => {
    expect(servicio.avance).toHaveBeenCalledWith(2026, 1);
    expect(component.avance.totalComision).toBe(45);
    expect(component.porcentajeEditado).toBe(0.5);
    expect(component.cantidadActivos).toBe(1);
  });

  it('las flechas pasan de trimestre y de año', () => {
    component.cambiarTrimestre(-1);
    expect(component.anio).toBe(2025);
    expect(component.trimestre).toBe(4);
    expect(servicio.avance).toHaveBeenCalledWith(2025, 4);

    component.cambiarTrimestre(1);
    expect(component.anio).toBe(2026);
    expect(component.trimestre).toBe(1);
  });

  it('activa o desactiva la comisión de un colaborador', () => {
    const luis: ColaboradorTiendaDto = component.colaboradores[1];

    component.alternarColaborador(luis);

    expect(servicio.marcarColaborador).toHaveBeenCalledWith(2, true);
    expect(luis.activo).toBeTrue();
    expect(component.cantidadActivos).toBe(2);
  });

  it('solo deja liquidar un trimestre terminado, sin liquidar y con comisiones', () => {
    expect(component.puedeLiquidar).toBeTrue();

    component.avance = avance({ trimestreTerminado: false });
    expect(component.puedeLiquidar).toBeFalse();
    expect(component.motivoSinLiquidar).toContain('todavía no termina');

    component.avance = avance({ filas: [] });
    expect(component.puedeLiquidar).toBeFalse();

    component.avance = avance({ liquidado: true });
    expect(component.puedeLiquidar).toBeFalse();
  });

  it('liquida cuando el administrador confirma', async () => {
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({ isConfirmed: true } as any));

    component.liquidar();
    await esperar();

    expect(servicio.liquidar).toHaveBeenCalledWith(2026, 1);
    expect(component.liquidado).toBeTrue();
  });

  it('reabrir un trimestre manda el motivo', async () => {
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({ isConfirmed: true, value: ' error de captura ' } as any));

    component.deshacer();
    await esperar();

    expect(servicio.deshacer).toHaveBeenCalledWith(2026, 1, 'error de captura');
  });

  it('guarda el porcentaje solo si cambió', async () => {
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({ isConfirmed: true, value: '' } as any));
    component.guardarPorcentaje();
    expect(servicio.guardarPorcentaje).not.toHaveBeenCalled();

    component.porcentajeEditado = 0.75;
    expect(component.porcentajeModificado).toBeTrue();
    component.guardarPorcentaje();
    await esperar();

    expect(servicio.guardarPorcentaje).toHaveBeenCalledWith(0.75, undefined);
    expect(component.porcentajeEditado).toBe(0.75);
  });

  it('muestra el error del servidor cuando no se puede liquidar', async () => {
    servicio.liquidar.and.returnValue(throwError({ error: { message: 'Ya está liquidado' } }));
    const fire = spyOn(Swal, 'fire').and.callFake(((opciones: any) => opciones && opciones.confirmButtonText === 'Liquidar'
      ? Promise.resolve({ isConfirmed: true }) : Promise.resolve({})) as any);

    component.liquidar();
    await esperar();

    expect(fire).toHaveBeenCalledWith('No se pudo liquidar', 'Ya está liquidado', 'error');
    expect(component.trabajando).toBeFalse();
  });
});

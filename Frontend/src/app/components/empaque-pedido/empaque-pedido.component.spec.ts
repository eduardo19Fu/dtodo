import { of, throwError } from 'rxjs';
import { convertToParamMap } from '@angular/router';

import { EmpaqueDto, LineaEmpaqueDto } from '../../dtos/empaque-dto';
import { EmpaquePedidoComponent } from './empaque-pedido.component';
import Swal from 'sweetalert2';

describe('EmpaquePedidoComponent', () => {
  let servicio: any;
  let auth: any;
  let component: EmpaquePedidoComponent;

  function linea(valores: Partial<LineaEmpaqueDto> = {}): LineaEmpaqueDto {
    return Object.assign(new LineaEmpaqueDto(), {
      idEmpaqueDetalle: 1, idDetalle: 10, idProducto: 1, codigo: 'A1', producto: 'Papel china', cantidadPedida: 5, cantidadEmpacada: 0,
      motivoFaltante: null, observacionFaltante: null, lineaEliminada: false, observacion: null
    }, valores);
  }

  function empaque(valores: Partial<EmpaqueDto> = {}): EmpaqueDto {
    return Object.assign(new EmpaqueDto(), {
      idEmpaque: 7, idProforma: 3, noProforma: '3P', cliente: 'Cliente', ruta: 'Ruta 1', modalidadEntrega: 'RUTA', estadoPedido: 'LISTO_PARA_EMPAQUE',
      estado: 'ABIERTO', sucursal: 'Central', totalPedido: 100, lineas: [linea(), linea({ idEmpaqueDetalle: 2, codigo: 'B2', producto: 'Lápiz', cantidadPedida: 2 })]
    }, valores);
  }

  async function esperar(): Promise<void> {
    await Promise.resolve();
    await Promise.resolve();
  }

  beforeEach(() => {
    servicio = {
      abrir: jasmine.createSpy('abrir').and.returnValue(of(empaque())),
      guardar: jasmine.createSpy('guardar').and.returnValue(of(empaque())),
      cerrar: jasmine.createSpy('cerrar').and.returnValue(of(empaque({ estado: 'CERRADO', estadoPedido: 'EMPACADA' }))),
      reabrir: jasmine.createSpy('reabrir').and.returnValue(of(empaque()))
    };
    auth = { hasRole: (rol: string) => rol === 'ROLE_ADMIN' };
    component = new EmpaquePedidoComponent({ snapshot: { paramMap: convertToParamMap({ id: '3' }) } } as any, servicio, auth);
    component.ngOnInit();
  });

  it('abre el empaque del pedido de la ruta', () => {
    expect(servicio.abrir).toHaveBeenCalledWith(3);
    expect(component.abierto).toBeTrue();
    expect(component.totalPedidas).toBe(7);
  });

  it('el escáner suma una unidad a la línea con ese código y avisa si no está en el pedido', () => {
    component.codigo = ' a1 ';
    component.escanear();

    expect(component.empaque.lineas[0].cantidadEmpacada).toBe(1);
    expect(component.mensajeEscaneo.ok).toBeTrue();

    component.codigo = 'ZZ';
    component.escanear();
    expect(component.mensajeEscaneo.ok).toBeFalse();
    expect(component.empaque.lineas[0].cantidadEmpacada).toBe(1);
  });

  it('el escáner no pasa de lo pedido', () => {
    component.empaque.lineas[1].cantidadEmpacada = 2;

    component.codigo = 'B2';
    component.escanear();

    expect(component.empaque.lineas[1].cantidadEmpacada).toBe(2);
    expect(component.mensajeEscaneo.texto).toContain('ya está completo');
  });

  it('con el mismo código en dos líneas sigue por la que todavía no está completa', () => {
    component.empaque.lineas = [linea({ cantidadPedida: 1, cantidadEmpacada: 1 }), linea({ idEmpaqueDetalle: 9, cantidadPedida: 3 })];

    component.codigo = 'A1';
    component.escanear();

    expect(component.empaque.lineas[1].cantidadEmpacada).toBe(1);
  });

  it('corrige lo escrito a un entero entre cero y lo pedido', () => {
    const papel = component.empaque.lineas[0];
    papel.cantidadEmpacada = 9;
    component.corregir(papel);
    expect(papel.cantidadEmpacada).toBe(5);

    papel.cantidadEmpacada = -3;
    component.corregir(papel);
    expect(papel.cantidadEmpacada).toBe(0);

    papel.cantidadEmpacada = 2.7;
    component.corregir(papel);
    expect(papel.cantidadEmpacada).toBe(2);
  });

  it('completar todo llena lo pedido y quita los motivos', () => {
    component.empaque.lineas[0].motivoFaltante = 'DANADO';

    component.completarTodo();

    expect(component.totalEmpacadas).toBe(7);
    expect(component.empaque.lineas[0].motivoFaltante).toBeNull();
    expect(component.puedeCerrar).toBeTrue();
  });

  it('no deja cerrar sin nada empacado ni con faltantes sin motivo', () => {
    expect(component.puedeCerrar).toBeFalse();
    expect(component.motivoSinCerrar).toContain('al menos un producto');

    component.empaque.lineas[0].cantidadEmpacada = 3;
    expect(component.puedeCerrar).toBeFalse();
    expect(component.motivoSinCerrar).toContain('por qué faltó');

    component.empaque.lineas[0].motivoFaltante = 'SIN_EXISTENCIA';
    component.empaque.lineas[1].cantidadEmpacada = 2;
    expect(component.puedeCerrar).toBeTrue();
  });

  it('el motivo «Otro» pide una explicación', () => {
    component.empaque.lineas[0].cantidadEmpacada = 3;
    component.empaque.lineas[0].motivoFaltante = 'OTRO';
    component.empaque.lineas[1].cantidadEmpacada = 2;
    expect(component.puedeCerrar).toBeFalse();

    component.empaque.lineas[0].observacionFaltante = 'Se mojó la caja';
    expect(component.puedeCerrar).toBeTrue();
  });

  it('cierra con lo contado cuando el usuario confirma', async () => {
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({ isConfirmed: true } as any));
    component.completarTodo();

    component.cerrar();
    await esperar();

    const cuenta = servicio.cerrar.calls.mostRecent().args[1];
    expect(servicio.cerrar.calls.mostRecent().args[0]).toBe(7);
    expect(cuenta.lineas.length).toBe(2);
    expect(cuenta.lineas[0]).toEqual({ idEmpaqueDetalle: 1, cantidadEmpacada: 5, motivoFaltante: null, observacionFaltante: null });
    expect(component.abierto).toBeFalse();
  });

  it('muestra el error del servidor cuando no se puede cerrar', async () => {
    servicio.cerrar.and.returnValue(throwError({ error: { message: 'No hay existencias' } }));
    const fire = spyOn(Swal, 'fire').and.callFake(((opciones: any) => opciones && opciones.confirmButtonText === 'Cerrar empaque'
      ? Promise.resolve({ isConfirmed: true }) : Promise.resolve({})) as any);
    component.completarTodo();

    component.cerrar();
    await esperar();

    expect(fire).toHaveBeenCalledWith('No se pudo cerrar el empaque', 'No hay existencias', 'error');
    expect(component.trabajando).toBeFalse();
  });

  it('solo el administrador reabre, y solo mientras el pedido sigue empacado', () => {
    component.empaque = empaque({ estado: 'CERRADO', estadoPedido: 'EMPACADA' });
    expect(component.puedeReabrir).toBeTrue();

    component.empaque = empaque({ estado: 'CERRADO', estadoPedido: 'EN_RUTA' });
    expect(component.puedeReabrir).toBeFalse();

    component.empaque = empaque({ estado: 'CERRADO', estadoPedido: 'EMPACADA' });
    auth.hasRole = () => false;
    expect(component.puedeReabrir).toBeFalse();
  });

  it('reabrir manda el motivo', async () => {
    component.empaque = empaque({ estado: 'CERRADO', estadoPedido: 'EMPACADA' });
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({ isConfirmed: true, value: ' se encontró ' } as any));

    component.reabrir();
    await esperar();

    expect(servicio.reabrir).toHaveBeenCalledWith(7, 'se encontró');
  });
});

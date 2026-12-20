import { of, throwError } from 'rxjs';
import { convertToParamMap } from '@angular/router';

import { BultoDto } from '../../dtos/bulto-dto';
import { EmpaqueDto, LineaEmpaqueDto } from '../../dtos/empaque-dto';
import { EmpaquePedidoComponent } from './empaque-pedido.component';
import Swal from 'sweetalert2';

describe('EmpaquePedidoComponent', () => {
  let servicio: any;
  let bultoServicio: any;
  let auth: any;
  let component: EmpaquePedidoComponent;

  function linea(valores: Partial<LineaEmpaqueDto> = {}): LineaEmpaqueDto {
    return Object.assign(new LineaEmpaqueDto(), {
      idEmpaqueDetalle: 1, idDetalle: 10, idProducto: 1, codigo: 'A1', producto: 'Papel china', cantidadPedida: 5, cantidadEmpacada: 0,
      motivoFaltante: null, observacionFaltante: null, lineaEliminada: false, observacion: null
    }, valores);
  }

  function bulto(valores: Partial<BultoDto> = {}): BultoDto {
    return Object.assign(new BultoDto(), {
      idBulto: 50, idCliente: 7, cliente: 'Cliente', numero: 1, total: 3, estado: 'ABIERTO', etiquetaDesactualizada: false, usuario: null,
      fechaCreacion: '2026-12-02T09:30:00', lineas: []
    }, valores);
  }

  function empaque(valores: Partial<EmpaqueDto> = {}): EmpaqueDto {
    return Object.assign(new EmpaqueDto(), {
      idEmpaque: 7, idProforma: 3, noProforma: '3P', cliente: 'Cliente', ruta: 'Ruta 1', modalidadEntrega: 'RUTA', estadoPedido: 'LISTO_PARA_EMPAQUE',
      estado: 'ABIERTO', sucursal: 'Central', totalPedido: 100, cajasEstimadas: null, bultos: [], bultoCerrado: null,
      lineas: [linea(), linea({ idEmpaqueDetalle: 2, codigo: 'B2', producto: 'Lápiz', cantidadPedida: 2 })]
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
      fijarCajas: jasmine.createSpy('fijarCajas').and.callFake((_: number, cajas: number) => of(empaque({ cajasEstimadas: cajas }))),
      agregarAlBulto: jasmine.createSpy('agregarAlBulto').and.returnValue(of(empaque())),
      fijarEnBulto: jasmine.createSpy('fijarEnBulto').and.returnValue(of(empaque())),
      cerrarBulto: jasmine.createSpy('cerrarBulto').and.returnValue(of(empaque({ bultoCerrado: 50 }))),
      eliminarBulto: jasmine.createSpy('eliminarBulto').and.returnValue(of(empaque())),
      cerrar: jasmine.createSpy('cerrar').and.returnValue(of(empaque({ estado: 'CERRADO', estadoPedido: 'EMPACADA' }))),
      reabrir: jasmine.createSpy('reabrir').and.returnValue(of(empaque()))
    };
    bultoServicio = { etiqueta: jasmine.createSpy('etiqueta').and.returnValue(of({ body: new Blob(['x']) })) };
    auth = { hasRole: (rol: string) => rol === 'ROLE_ADMIN' };
    component = new EmpaquePedidoComponent({ snapshot: { paramMap: convertToParamMap({ id: '3' }) } } as any, servicio, bultoServicio, auth);
    component.ngOnInit();
  });

  afterEach(() => component.ngOnDestroy());

  it('abre el empaque del pedido de la ruta', () => {
    expect(servicio.abrir).toHaveBeenCalledWith(3);
    expect(component.abierto).toBeTrue();
    expect(component.totalPedidas).toBe(7);
    expect(component.numeroBultoActual).toBe(1);
  });

  it('el escáner suma una unidad al bulto abierto y avisa si el código no está en el pedido', () => {
    component.codigo = ' a1 ';
    component.escanear();

    expect(servicio.agregarAlBulto).toHaveBeenCalledWith(7, 1, 1);
    expect(component.mensajeEscaneo.ok).toBeTrue();

    component.codigo = 'ZZ';
    component.escanear();
    expect(component.mensajeEscaneo.ok).toBeFalse();
    expect(servicio.agregarAlBulto.calls.count()).toBe(1);
  });

  it('el escáner no pasa de lo pedido', () => {
    component.empaque.lineas[1].cantidadEmpacada = 2;

    component.codigo = 'B2';
    component.escanear();

    expect(servicio.agregarAlBulto).not.toHaveBeenCalled();
    expect(component.mensajeEscaneo.texto).toContain('ya está completo');
  });

  it('agrega al bulto lo escrito (1 si está vacío) y el resto de una línea', () => {
    const papel = component.empaque.lineas[0];
    component.agregar[1] = 3;
    component.agregarAlBulto(papel);
    expect(servicio.agregarAlBulto).toHaveBeenCalledWith(7, 1, 3);

    component.agregarElResto(papel);
    expect(servicio.agregarAlBulto).toHaveBeenCalledWith(7, 1, 5);
  });

  it('no deja agregar más de lo que falta de un producto', () => {
    const papel = component.empaque.lineas[0];
    papel.cantidadEmpacada = 4;
    component.agregar[1] = 3;

    expect(component.puedeAgregar(papel)).toBeFalse();
    component.agregar[1] = 1;
    expect(component.puedeAgregar(papel)).toBeTrue();
  });

  it('atiende en orden las operaciones seguidas del escáner', () => {
    component.codigo = 'A1';
    component.escanear();
    component.codigo = 'A1';
    component.escanear();

    expect(servicio.agregarAlBulto.calls.count()).toBe(2);
    expect(component.pendientes).toBe(0);
  });

  it('guarda las cajas estimadas solo si son un entero válido', () => {
    component.cajas = 0;
    component.guardarCajas();
    expect(servicio.fijarCajas).not.toHaveBeenCalled();

    component.cajas = 3;
    component.guardarCajas();
    expect(servicio.fijarCajas).toHaveBeenCalledWith(7, 3);
    expect(component.empaque.cajasEstimadas).toBe(3);
  });

  it('no deja cerrar el bulto sin cajas estimadas ni vacío', () => {
    component.empaque = empaque({ bultos: [bulto({ lineas: [{ idEmpaqueDetalle: 1, idProforma: 3, noProforma: '3P', codigo: 'A1', producto: 'Papel china', cantidad: 2 }] })] });
    expect(component.unidadesBultoAbierto).toBe(2);
    expect(component.puedeCerrarBulto).toBeFalse();
    expect(component.motivoSinCerrarBulto).toContain('cuántas cajas');

    component.empaque.cajasEstimadas = 3;
    expect(component.puedeCerrarBulto).toBeTrue();

    component.empaque = empaque({ cajasEstimadas: 3, bultos: [bulto()] });
    expect(component.puedeCerrarBulto).toBeFalse();
  });

  it('al cerrar el bulto imprime su etiqueta', () => {
    spyOn(window, 'open');
    component.empaque = empaque({ cajasEstimadas: 3, bultos: [bulto({ lineas: [{ idEmpaqueDetalle: 1, idProforma: 3, noProforma: '3P', codigo: 'A1', producto: 'Papel china', cantidad: 2 }] })] });

    component.cerrarBulto();

    expect(servicio.cerrarBulto).toHaveBeenCalledWith(7);
    expect(bultoServicio.etiqueta).toHaveBeenCalledWith(50);
    expect(window.open).toHaveBeenCalled();
  });

  it('corrige o quita lo que lleva un bulto', () => {
    const abierto = bulto({ lineas: [{ idEmpaqueDetalle: 1, idProforma: 3, noProforma: '3P', codigo: 'A1', producto: 'Papel china', cantidad: 4 }] });
    component.empaque = empaque({ bultos: [abierto] });

    component.corregirEnBulto(abierto, abierto.lineas[0], 2 as any);
    expect(servicio.fijarEnBulto).toHaveBeenCalledWith(7, 50, 1, 2);

    component.quitarDelBulto(abierto, abierto.lineas[0]);
    expect(servicio.fijarEnBulto).toHaveBeenCalledWith(7, 50, 1, 0);
  });

  it('solo deja deshacer el último bulto', () => {
    const primero = bulto({ idBulto: 50, numero: 1, estado: 'CERRADO' });
    const ultimo = bulto({ idBulto: 51, numero: 2, estado: 'CERRADO' });
    component.empaque = empaque({ cajasEstimadas: 2, bultos: [primero, ultimo] });

    expect(component.puedeDeshacer(primero)).toBeFalse();
    expect(component.puedeDeshacer(ultimo)).toBeTrue();
  });

  it('no deja cerrar el empaque con un bulto abierto con productos ni con faltantes sin motivo', () => {
    component.empaque = empaque({
      cajasEstimadas: 1,
      bultos: [bulto({ lineas: [{ idEmpaqueDetalle: 1, idProforma: 3, noProforma: '3P', codigo: 'A1', producto: 'Papel china', cantidad: 5 }] })]
    });
    component.empaque.lineas[0].cantidadEmpacada = 5;
    expect(component.puedeCerrar).toBeFalse();
    expect(component.motivoSinCerrar).toContain('sigue abierto');

    component.empaque.bultos[0].estado = 'CERRADO';
    expect(component.puedeCerrar).toBeFalse();
    expect(component.motivoSinCerrar).toContain('por qué faltó');

    component.empaque.lineas[1].motivoFaltante = 'SIN_EXISTENCIA';
    expect(component.puedeCerrar).toBeTrue();
  });

  it('avisa qué etiquetas hay que reimprimir', () => {
    component.empaque = empaque({ bultos: [bulto({ estado: 'CERRADO', etiquetaDesactualizada: true }), bulto({ idBulto: 51, numero: 2, estado: 'CERRADO' })] });

    expect(component.etiquetasDesactualizadas.length).toBe(1);
  });

  it('cierra el empaque cuando el usuario confirma', async () => {
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({ isConfirmed: true } as any));
    component.empaque = empaque({ cajasEstimadas: 1, bultos: [bulto({ estado: 'CERRADO' })] });
    component.empaque.lineas[0].cantidadEmpacada = 5;
    component.empaque.lineas[1].cantidadEmpacada = 2;

    component.cerrar();
    await esperar();

    expect(servicio.cerrar).toHaveBeenCalled();
    expect(component.abierto).toBeFalse();
  });

  it('muestra el error del servidor cuando no se puede agregar al bulto', () => {
    servicio.agregarAlBulto.and.returnValue(throwError({ error: { message: 'No caben 9 más' } }));
    const fire = spyOn(Swal, 'fire');

    component.agregarAlBulto(component.empaque.lineas[0], 9);

    expect(fire).toHaveBeenCalledWith('No se pudo agregar al bulto', 'No caben 9 más', 'error');
    expect(component.pendientes).toBe(0);
  });

  it('solo el administrador reabre, y solo mientras el pedido sigue empacado', () => {
    component.empaque = empaque({ estado: 'CERRADO', estadoPedido: 'EMPACADA' });
    expect(component.puedeReabrir).toBeTrue();

    component.empaque = empaque({ estado: 'CERRADO', estadoPedido: 'EN_RUTA' });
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

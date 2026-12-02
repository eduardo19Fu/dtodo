import { of, throwError } from 'rxjs';

import { LineaPendienteDto, PendienteBultoDto } from '../../dtos/bulto-dto';
import { BultosComponent } from './bultos.component';
import Swal from 'sweetalert2';

describe('BultosComponent', () => {
  let servicio: any;
  let component: BultosComponent;

  function linea(valores: Partial<LineaPendienteDto> = {}): LineaPendienteDto {
    return Object.assign(new LineaPendienteDto(), {
      idEmpaqueDetalle: 1, idProforma: 10, noProforma: '10P', codigo: 'A1', producto: 'Papel china', empacada: 10, enBultos: 2, pendiente: 8
    }, valores);
  }

  function pendiente(): PendienteBultoDto {
    return Object.assign(new PendienteBultoDto(), {
      idCliente: 7, cliente: 'Cliente', lineas: [linea(), linea({ idEmpaqueDetalle: 2, idProforma: 11, noProforma: '11P', producto: 'Lápiz', empacada: 4, enBultos: 0, pendiente: 4 })],
      bultos: []
    });
  }

  async function esperar(): Promise<void> {
    await Promise.resolve();
    await Promise.resolve();
  }

  beforeEach(() => {
    servicio = {
      clientes: jasmine.createSpy('clientes').and.returnValue(of([{ idCliente: 7, cliente: 'Cliente', pedidos: 2 }])),
      delCliente: jasmine.createSpy('delCliente').and.callFake(() => of(pendiente())),
      crear: jasmine.createSpy('crear').and.returnValue(of({ idBulto: 5, numero: 1, totalDelDia: 1, lineas: [] })),
      eliminar: jasmine.createSpy('eliminar').and.returnValue(of(null)),
      etiqueta: jasmine.createSpy('etiqueta').and.returnValue(of({ body: new Blob(['x']) }))
    };
    component = new BultosComponent(servicio);
    component.ngOnInit();
    component.idCliente = 7;
    component.elegirCliente();
  });

  it('carga los clientes con pedidos empacados y las líneas pendientes del elegido', () => {
    expect(component.clientes.length).toBe(1);
    expect(servicio.delCliente).toHaveBeenCalledWith(7);
    expect(component.pendiente.lineas.length).toBe(2);
    expect(component.unidadesPendientes).toBe(12);
  });

  it('corrige lo que se pone en el bulto a un entero entre cero y lo pendiente', () => {
    const papel = component.pendiente.lineas[0];
    papel.enEsteBulto = 99;
    component.corregir(papel);
    expect(papel.enEsteBulto).toBe(8);

    papel.enEsteBulto = -2;
    component.corregir(papel);
    expect(papel.enEsteBulto).toBe(0);
  });

  it('un bulto mezcla pedidos del mismo cliente y lista cuáles lleva', () => {
    component.pendiente.lineas[0].enEsteBulto = 3;
    component.pendiente.lineas[1].enEsteBulto = 2;

    expect(component.unidadesEnEsteBulto).toBe(5);
    expect(component.pedidosDelBulto).toBe('10P, 11P');
  });

  it('poner todo llena lo pendiente de cada línea', () => {
    component.ponerTodo();

    expect(component.unidadesEnEsteBulto).toBe(12);
  });

  it('arma el bulto solo con las líneas que llevan algo y abre la etiqueta', () => {
    spyOn(window, 'open');
    component.pendiente.lineas[0].enEsteBulto = 3;

    component.armarBulto();

    expect(servicio.crear).toHaveBeenCalledWith(7, { lineas: [{ idEmpaqueDetalle: 1, cantidad: 3 }] });
    expect(servicio.etiqueta).toHaveBeenCalledWith(5);
    expect(window.open).toHaveBeenCalled();
  });

  it('muestra el error del servidor cuando no se puede armar el bulto', () => {
    servicio.crear.and.returnValue(throwError({ error: { message: 'Solo quedan 2' } }));
    const fire = spyOn(Swal, 'fire');
    component.pendiente.lineas[0].enEsteBulto = 3;

    component.armarBulto();

    expect(fire).toHaveBeenCalledWith('No se pudo armar el bulto', 'Solo quedan 2', 'error');
    expect(component.trabajando).toBeFalse();
  });

  it('deshace un bulto cuando el usuario confirma', async () => {
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({ isConfirmed: true } as any));

    component.deshacer({ idBulto: 5, numero: 1 } as any);
    await esperar();

    expect(servicio.eliminar).toHaveBeenCalledWith(5);
  });
});

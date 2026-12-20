import { of, throwError } from 'rxjs';

import { BultoDto } from '../../dtos/bulto-dto';
import { BultosComponent } from './bultos.component';
import Swal from 'sweetalert2';

describe('BultosComponent', () => {
  let servicio: any;
  let component: BultosComponent;

  function bulto(valores: Partial<BultoDto> = {}): BultoDto {
    return Object.assign(new BultoDto(), {
      idBulto: 5, idCliente: 7, cliente: 'Cliente', numero: 1, total: 3, estado: 'CERRADO', etiquetaDesactualizada: false, usuario: 'Bodega',
      fechaCreacion: '2026-12-02T09:30:00',
      lineas: [{ idEmpaqueDetalle: 1, idProforma: 10, noProforma: '10P', codigo: 'A1', producto: 'Papel china', cantidad: 6 },
        { idEmpaqueDetalle: 2, idProforma: 10, noProforma: '10P', codigo: 'B2', producto: 'Lápiz', cantidad: 2 }]
    }, valores);
  }

  beforeEach(() => {
    servicio = {
      clientes: jasmine.createSpy('clientes').and.returnValue(of([{ idCliente: 7, cliente: 'Cliente', pedidos: 1 }])),
      delCliente: jasmine.createSpy('delCliente').and.returnValue(of([bulto(), bulto({ idBulto: 6, numero: 2 })])),
      etiqueta: jasmine.createSpy('etiqueta').and.returnValue(of({ body: new Blob(['x']) }))
    };
    component = new BultosComponent(servicio);
    component.ngOnInit();
  });

  it('carga los clientes con pedidos empacados y los bultos del elegido', () => {
    component.idCliente = 7;
    component.elegirCliente();

    expect(component.clientes.length).toBe(1);
    expect(servicio.delCliente).toHaveBeenCalledWith(7);
    expect(component.bultos.length).toBe(2);
    expect(component.unidadesDe(component.bultos[0])).toBe(8);
    expect(component.pedidosDe(component.bultos[0])).toBe('10P');
  });

  it('reimprime la etiqueta del bulto', () => {
    spyOn(window, 'open');

    component.imprimirEtiqueta(bulto());

    expect(servicio.etiqueta).toHaveBeenCalledWith(5);
    expect(window.open).toHaveBeenCalled();
  });

  it('muestra el error del servidor cuando no se puede generar la etiqueta', () => {
    servicio.etiqueta.and.returnValue(throwError({ error: { message: 'El bulto está abierto' } }));
    const fire = spyOn(Swal, 'fire');

    component.imprimirEtiqueta(bulto());

    expect(fire).toHaveBeenCalledWith('No se pudo generar la etiqueta', 'El bulto está abierto', 'error');
  });
});

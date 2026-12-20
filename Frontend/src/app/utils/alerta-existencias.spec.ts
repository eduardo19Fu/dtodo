import Swal from 'sweetalert2';
import { mostrarAlertaExistencias } from './alerta-existencias';

describe('mostrarAlertaExistencias', () => {
  it('no abre el aviso si no hay productos sin existencias', () => {
    const fire = spyOn(Swal, 'fire');
    mostrarAlertaExistencias([], 'intro', 'nota');
    expect(fire).not.toHaveBeenCalled();
  });

  it('lista código y nombre de cada producto, escapando el texto', () => {
    const fire = spyOn(Swal, 'fire').and.returnValue(Promise.resolve({} as any));
    mostrarAlertaExistencias([{ codigo: 'A-1', nombre: 'Cuaderno <b>', solicitadas: 5, disponibles: 0 }], 'intro', 'nota');
    const html = (fire.calls.mostRecent().args[0] as any).html as string;
    expect(html).toContain('A-1');
    expect(html).toContain('Cuaderno &lt;b&gt;');
    expect(html).toContain('stock-alert-product-name');
  });
});

import Swal from 'sweetalert2';

/** Producto que no cuenta con las existencias necesarias para el documento que se va a afectar. */
export interface ProductoSinExistencias {
  codigo: string;
  nombre: string;
  solicitadas: number;
  disponibles: number;
}

function escapar(valor: string): string {
  const elemento = document.createElement('div');
  elemento.textContent = valor == null ? '' : String(valor);
  return elemento.innerHTML;
}

/**
 * Aviso estándar de productos sin existencias (código y nombre, solicitadas contra disponibles).
 * Lo usan la facturación y el empaque; el estilo vive en `styles.css` (`stock-alert-*`).
 */
export function mostrarAlertaExistencias(productos: ProductoSinExistencias[], intro: string, nota: string,
                                         confirmar = 'Revisar productos'): Promise<unknown> {
  if (productos.length === 0) {
    return Promise.resolve();
  }
  const listado = productos.map(item => `<article class="stock-alert-product">
        <div class="stock-alert-product-code">
          <span>Código de producto</span>
          <strong>${escapar(item.codigo)}</strong>
          <em class="stock-alert-product-name">${escapar(item.nombre)}</em>
        </div>
        <div class="stock-alert-quantities">
          <span><small>Solicitadas</small><strong>${item.solicitadas}</strong></span>
          <i class="fas fa-long-arrow-alt-right" aria-hidden="true"></i>
          <span><small>Disponibles</small><strong>${item.disponibles}</strong></span>
        </div>
      </article>`).join('');

  return Swal.fire({
    title: 'Revisa las existencias',
    html: `<p class="stock-alert-intro">${escapar(intro)}</p>
        <div class="stock-alert-products">${listado}</div>
        <p class="stock-alert-note">
          <i class="fas fa-info-circle" aria-hidden="true"></i>
          ${escapar(nota)}
        </p>`,
    icon: 'warning',
    confirmButtonText: confirmar,
    width: 560,
    buttonsStyling: false,
    customClass: {
      popup: 'stock-alert-popup',
      icon: 'stock-alert-icon',
      title: 'stock-alert-title',
      htmlContainer: 'stock-alert-content',
      actions: 'stock-alert-actions',
      confirmButton: 'stock-alert-confirm'
    }
  });
}

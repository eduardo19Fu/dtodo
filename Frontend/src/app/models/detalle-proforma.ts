import { importeConDescuento, precioUnitarioConDescuento } from './precio-con-descuento';
import { TipoDescuento } from '../dtos/descuento-dto';
import { Producto } from './producto';

export class DetalleProforma {

    idDetalle: number;
    cantidad = 1;
    subTotal: number;
    descuento: number;
    subTotalDescuento: number;
    nuevoPrecioVenta: number;

    /** Precio unitario al registrar la línea; lo completa el servidor (nulo en líneas anteriores). */
    precioUnitario?: number | null;
    /** De dónde sale el descuento: lo elige el usuario y el servidor verifica que coincida con el porcentaje. */
    tipoDescuento?: TipoDescuento | null;
    /** Porcentaje que sugería el sistema; lo completa el servidor. */
    porcentajeSugerido?: number | null;

    /** Nota de la línea (hasta 255 caracteres); sale impresa bajo el producto en la proforma mayorista. */
    observacion?: string | null;

    producto: Producto;

    public calcularImporte(): number{
        return this.producto.precioVenta * this.cantidad;
    }

    /** Metodo que calcula el nuevo precio venta con o sin descuento aplicado
     * @returns Precio unitario con el descuento, a tres decimales (Q0.335)
     */
    public calcularNuevoPrecioVenta(): number {
        return precioUnitarioConDescuento(this.producto.precioVenta, this.descuento);
    }

    /**
     * Método que calcula el subTotal del item en caso de poseer o no descuento.
     * @returns subTotal con descuento aplicado
     */
    public calcularImporteDescuento(): number {
        return importeConDescuento(this.producto.precioVenta, this.descuento, this.cantidad);
    }
}

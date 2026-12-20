import { Producto } from './producto';
import { importeConDescuento, precioUnitarioConDescuento } from './precio-con-descuento';

export class DetalleFactura {
    idDetalle: number;
    cantidad = 1;
    subTotal: number;
    descuento: number;
    subTotalDescuento: number;

    producto: Producto;

    public calcularImporte(): number{
        return this.producto.precioVenta * this.cantidad;

        // return this.producto.precioVenta * this.cantidad;
    }

    public calcularPrecioDescuento(): number{
        return precioUnitarioConDescuento(this.producto.precioVenta, this.descuento);
    }

    public calcularImporteDescuento(): number{
        return importeConDescuento(this.producto.precioVenta, this.descuento, this.cantidad);
    }
}

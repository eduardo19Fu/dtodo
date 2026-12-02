package xyz.pangosoft.dtodo.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Precio unitario con descuento a tres decimales (Q0.50 con 33 % queda en Q0.335) y el importe de una línea.
 * Debe dar exactamente lo mismo que {@code Frontend/src/app/models/precio-con-descuento.ts}.
 */
public final class PrecioConDescuento {

    private static final BigDecimal CIEN = new BigDecimal("100");
    /** Un porcentaje con cuatro decimales (precio mayorista fijo: 9.9998 %) deja un error de hasta Q0.0005: se vuelve al precio de centavos. */
    private static final BigDecimal MARGEN_AJUSTE = new BigDecimal("0.0006");

    private PrecioConDescuento() {
    }

    /** Precio unitario con el descuento aplicado, a tres decimales. */
    public static BigDecimal unitario(BigDecimal precio, BigDecimal descuento) {
        if (descuento == null || descuento.signum() <= 0) {
            return precio;
        }
        BigDecimal exacto = precio.subtract(precio.multiply(descuento).divide(CIEN, 10, RoundingMode.HALF_UP));
        BigDecimal centavos = exacto.setScale(2, RoundingMode.HALF_UP);
        if (exacto.subtract(centavos).abs().compareTo(MARGEN_AJUSTE) < 0) {
            return centavos;
        }
        return exacto.setScale(3, RoundingMode.HALF_UP);
    }

    /** Importe de la línea: el precio unitario con descuento por la cantidad, redondeado a centavos. */
    public static BigDecimal importe(BigDecimal precio, BigDecimal descuento, int cantidad) {
        return unitario(precio, descuento).multiply(new BigDecimal(cantidad)).setScale(2, RoundingMode.HALF_UP);
    }
}

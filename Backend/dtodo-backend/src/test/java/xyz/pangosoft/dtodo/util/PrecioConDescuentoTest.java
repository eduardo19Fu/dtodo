package xyz.pangosoft.dtodo.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PrecioConDescuentoTest {

    private static BigDecimal bd(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void elPapelChinaConFardoQuedaEnTresDecimales() {
        assertEquals(bd("0.335"), PrecioConDescuento.unitario(bd("0.50"), bd("33")));
        assertEquals(bd("33.50"), PrecioConDescuento.importe(bd("0.50"), bd("33"), 100));
    }

    @Test
    void sinDescuentoSeConservaElPrecio() {
        assertEquals(bd("12.50"), PrecioConDescuento.unitario(bd("12.50"), BigDecimal.ZERO));
        assertEquals(bd("12.50"), PrecioConDescuento.unitario(bd("12.50"), null));
    }

    @Test
    void unPrecioMayoristaFijoNoSeEnsuciaConElPorcentajeDeCuatroDecimales() {
        // El precio fijo se guarda como un porcentaje con cuatro decimales; al volver a calcular el precio no debe salir Q486.190
        BigDecimal lista = bd("540.21");
        BigDecimal fijo = bd("486.19");
        BigDecimal porcentaje = BigDecimal.ONE.subtract(fijo.divide(lista, 12, java.math.RoundingMode.HALF_UP))
                .multiply(bd("100")).setScale(4, java.math.RoundingMode.HALF_UP);

        assertEquals(fijo, PrecioConDescuento.unitario(lista, porcentaje));
    }

    @Test
    void elImporteSeRedondeaUnaSolaVezAlFinal() {
        // 0.335 x 3 = 1.005 -> Q1.01 (y no 3 x 0.34 = 1.02 ni 3 x 0.33 = 0.99)
        assertEquals(bd("1.01"), PrecioConDescuento.importe(bd("0.50"), bd("33"), 3));
        assertEquals(bd("0.34"), PrecioConDescuento.importe(bd("0.50"), bd("33"), 1));
    }
}

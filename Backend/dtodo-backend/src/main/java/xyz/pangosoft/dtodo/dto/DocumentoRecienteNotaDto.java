package xyz.pangosoft.dtodo.dto;

import java.math.BigDecimal;
import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Factura o proforma reciente de un cliente, ofrecida como origen al crear una nota de crédito
 * para no tener que digitar el correlativo y la serie.
 */
@Getter
@AllArgsConstructor
public class DocumentoRecienteNotaDto {

    private Long idDocumento;
    private String numero;
    private String serie;
    private Date fecha;
    private BigDecimal total;
}

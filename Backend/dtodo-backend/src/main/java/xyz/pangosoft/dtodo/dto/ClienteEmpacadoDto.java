package xyz.pangosoft.dtodo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Un cliente con pedidos empacados, para elegir de quién se arman los bultos. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClienteEmpacadoDto {
    private Integer idCliente;
    private String cliente;
    private long pedidos;
}

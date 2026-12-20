package xyz.pangosoft.dtodo.service;

import java.util.List;

import xyz.pangosoft.dtodo.dto.BultoDto;
import xyz.pangosoft.dtodo.dto.ClienteEmpacadoDto;

/**
 * Consulta de los bultos del empaque digital. Los bultos se arman durante el empaque (ver {@link IEmpaqueService}); aquí solo se repasan
 * los de los pedidos empacados y se imprime su etiqueta de 80 mm. Las reglas responden 422.
 */
public interface IBultoService {

    /** Los clientes con pedidos empacados. */
    List<ClienteEmpacadoDto> clientes();

    /** Los bultos de los pedidos empacados del cliente (los que todavía no salen a ruta). */
    List<BultoDto> delCliente(Integer idCliente);

    /** Los bultos de un pedido. */
    List<BultoDto> delPedido(Long idProforma);

    /** La etiqueta térmica de 80 mm de un bulto cerrado, en PDF. */
    byte[] etiqueta(Long idBulto);
}

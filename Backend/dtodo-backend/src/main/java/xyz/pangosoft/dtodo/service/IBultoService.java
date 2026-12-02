package xyz.pangosoft.dtodo.service;

import java.util.List;

import xyz.pangosoft.dtodo.dto.BultoDto;
import xyz.pangosoft.dtodo.dto.ClienteEmpacadoDto;
import xyz.pangosoft.dtodo.dto.CrearBultoDto;
import xyz.pangosoft.dtodo.dto.PendienteBultoDto;

/**
 * Bultos del empaque digital. Un bulto lleva lo empacado de uno o varios pedidos del mismo cliente (de pedidos ya empacados que no han
 * salido a ruta) y tiene una etiqueta de 80 mm con el cliente, la ruta, los pedidos y «Bulto n de total». Las reglas responden 422.
 */
public interface IBultoService {

    /** Los clientes con pedidos empacados, para elegir de quién se arman los bultos. */
    List<ClienteEmpacadoDto> clientes();

    /** Lo empacado del cliente que falta poner en bultos y los bultos que ya tiene. */
    PendienteBultoDto delCliente(Integer idCliente);

    /** Arma un bulto con las unidades indicadas; no admite más de lo empacado pendiente ni líneas de otro cliente. */
    BultoDto crear(Integer idCliente, CrearBultoDto solicitud);

    /** Deshace un bulto (por ejemplo, para corregirlo) mientras sus pedidos sigan empacados. */
    void eliminar(Long idBulto);

    /** Los bultos de un pedido. */
    List<BultoDto> delPedido(Long idProforma);

    /** La etiqueta térmica de 80 mm del bulto, en PDF. */
    byte[] etiqueta(Long idBulto);
}

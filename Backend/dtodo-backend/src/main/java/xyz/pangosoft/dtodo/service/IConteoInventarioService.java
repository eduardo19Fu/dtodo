package xyz.pangosoft.dtodo.service;

import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import xyz.pangosoft.dtodo.dto.AbrirConteoRequest;
import xyz.pangosoft.dtodo.dto.CapturaConteoRequest;
import xyz.pangosoft.dtodo.dto.ConteoDiferenciaDto;
import xyz.pangosoft.dtodo.dto.ConteoDto;
import xyz.pangosoft.dtodo.dto.ConteoLineaDto;
import xyz.pangosoft.dtodo.dto.ConteoResumenDto;
import xyz.pangosoft.dtodo.model.enums.EstadoConteoEnum;
import xyz.pangosoft.dtodo.model.enums.TipoUbicacionConteoEnum;

/** Inventario de corte con movimientos paralelos. {@code tipos} limita lo que el usuario puede ver o capturar. */
public interface IConteoInventarioService {

    Page<ConteoDto> findListado(Collection<TipoUbicacionConteoEnum> tipos, EstadoConteoEnum estado, Pageable pageable);

    ConteoDto findById(Long idConteo, Collection<TipoUbicacionConteoEnum> tipos);

    Page<ConteoLineaDto> findLineas(Long idConteo, Collection<TipoUbicacionConteoEnum> tipos, String vista,
            String filtro, Pageable pageable);

    Page<ConteoDiferenciaDto> findDiferencias(Long idConteo, String vista, String filtro, Pageable pageable);

    ConteoResumenDto resumir(Long idConteo);

    ConteoDto abrir(AbrirConteoRequest request, Integer idUsuario);

    ConteoLineaDto capturar(Long idConteo, CapturaConteoRequest request, Collection<TipoUbicacionConteoEnum> tipos,
            Integer idUsuario);

    ConteoDto enviarARevision(Long idConteo);

    ConteoDto reabrir(Long idConteo);

    ConteoDto anular(Long idConteo, Integer idUsuario);

    ConteoDto aprobar(Long idConteo, Integer idUsuario);
}

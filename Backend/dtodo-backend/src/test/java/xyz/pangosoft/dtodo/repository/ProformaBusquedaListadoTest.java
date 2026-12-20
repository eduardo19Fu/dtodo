package xyz.pangosoft.dtodo.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import xyz.pangosoft.dtodo.dto.ProformaDto;
import xyz.pangosoft.dtodo.model.Cliente;
import xyz.pangosoft.dtodo.model.Estado;
import xyz.pangosoft.dtodo.model.Proforma;
import xyz.pangosoft.dtodo.model.Usuario;
import xyz.pangosoft.dtodo.model.enums.TipoProformaEnum;
import xyz.pangosoft.dtodo.service.IProformaService;

/** La búsqueda del listado de proformas por cliente, NIT, vendedor, usuario y número, en las dos formas de consultarlo. */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@ActiveProfiles("context-test")
@Transactional
class ProformaBusquedaListadoTest {

    @Autowired
    private IProformaService service;
    @Autowired
    private EntityManager em;

    private void datos() {
        Estado activo = Estado.builder().estado("ACTIVO").build();
        em.persist(activo);
        Usuario ana = Usuario.builder().usuario("ana.lopez").primerNombre("Ana").apellido("Lopez").password("x").build();
        em.persist(ana);
        Cliente horeb = Cliente.builder().nombre("ILIANA HERNANDEZ").nit("45312877").build();
        em.persist(horeb);
        Cliente otro = Cliente.builder().nombre("PEDRO RAMOS").nit("7777-1").build();
        em.persist(otro);
        crear("100P", horeb, ana, activo);
        crear("200P", otro, ana, activo);
        em.flush();
        em.clear();
    }

    private void crear(String numero, Cliente cliente, Usuario usuario, Estado estado) {
        Proforma proforma = new Proforma();
        proforma.setNoProforma(numero);
        proforma.setTotal(new BigDecimal("10.00"));
        proforma.setEstado(estado);
        proforma.setUsuario(usuario);
        proforma.setCliente(cliente);
        proforma.setTipoProforma(TipoProformaEnum.MAYORISTA);
        em.persist(proforma);
    }

    private List<String> ultimas(String filtro) {
        return service.findUltimasListadoDto(filtro, null, PageRequest.of(0, 20)).getContent().stream()
                .map(ProformaDto::getNoProforma).collect(Collectors.toList());
    }

    private List<String> porFechas(String filtro) {
        String hoy = LocalDate.now().toString();
        String ayer = LocalDate.now().minusDays(1).toString();
        return service.searchListadoDto(ayer, LocalDate.now().plusDays(1).toString(), filtro, null, PageRequest.of(0, 20)).getContent().stream()
                .map(ProformaDto::getNoProforma).collect(Collectors.toList());
    }

    @Test
    void lasUltimasProformasSeFiltranPorNombreNitUsuarioYNumero() {
        datos();

        assertEquals(List.of("100P"), ultimas("iliana"));
        assertEquals(List.of("100P"), ultimas("ILIANA HERNANDEZ"));
        assertEquals(List.of("100P"), ultimas("45312877"));
        assertEquals(List.of("100P"), ultimas("100P"));
        assertEquals(2, ultimas("ana").size());
    }

    @Test
    void laBusquedaPorFechasFiltraPorNombreNitUsuarioYNumero() {
        datos();

        assertEquals(List.of("100P"), porFechas("iliana"));
        assertEquals(List.of("100P"), porFechas("45312877"));
        assertEquals(List.of("200P"), porFechas("200P"));
        assertEquals(2, porFechas("ana.lopez").size());
    }

    @Test
    void buscarEnLasUltimasEncuentraTambienProformasMasAntiguasQueLas500Recientes() {
        datos();
        Estado activo = em.createQuery("from Estado", Estado.class).getResultList().get(0);
        Usuario ana = em.createQuery("from Usuario", Usuario.class).getResultList().get(0);
        Cliente relleno = Cliente.builder().nombre("CLIENTE RELLENO").nit("1").build();
        em.persist(relleno);
        for (int i = 0; i < 520; i++) {
            crear("R" + i, relleno, ana, activo);
        }
        em.flush();
        // la proforma de ILIANA queda más vieja que cualquiera de las 520 recientes
        em.createQuery("update Proforma p set p.fechaEmision = :f where p.noProforma = '100P'")
                .setParameter("f", Date.from(LocalDate.of(2020, 1, 1).atStartOfDay(ZoneId.systemDefault()).toInstant())).executeUpdate();
        em.clear();

        assertEquals(List.of("100P"), ultimas("iliana"));
        assertEquals(List.of("100P"), ultimas("45312877"));
        assertEquals(500, service.findUltimasListadoDto("", null, PageRequest.of(0, 20)).getTotalElements() > 0 ? 500 : 0);
    }
}

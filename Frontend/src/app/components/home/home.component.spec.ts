import { CommonModule } from '@angular/common';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterTestingModule } from '@angular/router/testing';
import { of, Subject, throwError } from 'rxjs';

import { IndicadoresMesDto } from '../../dtos/indicadores-dto';
import { PedidoDto } from '../../dtos/pedido-dto';
import { AuthService } from '../../services/auth.service';
import { CobranzaService } from '../../services/cobranza.service';
import { DespachoBodegaService } from '../../services/despacho-bodega.service';
import { IndicadoresService } from '../../services/indicadores.service';
import { PedidoService } from '../../services/pedido.service';
import { ProductoService } from '../../services/producto.service';
import { HomeComponent } from './home.component';
import { DashboardService } from '../../services/dashboard.service';

const indicadores: IndicadoresMesDto = {
  anio: 2026, mes: 11, desde: '2026-11-01', hasta: '2026-11-30', vendedores: [],
  totalEntregado: 1200, totalDevuelto: 200, totalNeto: 1000, netoMesAnterior: 800,
  pedidosConFecha: 10, pedidosATiempo: 9, porcentajeATiempo: 90,
  cuentasPorCobrar: { total: 500, porVencer: 400, vencido: 100, clientesConDeuda: 4, clientesConVencido: 1 }
};

function crear(roles: string[] = ['ROLE_ADMIN']) {
  const auth: any = { hasRole: (rol: string) => roles.includes(rol), usuario: { sucursal: { nombre: 'Sucursal Central' } } };
  const comercial: any = { mes: jasmine.createSpy('mes').and.returnValue(of(indicadores)) };
  const pedidos: any = { listar: jasmine.createSpy('listar').and.returnValue(of([])) };
  const cartera: any = { cuentasPorCobrar: jasmine.createSpy('cartera').and.returnValue(of(indicadores.cuentasPorCobrar)) };
  const bodega: any = { getTotalPendientes: jasmine.createSpy('despachos').and.returnValue(of(3)) };
  const inventario: any = { getProductosDtoPaginados: jasmine.createSpy('inventario').and.returnValue(of({
    content: [{ codProducto: 'P01', nombre: 'Producto de prueba', stock: 0, tipoProducto: 'General' }], totalElements: 100
  })) };
  const documentos = { cantidad: 2, total: 250, actividad: [{ dia: 2, cantidad: 2, total: 250 }],
    recientes: [{ id: 1, numero: 'MIO-1', fecha: '2026-11-02', cliente: 'Mi cliente', estado: 'ACTIVO', total: 250 }] };
  const dashboard: any = {
    personal: jasmine.createSpy('personal').and.returnValue(of({ anio: 2026, mes: 11,
      ventas: roles.includes('ROLE_COBRADOR') ? documentos : null, proformas: documentos })),
    inventario: jasmine.createSpy('resumenInventario').and.returnValue(of({ productos: 20, sinExistencia: 3,
      bajoMinimo: 2, menorExistencia: [{ codProducto: 'P01', nombreProducto: 'Producto de prueba', stock: 0 }] }))
  };
  return { component: new HomeComponent(auth, comercial, pedidos, bodega, inventario, dashboard),
    auth, comercial, pedidos, cartera, bodega, inventario, dashboard };
}

describe('Dashboard de inicio', () => {
  it('reutiliza los indicadores del administrador y consulta inventario en una página pequeña', () => {
    const caso = crear();
    caso.component.ngOnInit();
    expect(caso.comercial.mes).toHaveBeenCalledWith(caso.component.anio, caso.component.mes);
    expect(caso.cartera.cuentasPorCobrar).not.toHaveBeenCalled();
    expect(caso.inventario.getProductosDtoPaginados).toHaveBeenCalledWith(0, 5, 'stock', 'asc');
    expect(caso.component.cartera.total).toBe(500);
    expect(caso.component.despachosPendientes).toBe(3);
    expect(caso.component.actualizando).toBeFalse();
  });

  [
    { rol: 'ROLE_BODEGA', pedidos: true, inventario: false, bodega: true, personal: false, stock: false },
    { rol: 'ROLE_REPARTIDOR', pedidos: true, inventario: false, bodega: false, personal: false, stock: false },
    { rol: 'ROLE_VENDEDOR', pedidos: true, inventario: false, bodega: false, personal: true, stock: false },
    { rol: 'ROLE_INVENTARIO', pedidos: false, inventario: false, bodega: false, personal: false, stock: true },
    { rol: 'ROLE_COBRADOR', pedidos: false, inventario: false, bodega: false, personal: true, stock: false }
  ].forEach(perfil => {
    it(`consulta únicamente las fuentes permitidas a ${perfil.rol}`, () => {
      const caso = crear([perfil.rol]);
      caso.component.ngOnInit();
      expect(caso.comercial.mes).not.toHaveBeenCalled();
      expect(caso.pedidos.listar.calls.any()).toBe(perfil.pedidos);
      expect(caso.inventario.getProductosDtoPaginados.calls.any()).toBe(perfil.inventario);
      expect(caso.bodega.getTotalPendientes.calls.any()).toBe(perfil.bodega);
      expect(caso.cartera.cuentasPorCobrar).not.toHaveBeenCalled();
      expect(caso.dashboard.personal.calls.any()).toBe(!!perfil.personal);
      expect(caso.dashboard.inventario.calls.any()).toBe(!!perfil.stock);
      if (perfil.rol === 'ROLE_REPARTIDOR') {
        expect(caso.component.accesosVisibles.map(acceso => acceso.ruta)).toEqual(['/pedidos/index']);
      }
    });
  });

  it('un error en una fuente no convierte cifras desconocidas en cero ni bloquea las demás secciones', () => {
    const caso = crear();
    caso.comercial.mes.and.returnValue(throwError({ status: 500 }));
    caso.bodega.getTotalPendientes.and.returnValue(throwError({ status: 500 }));
    caso.component.ngOnInit();
    expect(caso.component.errores.comercial).toBeTrue();
    expect(caso.component.cartera).toBeNull();
    expect(caso.component.despachosPendientes).toBeNull();
    expect(caso.component.productos.length).toBe(1);
    expect(caso.component.actualizando).toBeFalse();
  });

  it('el cobrador consulta su actividad sin recibir cartera global, inventario ni indicadores del administrador', () => {
    const caso = crear(['ROLE_COBRADOR']);
    caso.component.ngOnInit();
    expect(caso.dashboard.personal).toHaveBeenCalledWith(caso.component.anio, caso.component.mes);
    expect(caso.component.personal.ventas.total).toBe(250);
    expect(caso.component.puedeVerCartera).toBeFalse();
    expect(caso.component.puedeVerInventario).toBeFalse();
    expect(caso.component.documentosPersonales.length).toBe(2);
    caso.component.cambiarActividad('ventas');
    expect(caso.component.graficaPersonal.puntos[1].valor).toBe(2);
    expect(caso.component.graficaPersonal.marcas.every(marca => Number.isInteger(marca.valor))).toBeTrue();
    const anterior = caso.component.mes === 1 ? 12 : caso.component.mes - 1;
    caso.component.cambiarMes(-1);
    expect(caso.component.mes).toBe(anterior);
    expect(caso.dashboard.personal).toHaveBeenCalledTimes(2);
  });

  it('el vendedor nunca recibe ni habilita la gráfica de facturas', () => {
    const caso = crear(['ROLE_VENDEDOR']);
    caso.component.ngOnInit();
    caso.component.cambiarActividad('ventas');
    expect(caso.component.tipoActividad).toBe('proformas');
    expect(caso.component.documentosPersonales.map(d => d.ruta)).toEqual(['/proformas/index']);
    expect(caso.component.alcancePedidos).toContain('creados por tu usuario');
  });

  it('combina únicamente los paneles autorizados cuando el usuario tiene varios roles', () => {
    const caso = crear(['ROLE_COBRADOR', 'ROLE_INVENTARIO', 'ROLE_REPARTIDOR']);
    caso.component.ngOnInit();
    expect(caso.dashboard.personal).toHaveBeenCalled();
    expect(caso.dashboard.inventario).toHaveBeenCalled();
    expect(caso.comercial.mes).not.toHaveBeenCalled();
    expect(caso.bodega.getTotalPendientes).not.toHaveBeenCalled();
    expect(caso.component.esRepartidorAcotado).toBeFalse();
  });

  it('un rol desconocido no consulta fuentes y una falla personal nunca conserva cifras anteriores', () => {
    const vacio = crear(['ROLE_OTRO']);
    vacio.component.ngOnInit();
    expect(vacio.dashboard.personal).not.toHaveBeenCalled();
    expect(vacio.dashboard.inventario).not.toHaveBeenCalled();
    expect(vacio.inventario.getProductosDtoPaginados).not.toHaveBeenCalled();
    const caso = crear(['ROLE_COBRADOR']);
    caso.component.ngOnInit();
    caso.dashboard.personal.and.returnValue(throwError({ status: 403 }));
    caso.component.actualizar();
    expect(caso.component.personal).toBeNull();
    expect(caso.component.graficaPersonal).toBeNull();
    expect(caso.component.errores.personal).toBeTrue();
  });

  it('prioriza fechas antiguas y cuenta autorizaciones una sola vez por pedido', () => {
    const caso = crear();
    caso.component.hoy = new Date(2026, 10, 20);
    caso.component.pedidos = [
      { idProforma: 1, fechaEntregaEstimada: null, estadoPedido: 'EN_PREPARACION' },
      { idProforma: 2, fechaEntregaEstimada: '2026-11-20', estadoPedido: 'EN_RUTA' },
      { idProforma: 3, fechaEntregaEstimada: '2026-11-19', estadoPedido: 'ENTREGADA_PARCIAL',
        estadoAutorizacion: 'PENDIENTE', creditoAutorizacion: 'PENDIENTE' }
    ] as PedidoDto[];
    expect(caso.component.proximasEntregas.map(pedido => pedido.idProforma)).toEqual([3, 2, 1]);
    expect(caso.component.pedidosAtrasados).toBe(1);
    expect(caso.component.pedidosParaHoy).toBe(1);
    expect(caso.component.pedidosBloqueados).toBe(1);
    expect(caso.component.pedidos[0].idProforma).toBe(1);
  });

  it('compara los meses sin dividir entre cero y limita las barras al rango visible', () => {
    const { component } = crear();
    component.indicadores = { ...indicadores };
    expect(component.variacion).toBe(25);
    expect(component.anchoVenta(2000)).toBe(100);
    expect(component.anchoVenta(-100)).toBe(0);
    component.indicadores.netoMesAnterior = 0;
    expect(component.variacion).toBeNull();
    component.cartera = { total: 0, porVencer: 0, vencido: 0, clientesConVencido: 0 };
    expect(component.porcentajeVencido).toBe(0);
  });

  it('permite alternar la gráfica diaria y acumulada y consultar un punto sin modificar los importes', () => {
    const { component } = crear();
    component.indicadores = { ...indicadores, entregasDiarias: [
      { fecha: '2026-11-01', importe: 100 }, { fecha: '2026-11-02', importe: 200 }
    ] };
    component.construirGrafica();
    component.seleccionarPunto(component.grafica.puntos[1]);
    expect(component.puntoActivo.valor).toBe(200);
    component.cambiarGrafica('acumulado');
    expect(component.grafica.puntos[1].valor).toBe(300);
    expect(component.puntoActivo).toBeNull();
    expect(component.indicadores.entregasDiarias[1].importe).toBe(200);
    component.cambiarGrafica('diario');
    expect(component.grafica.puntos[1].valor).toBe(200);
  });

  it('impide meses futuros, anteriores a 2020 y solicitudes duplicadas durante la carga', () => {
    const caso = crear();
    caso.component.hoy = new Date(2026, 10, 20);
    caso.component.anio = 2026;
    caso.component.mes = 11;
    caso.component.cambiarMes(1);
    expect(caso.comercial.mes).not.toHaveBeenCalled();
    caso.component.anio = 2020;
    caso.component.mes = 1;
    caso.component.cambiarMes(-1);
    expect(caso.comercial.mes).not.toHaveBeenCalled();
    const pendiente = new Subject<IndicadoresMesDto>();
    caso.comercial.mes.and.returnValue(pendiente);
    caso.component.actualizar();
    caso.component.actualizar();
    expect(caso.comercial.mes).toHaveBeenCalledTimes(1);
    expect(caso.component.actualizando).toBeTrue();
    caso.component.ngOnDestroy();
    expect(pendiente.observers.length).toBe(0);
  });
});

describe('Vista del dashboard', () => {
  let fixture: ComponentFixture<HomeComponent>;
  const caso = crear();

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CommonModule, RouterTestingModule], declarations: [HomeComponent],
      providers: [
        { provide: AuthService, useValue: caso.auth }, { provide: IndicadoresService, useValue: caso.comercial },
        { provide: PedidoService, useValue: caso.pedidos }, { provide: CobranzaService, useValue: caso.cartera },
        { provide: DespachoBodegaService, useValue: caso.bodega }, { provide: ProductoService, useValue: caso.inventario },
        { provide: DashboardService, useValue: caso.dashboard }
      ]
    }).compileComponents();
    fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
  });

  afterEach(() => fixture.destroy());

  it('presenta datos reales, distingue saldos actuales de resultados mensuales y elimina las tarjetas antiguas', () => {
    const root: HTMLElement = fixture.nativeElement;
    expect(root.querySelectorAll('.summary-card').length).toBe(0);
    expect(root.textContent).toContain('Ventas mayoristas');
    expect(root.querySelector('.donut-chart svg')).not.toBeNull();
    expect(root.querySelectorAll('.stage-column').length).toBe(6);
    expect(root.querySelector('.gauge-chart svg')).not.toBeNull();
    expect(root.textContent).toContain('saldo actual');
    expect(root.textContent).toContain('No hay pedidos pendientes');
    expect(root.textContent).toContain('Producto de prueba');
    expect(root.textContent).toContain('Q1,000.00');



  });

  [1440, 760, 360].forEach(ancho => {
    it(`mantiene las secciones dentro del contenedor a ${ancho}px`, () => {
      const root: HTMLElement = fixture.nativeElement;
      root.style.display = 'block';
      root.style.width = `${ancho}px`;
      document.body.appendChild(root);
      const page = root.querySelector('.home-dashboard') as HTMLElement;
      expect(page.scrollWidth).toBeLessThanOrEqual(Math.ceil(page.getBoundingClientRect().width));
      const resumen = root.querySelector('.business-summary');
      expect(getComputedStyle(resumen).gridTemplateColumns.split(' ').length).toBe(window.innerWidth <= 991 ? 2 : 4);
      root.querySelectorAll('.dashboard-section').forEach((section: HTMLElement) => {
        expect(section.getBoundingClientRect().width).toBeLessThanOrEqual(page.getBoundingClientRect().width);
      });
    });
  });
});

describe('Paneles visibles según el rol', () => {
  [
    { rol: 'ROLE_COBRADOR', personal: true, ventas: true, pedidos: false, stock: false },
    { rol: 'ROLE_VENDEDOR', personal: true, ventas: false, pedidos: true, stock: false },
    { rol: 'ROLE_BODEGA', personal: false, ventas: false, pedidos: true, stock: false },
    { rol: 'ROLE_REPARTIDOR', personal: false, ventas: false, pedidos: true, stock: false },
    { rol: 'ROLE_INVENTARIO', personal: false, ventas: false, pedidos: false, stock: true }
  ].forEach(perfil => {
    it(`muestra solo la información autorizada para ${perfil.rol}`, async () => {
      const caso = crear([perfil.rol]);
      await TestBed.configureTestingModule({
        imports: [CommonModule, RouterTestingModule], declarations: [HomeComponent],
        providers: [
          { provide: AuthService, useValue: caso.auth }, { provide: IndicadoresService, useValue: caso.comercial },
          { provide: PedidoService, useValue: caso.pedidos }, { provide: DespachoBodegaService, useValue: caso.bodega },
          { provide: ProductoService, useValue: caso.inventario }, { provide: DashboardService, useValue: caso.dashboard }
        ]
      }).compileComponents();
      const fixture = TestBed.createComponent(HomeComponent);
      fixture.detectChanges();
      const root: HTMLElement = fixture.nativeElement;
      expect(!!root.querySelector('.personal-dashboard')).toBe(perfil.personal);
      expect(!!root.querySelector('.orders-section')).toBe(perfil.pedidos);
      expect(!!root.querySelector('.stock-overview')).toBe(perfil.stock);
      expect(root.querySelector('.portfolio-panel')).toBeNull();
      expect(root.querySelector('.ranking-panel')).toBeNull();
      expect(root.textContent.includes('Mi total facturado')).toBe(perfil.ventas);
      if (perfil.personal) { expect(root.textContent).toContain('Mis proformas'); }
      if (perfil.rol === 'ROLE_REPARTIDOR') { expect(root.textContent).toContain('Solo pedidos asignados'); }
      fixture.destroy();
    });
  });
});

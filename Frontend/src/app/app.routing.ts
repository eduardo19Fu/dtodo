import { ModuleWithProviders } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';

import { LoginComponent } from './components/login/login.component';
import { ErrorComponent } from './components/error/error.component';
import { ProductosComponent } from './components/productos/productos.component';
import { HomeComponent } from './components/home/home.component';
import { MarcasProductoComponent } from './components/marcas-producto/marcas-producto.component';
import { CreateProductoComponent } from './components/productos/create-producto/create-producto.component';
import { CreateMarcaComponent } from './components/marcas-producto/create-marca/create-marca.component';
import { TiposProductoComponent } from './components/tipos-producto/tipos-producto.component';
import { CreateTipoComponent } from './components/tipos-producto/create-producto/create-tipo.component';
import { FacturasComponent } from './components/facturas/facturas.component';
import { CreateFacturaComponent } from './components/facturas/create-factura/create-factura.component';
import { CorrelativosComponent } from './components/correlativos/correlativos.component';
import { CreateCorrelativoComponent } from './components/correlativos/create-correlativo/create-correlativo.component';
import { ClientesComponent } from './components/clientes/clientes.component';
import { CreateClienteComponent } from './components/clientes/create-cliente/create-cliente.component';
import { UsuariosComponent } from './components/usuarios/usuarios.component';
import { CreateUsuarioComponent } from './components/usuarios/create-usuario/create-usuario.component';

import { AuthGuard } from './components/usuarios/guards/auth.guard';
import { RoleGuard } from './components/usuarios/guards/role.guard';
import { MovimientosProductoComponent } from './components/movimientos-producto/movimientos-producto.component';
import { CreateMovimientoComponent } from './components/movimientos-producto/create-movimiento/create-movimiento.component';
import { ProformasComponent } from './components/proformas/proformas.component';
import { CreateProformaComponent } from './components/proformas/create-proforma/create-proforma.component';
import { NotasCreditoComponent } from './components/notas-credito/notas-credito.component';
import { CreateNotaComponent } from './components/notas-credito/create-nota/create-nota.component';
import { SucursalesComponent } from './components/sucursales/sucursales.component';
import { CreateSucursalComponent } from './components/sucursales/create-sucursal/create-sucursal.component';
import { RutasComponent } from './components/rutas/rutas.component';
import { PedidosComponent } from './components/pedidos/pedidos.component';
import { AutorizacionesComponent } from './components/autorizaciones/autorizaciones.component';
import { ComisionesComponent } from './components/comisiones/comisiones.component';
import { ComisionesTiendaComponent } from './components/comisiones-tienda/comisiones-tienda.component';
import { EmpaquePedidoComponent } from './components/empaque-pedido/empaque-pedido.component';
import { NoDespachadosComponent } from './components/no-despachados/no-despachados.component';
import { BultosComponent } from './components/bultos/bultos.component';
import { RecibosComponent } from './components/recibos/recibos.component';
import { ChequesComponent } from './components/cheques/cheques.component';
import { CobranzaComponent } from './components/cobranza/cobranza.component';
import { DevolucionesClienteComponent } from './components/devoluciones-cliente/devoluciones-cliente.component';
import { IndicadoresComponent } from './components/indicadores/indicadores.component';
import { DescuentosComponent } from './components/descuentos/descuentos.component';
import { CreateRutaComponent } from './components/rutas/create-ruta/create-ruta.component';
import { ProveedoresComponent } from './components/proveedores/proveedores.component';
import { CreateProveedorComponent } from './components/proveedores/create-proveedor/create-proveedor.component';
import { ComprasComponent } from './components/compras/compras.component';
import { CreateCompraComponent } from './components/compras/create-compra/create-compra.component';
import { BodegasComponent } from './components/bodegas/bodegas.component';
import { CreateBodegaComponent } from './components/bodegas/create-bodega/create-bodega.component';
import { InventarioBodegaComponent } from './components/bodegas/inventario-bodega/inventario-bodega.component';
import { DespachosBodegaComponent } from './components/despachos-bodega/despachos-bodega.component';
import { CreateDespachoBodegaComponent } from './components/despachos-bodega/create-despacho-bodega/create-despacho-bodega.component';
import { DevolucionesBodegaComponent } from './components/devoluciones-bodega/devoluciones-bodega.component';
import { CreateDevolucionBodegaComponent } from './components/devoluciones-bodega/create-devolucion-bodega/create-devolucion-bodega.component';
import { ConteosComponent } from './components/conteos/conteos.component';
import { DetailConteoComponent } from './components/conteos/detail-conteo/detail-conteo.component';
import { ReportesComponent } from './components/reportes/reportes.component';

const appRoutes: Routes = [
    { path: '', component: LoginComponent },
    { path: 'login', component: LoginComponent },
    { path: 'home', component: HomeComponent, canActivate: [AuthGuard] },

    /****** MENUS DE PRODUCTOS ******/
    { path: 'productos/index', component: ProductosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_INVENTARIO', 'ROLE_COBRADOR'] } },
    { path: 'productos/create', component: CreateProductoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/create/:id', component: CreateProductoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/marcas/index', component: MarcasProductoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/marcas/create', component: CreateMarcaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/marcas/create/:id', component: CreateMarcaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/categorias/index', component: TiposProductoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/categorias/create', component: CreateTipoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/categorias/create/:id', component: CreateTipoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/inventario/index', component: MovimientosProductoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },
    { path: 'productos/inventario/create', component: CreateMovimientoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO'] } },

    /****** MENUS DE PROFORMAS ******/
    { path: 'proformas/index', component: ProformasComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_COBRADOR', 'ROLE_INVENTARIO'] } },
    { path: 'proformas/create', component: CreateProformaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_COBRADOR', 'ROLE_INVENTARIO'] } },
    { path: 'proformas/create/:proformaId', component: CreateProformaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_COBRADOR', 'ROLE_INVENTARIO'] } },
    
    /****** MENUS DE FACTURAS ******/
    { path: 'facturas/index', component: FacturasComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_COBRADOR'] } },
    { path: 'facturas/create', component: CreateFacturaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_COBRADOR'] } },
    { path: 'facturas/create/:proformaId', component: CreateFacturaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_COBRADOR', 'ROLE_INVENTARIO'] } },
    
    // {
    //     path: 'facturas/create/:id',
    //     component: CreateFacturaComponent, 
    //     canActivate: [AuthGuard, RoleGuard], 
    //     data: { role: ['ROLE_ADMIN', 'ROLE_COBRADOR'] }
    // },

    { 
        path: 'facturas/correlativos/index', 
        component: CorrelativosComponent, 
        canActivate: [AuthGuard, RoleGuard], 
        data: { role: ['ROLE_ADMIN'] } },
    
    {
        path: 'facturas/correlativos/create',
        component: CreateCorrelativoComponent,
        canActivate: [AuthGuard, RoleGuard],
        data: { role: ['ROLE_ADMIN'] }
    },
    {
        path: 'facturas/correlativos/create/:id',
        component: CreateCorrelativoComponent,
        canActivate: [AuthGuard, RoleGuard],
        data: { role: ['ROLE_ADMIN'] }
    },

    /****** MENUS DE CLIENTES ******/
    { path: 'clientes/index', component: ClientesComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_COBRADOR'] } },
    { path: 'clientes/create', component: CreateClienteComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_COBRADOR'] } },
    { path: 'clientes/create/:id', component: CreateClienteComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_VENDEDOR', 'ROLE_ADMIN', 'ROLE_COBRADOR'] } },

    /****** MENUS DE USUARIOS ******/
    { path: 'usuarios/index', component: UsuariosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'usuarios/create', component: CreateUsuarioComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'usuarios/create/:id', component: CreateUsuarioComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },

    /****** MENUS DE USUARIOS ******/
    {path: 'notas-credito/index', component: NotasCreditoComponent, canActivate: [AuthGuard, RoleGuard], data: {role: ['ROLE_ADMIN', 'ROLE_COBRADOR', 'ROLE_INVENTARIO']}},
    {path: 'notas-credito/create', component: CreateNotaComponent, canActivate: [AuthGuard, RoleGuard], data: {role: ['ROLE_ADMIN', 'ROLE_COBRADOR', 'ROLE_INVENTARIO']}},

    /****** MENUS DE SUCURSALES ******/
    { path: 'sucursales/index', component: SucursalesComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'sucursales/create', component: CreateSucursalComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    {
        path: 'sucursales/create/:id',
        component: CreateSucursalComponent,
        canActivate: [AuthGuard, RoleGuard],
        data: { role: ['ROLE_ADMIN'] }
    },

    /****** MENUS DE RUTAS ******/
    { path: 'indicadores/index', component: IndicadoresComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'devoluciones-cliente/index', component: DevolucionesClienteComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'cobranza/index', component: CobranzaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_COBRADOR'] } },
    { path: 'recibos/index', component: RecibosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_COBRADOR'] } },
    { path: 'cheques/index', component: ChequesComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_COBRADOR'] } },
    { path: 'comisiones/index', component: ComisionesComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'empaques/bultos', component: BultosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'empaques/no-despachados', component: NoDespachadosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'empaques/pedido/:id', component: EmpaquePedidoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'comisiones-tienda/index', component: ComisionesTiendaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'autorizaciones/index', component: AutorizacionesComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'pedidos/index', component: PedidosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA', 'ROLE_VENDEDOR', 'ROLE_REPARTIDOR'] } },
    { path: 'rutas/index', component: RutasComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'rutas/create', component: CreateRutaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'rutas/create/:id', component: CreateRutaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },

    /****** MENU DE DESCUENTOS MAYORISTAS ******/
    { path: 'descuentos/index', component: DescuentosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },

    /****** MENUS DE PROVEEDORES ******/
    { path: 'proveedores/index', component: ProveedoresComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    {
        path: 'proveedores/create',
        component: CreateProveedorComponent,
        canActivate: [AuthGuard, RoleGuard],
        data: { role: ['ROLE_ADMIN'] }
    },
    {
        path: 'proveedores/create/:id',
        component: CreateProveedorComponent,
        canActivate: [AuthGuard, RoleGuard],
        data: { role: ['ROLE_ADMIN'] }
    },

    /****** MENUS DE COMPRAS ******/
    { path: 'compras/index', component: ComprasComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'compras/create', component: CreateCompraComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },
    { path: 'compras/edit/:id', component: CreateCompraComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN'] } },

    /****** MÓDULO DE BODEGAS ******/
    { path: 'bodegas/index', component: BodegasComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'bodegas/create', component: CreateBodegaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'bodegas/create/:id', component: CreateBodegaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'bodegas/inventario/:id', component: InventarioBodegaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'despachos-bodega/index', component: DespachosBodegaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'despachos-bodega/create', component: CreateDespachoBodegaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'devoluciones-bodega/index', component: DevolucionesBodegaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },
    { path: 'devoluciones-bodega/create', component: CreateDevolucionBodegaComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_BODEGA'] } },

    /****** MÓDULO DE CONTEO DE INVENTARIO ******/
    { path: 'conteos/index', component: ConteosComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO', 'ROLE_BODEGA'] } },
    { path: 'conteos/:id', component: DetailConteoComponent, canActivate: [AuthGuard, RoleGuard], data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO', 'ROLE_BODEGA'] } },

    /****** MÓDULO DE REPORTES ******/
    {
        path: 'reportes',
        component: ReportesComponent,
        canActivate: [AuthGuard, RoleGuard],
        data: { role: ['ROLE_ADMIN', 'ROLE_INVENTARIO', 'ROLE_BODEGA'] }
    },

    { path: '**', component: ErrorComponent }
];

export const appRoutingProviders: any[] = [];
export const routing: ModuleWithProviders<any> = RouterModule.forRoot(appRoutes);

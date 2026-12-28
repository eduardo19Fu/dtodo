import { NgModule } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { FormsModule } from '@angular/forms';
import { HttpClientModule, HTTP_INTERCEPTORS } from '@angular/common/http';

import { routing, appRoutingProviders } from './app.routing';
import { TokenInterceptor } from './components/usuarios/interceptors/token.interceptor';
import { AuthInterceptor } from './components/usuarios/interceptors/auth.interceptor';

import { AppComponent } from './app.component';
import { LoginComponent } from './components/login/login.component';
import { SidebarComponent } from './components/sidebar/sidebar.component';
import { HeaderComponent } from './components/header/header.component';
import { HomeComponent } from './components/home/home.component';
import { ClientesComponent } from './components/clientes/clientes.component';
import { CreateClienteComponent } from './components/clientes/create-cliente/create-cliente.component';
import { ModalCreateComponent } from './components/clientes/modal-create/modal-create.component';
import { CorrelativosComponent } from './components/correlativos/correlativos.component';
import { CreateCorrelativoComponent } from './components/correlativos/create-correlativo/create-correlativo.component';
import { FacturasComponent } from './components/facturas/facturas.component';
import { CreateFacturaComponent } from './components/facturas/create-factura/create-factura.component';
import { DetailFacturaComponent } from './components/facturas/detail/detail-factura.component';
import { MarcasProductoComponent } from './components/marcas-producto/marcas-producto.component';
import { CreateMarcaComponent } from './components/marcas-producto/create-marca/create-marca.component';
import { ProductosComponent } from './components/productos/productos.component';
import { CreateProductoComponent } from './components/productos/create-producto/create-producto.component';
import { DetailProductoComponent } from './components/productos/detail-producto/detail-producto.component';
import { TiposProductoComponent } from './components/tipos-producto/tipos-producto.component';
import { CreateTipoComponent } from './components/tipos-producto/create-producto/create-tipo.component';
import { UsuariosComponent } from './components/usuarios/usuarios.component';
import { CreateUsuarioComponent } from './components/usuarios/create-usuario/create-usuario.component';
import { DetailUsuarioComponent } from './components/usuarios/detail-usuario/detail-usuario.component';
import { ErrorComponent } from './components/error/error.component';
import { MovimientosProductoComponent } from './components/movimientos-producto/movimientos-producto.component';
import { CreateMovimientoComponent } from './components/movimientos-producto/create-movimiento/create-movimiento.component';
import { BusquedaMovimientosComponent } from './components/movimientos-producto/busqueda-movimientos/busqueda-movimientos.component';
import { PolizaIndividualComponent } from './components/facturas/poliza-individual/poliza-individual.component';
import { PolizaGeneralComponent } from './components/facturas/poliza-general/poliza-general.component';
import { ModalBuscarProductoComponent } from './components/facturas/create-factura/modal-buscar-producto/modal-buscar-producto.component';
import { ModalBuscarClienteComponent } from './components/facturas/create-factura/modal-buscar-cliente/modal-buscar-cliente.component';
import { ModalBuscarProductoMovimientoComponent } from './components/movimientos-producto/create-movimiento/modal-buscar-producto-movimiento/modal-buscar-producto-movimiento.component';
import { ProformasComponent } from './components/proformas/proformas.component';
import { DetailProformaComponent } from './components/proformas/detail-proforma/detail-proforma.component';
import { CreateProformaComponent } from './components/proformas/create-proforma/create-proforma.component';
import { ExportarProformasComponent } from './components/proformas/exportar-proformas/exportar-proformas.component';
import { NotasCreditoComponent } from './components/notas-credito/notas-credito.component';
import { CreateNotaComponent } from './components/notas-credito/create-nota/create-nota.component';
import { DetailNotaComponent } from './components/notas-credito/detail-nota/detail-nota.component';
import { DespacharNotaComponent } from './components/notas-credito/despachar-nota/despachar-nota.component';
import { ExportarProductosComponent } from './components/productos/exportar-productos/exportar-productos.component';
import { SucursalesComponent } from './components/sucursales/sucursales.component';
import { CreateSucursalComponent } from './components/sucursales/create-sucursal/create-sucursal.component';
import { DetailSucursalComponent } from './components/sucursales/detail-sucursal/detail-sucursal.component';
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
import { DetailProveedorComponent } from './components/proveedores/detail-proveedor/detail-proveedor.component';
import { ComprasComponent } from './components/compras/compras.component';
import { CreateCompraComponent } from './components/compras/create-compra/create-compra.component';
import { DetailCompraComponent } from './components/compras/detail-compra/detail-compra.component';
import { ModalCrearProductoComponent } from './components/compras/create-compra/modal-crear-producto/modal-crear-producto.component';
import { BodegasComponent } from './components/bodegas/bodegas.component';
import { CreateBodegaComponent } from './components/bodegas/create-bodega/create-bodega.component';
import { DetailBodegaComponent } from './components/bodegas/detail-bodega/detail-bodega.component';
import { OrigenInventarioBodegaComponent } from './components/bodegas/origen-inventario-bodega/origen-inventario-bodega.component';
import { InventarioBodegaComponent } from './components/bodegas/inventario-bodega/inventario-bodega.component';
import { ModalMovimientoBodegaComponent } from './components/bodegas/modal-movimiento-bodega/modal-movimiento-bodega.component';
import { ModalImportarInventarioComponent } from './components/bodegas/modal-importar-inventario/modal-importar-inventario.component';
import { DespachosBodegaComponent } from './components/despachos-bodega/despachos-bodega.component';
import { CreateDespachoBodegaComponent } from './components/despachos-bodega/create-despacho-bodega/create-despacho-bodega.component';
import { DetailDespachoBodegaComponent } from './components/despachos-bodega/detail-despacho-bodega/detail-despacho-bodega.component';
import { ModalBuscarProductoBodegaComponent } from './components/despachos-bodega/modal-buscar-producto-bodega/modal-buscar-producto-bodega.component';
import { DevolucionesBodegaComponent } from './components/devoluciones-bodega/devoluciones-bodega.component';
import { ConteosComponent } from './components/conteos/conteos.component';
import { DetailConteoComponent } from './components/conteos/detail-conteo/detail-conteo.component';
import { CreateDevolucionBodegaComponent } from './components/devoluciones-bodega/create-devolucion-bodega/create-devolucion-bodega.component';
import { DetailDevolucionBodegaComponent } from './components/devoluciones-bodega/detail-devolucion-bodega/detail-devolucion-bodega.component';
import { DetailClienteComponent } from './components/clientes/detail-cliente/detail-cliente.component';
import { ModalBuscarProductoSucursalComponent } from './components/devoluciones-bodega/modal-buscar-producto-sucursal/modal-buscar-producto-sucursal.component';
import { TooltipDirective } from './directives/tooltip.directive';
import { SinRuedaDirective } from './directives/sin-rueda.directive';
import { DateRangePickerComponent } from './components/shared/date-range-picker/date-range-picker.component';
import { SucursalSubtituloComponent } from './components/shared/sucursal-subtitulo/sucursal-subtitulo.component';
import { ReportesComponent } from './components/reportes/reportes.component';
import { ReporteSelectorComponent } from './components/reportes/reporte-selector/reporte-selector.component';

@NgModule({
  declarations: [
    AppComponent,
    LoginComponent,
    SidebarComponent,
    HeaderComponent,
    HomeComponent,
    ClientesComponent,
    CreateClienteComponent,
    ModalCreateComponent,
    CorrelativosComponent,
    CreateCorrelativoComponent,
    FacturasComponent,
    CreateFacturaComponent,
    DetailFacturaComponent,
    MarcasProductoComponent,
    CreateMarcaComponent,
    ProductosComponent,
    CreateProductoComponent,
    DetailProductoComponent,
    TiposProductoComponent,
    CreateTipoComponent,
    UsuariosComponent,
    CreateUsuarioComponent,
    DetailUsuarioComponent,
    ErrorComponent,
    MovimientosProductoComponent,
    CreateMovimientoComponent,
    BusquedaMovimientosComponent,
    PolizaIndividualComponent,
    PolizaGeneralComponent,
    ModalBuscarProductoComponent,
    ModalBuscarClienteComponent,
    ModalBuscarProductoMovimientoComponent,
    ProformasComponent,
    DetailProformaComponent,
    CreateProformaComponent,
    ExportarProformasComponent,
    NotasCreditoComponent,
    CreateNotaComponent,
    DetailNotaComponent,
    DespacharNotaComponent,
    ExportarProductosComponent,
    SucursalesComponent,
    CreateSucursalComponent,
    DetailSucursalComponent,
    RutasComponent,
    PedidosComponent,
    AutorizacionesComponent,
    ComisionesComponent,
    ComisionesTiendaComponent,
    EmpaquePedidoComponent,
    NoDespachadosComponent,
    BultosComponent,
    RecibosComponent,
    ChequesComponent,
    CobranzaComponent,
    DevolucionesClienteComponent,
    IndicadoresComponent,
    DescuentosComponent,
    CreateRutaComponent,
    ProveedoresComponent,
    CreateProveedorComponent,
    DetailProveedorComponent,
    ComprasComponent,
    CreateCompraComponent,
    DetailCompraComponent,
    ModalCrearProductoComponent,
    BodegasComponent,
    CreateBodegaComponent,
    DetailBodegaComponent,
    OrigenInventarioBodegaComponent,
    InventarioBodegaComponent,
    ModalMovimientoBodegaComponent,
    ModalImportarInventarioComponent,
    DespachosBodegaComponent,
    CreateDespachoBodegaComponent,
    DetailDespachoBodegaComponent,
    ModalBuscarProductoBodegaComponent,
    DevolucionesBodegaComponent,
    ConteosComponent,
    DetailConteoComponent,
    CreateDevolucionBodegaComponent,
    DetailDevolucionBodegaComponent,
    DetailClienteComponent,
    ModalBuscarProductoSucursalComponent,
    TooltipDirective,
    SinRuedaDirective,
    DateRangePickerComponent,
    SucursalSubtituloComponent,
    ReportesComponent,
    ReporteSelectorComponent
  ],
  imports: [
    BrowserModule,
    HttpClientModule,
    FormsModule,
    routing
  ],
  providers: [
    appRoutingProviders,
    { provide: HTTP_INTERCEPTORS, useClass: TokenInterceptor, multi: true },
    { provide: HTTP_INTERCEPTORS, useClass: AuthInterceptor, multi: true },
  ],
  bootstrap: [AppComponent]
})
export class AppModule { }

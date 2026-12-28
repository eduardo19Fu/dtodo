# Diseño: inventario de corte con movimientos paralelos

Estado: diseño aprobado (2026-12-28); etapas 1 y 2 implementadas. Aplica a sucursales y bodegas.

## 1. Objetivo

Contar físicamente sin detener ventas, compras ni despachos, y ajustar las existencias solo por las diferencias reales, con aprobación y rastro.

## 2. Idea central

La diferencia de cada producto se calcula contra la existencia del sistema **en el momento en que se contó ese producto**, no contra la del corte:

`diferencia = contado − existencia del sistema al contar`

Esa existencia ya incluye todo lo que se movió desde el corte. La existencia al corte se guarda solo como referencia para el informe.

Al aprobar se **suma la diferencia a la existencia actual**; nunca se reemplaza por lo contado.

Ejemplo: al corte hay 100. Se venden 10. Se cuentan 88 (el sistema dice 90): diferencia −2. Antes de aprobar se venden 5 (sistema 85): queda en 83.

## 3. Flujo

| Estado | Qué se puede hacer | Siguiente |
|---|---|---|
| `ABIERTO` | Capturar y recontar | `EN_REVISION`, `ANULADO` |
| `EN_REVISION` | Ver diferencias, pedir reconteo | `ABIERTO`, `APROBADO`, `ANULADO` |
| `APROBADO` | Solo consulta; ya aplicó los ajustes | — |
| `ANULADO` | Solo consulta; no cambia existencias | — |

- El conteo es de una sola ubicación (una sucursal o una bodega).
- Alcance: todo, por categoría, por marca o lista de productos.
- Un producto no puede estar en dos conteos sin cerrar de la misma ubicación.
- Los productos sin capturar **no se ajustan**. "No contado" no es cero; para cero se captura 0.

## 4. Momento de la captura

- **Captura en línea** (pantalla o lector de código junto al estante): la existencia se toma al guardar la línea. Es el modo recomendado.
- **Captura posterior** (hoja impresa o Excel): quien captura indica fecha y hora del conteo físico. La existencia a esa hora es `existencia actual − neto de movimientos posteriores a esa hora`. Se admite solo entre la hora de corte y la actual.

La captura es ciega: quien cuenta no ve la existencia del sistema.

Un reconteo reemplaza la cantidad, la hora y la existencia de la línea.

## 5. Condiciones previas (cambios en lo existente)

La captura posterior solo es correcta si **todo** cambio de existencias deja movimiento:

1. `InventarioSucursalServiceImpl.ajustarStock` sobrescribe la existencia sin registrar movimiento. Debe crear un `MovimientoProducto` (`AJUSTE_ENTRADA` o `AJUSTE_SALIDA`) cuando cambie el stock.
2. El stock inicial al crear un producto (`ProductoApiController.create`) tampoco deja movimiento. Debe registrarlo igual.
3. `calcularStock` devuelve `false` ante errores que no son de validación. Revisado: su único llamador (`save`) lanza excepción en ese caso; no requiere cambio.

El clonado de inventario no requiere cambio: solo escribe en ubicaciones vacías.

En sucursal, `movimientos_producto` no guarda stock final: el signo se deduce del tipo, así que la relación tipo → entra/sale debe quedar en `TipoMovimientoEnum` (como ya lo hace `TipoMovimientoBodegaEnum`) para no duplicar el `switch`.

## 6. Reglas de piso

| Caso | Se cuenta |
|---|---|
| Vendido y pagado, aún sin recoger | No (ya salió del sistema) |
| Despacho o devolución pendiente de aprobar | No en el origen (ya se descontó) ni en el destino (aún no entra) |
| Separado en un empaque sin cerrar | Sí (aún no se descuenta) |
| Empaque cerrado, sin entregar | No (ya se descontó) |
| Recibido pero sin registrar la compra | No; apartarlo hasta registrarlo |

Todo movimiento físico se debe registrar en el sistema al momento. Un registro tardío aparece como diferencia falsa.

## 7. Modelo de datos

`conteos_inventario`: id, tipo de ubicación (`SUCURSAL`/`BODEGA`), id de sucursal o de bodega, estado, alcance, fecha de corte, fecha de cierre, usuario que abre, usuario que aprueba, observaciones.

`conteos_inventario_detalle`: id, id de conteo, id de producto, existencia al corte, cantidad contada (nula = no contado), existencia al contar, fecha de conteo, usuario que contó, diferencia, costo unitario (`precio_compra` al aprobar), incluido en el ajuste (sí/no). Único por (conteo, producto).

Valores nuevos: `TipoMovimientoEnum.AJUSTE_ENTRADA/AJUSTE_SALIDA`, `TipoMovimientoBodegaEnum.AJUSTE_ENTRADA/AJUSTE_SALIDA`, documento origen `CONTEO_INVENTARIO`. Revisar que las columnas `tipo_movimiento` admitan esos valores antes de desplegar (`ddl-auto=none`).

Scripts en `sql/conteo/`, a ejecutar antes del jar.

## 8. Aprobación

En una sola transacción:

1. Bloquear el conteo y comprobar que está `EN_REVISION`.
2. Por cada línea contada con diferencia, en orden de id de producto (evita interbloqueos): bloquear la fila de inventario (ya existe `PESSIMISTIC_WRITE`), sumar la diferencia y registrar el movimiento.
3. Si alguna línea quedaría negativa, no aplicar nada e indicar cuáles recontar.
4. Marcar `APROBADO`.

## 9. API y pantallas

| Método | Ruta | Rol |
|---|---|---|
| POST | `/api/conteos` | ADMIN |
| GET | `/api/conteos`, `/api/conteos/{id}` | ADMIN, INVENTARIO, BODEGA |
| PUT | `/api/conteos/{id}/lineas` (por id o código) | ADMIN, INVENTARIO (sucursal), BODEGA (bodega) |
| POST | `/api/conteos/{id}/lineas/excel` | igual que arriba |
| POST | `/api/conteos/{id}/revision`, `/reabrir`, `/aprobar`, `/anular` | ADMIN |
| GET | `/api/conteos/{id}/diferencias`, `/resumen` | ADMIN |
| GET | `/api/conteos/{id}/reporte` (hoja de conteo y diferencias) | según la vista |

Las respuestas para quien cuenta no incluyen existencias ni costos. Los errores de negocio van con 422.

Pantallas: listado de conteos, captura (buscador y lector, pendientes primero) y revisión (diferencias en unidades y al costo, con filtro de faltantes, sobrantes y no contados). Se reutilizan los estilos de listados y filtros del sistema.

## 10. Etapas

1. Rastro de ajustes y stock inicial (sección 5). Útil por sí sola.
2. Conteo en línea: apertura, captura, revisión, aprobación.
3. Hoja impresa, Excel con hora de conteo y reporte de diferencias.

## 11. Pruebas clave

- Venta entre el corte y la captura, y otra entre la captura y la aprobación (ejemplo de la sección 2).
- Captura posterior con movimientos después de la hora declarada.
- Línea que quedaría negativa: no se aplica nada.
- Doble aprobación simultánea: solo una aplica.
- Producto no contado: no cambia.

## 12. Decisiones tomadas

Confirmadas el 2026-12-28; la respuesta va entre paréntesis.

1. ¿Quién aprueba? (solo administrador)
2. ¿Conteo ciego? (sí)
3. ¿Se cuentan conteos parciales por categoría o siempre todo? (ambos)
4. ¿Las diferencias grandes exigen reconteo? (no; se revisan a mano)
5. ¿Se cuenta con lector de código, hoja impresa o ambos? (ambos; la hoja en la etapa 3)

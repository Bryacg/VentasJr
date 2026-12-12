package com.bryacg.ventasjr.domain

import kotlinx.serialization.Serializable

@Serializable
enum class Categoria { BOCADITO, BEBIDA }

@Serializable
data class Producto(
    val id: String,
    val nombre: String,
    val categoria: Categoria,
    val precioCentavos: Long,
    val unidadesPorLote: Int = 1,
    val minStockAlert: Int = 6
)

@Serializable
data class InventarioProducto(
    val productoId: String,
    val nombre: String,
    val precioCentavos: Long, // precio del día: el historial no cambia si luego sube
    val minStockAlert: Int,
    val stockInicial: Int,
    val reabastecimientos: List<Int> = emptyList(),
    val consumoInterno: Int = 0,
    val stockFinalFisico: Int? = null // null = todavía no se ha contado
) {
    val totalReabastecido: Int get() = reabastecimientos.sum()
    val totalDisponible: Int get() = stockInicial + totalReabastecido
}

@Serializable
enum class EstadoPedido { PENDIENTE, PAGADO_EFECTIVO, PAGADO_TRANSFERENCIA }

@Serializable
data class ItemPedido(
    val productoId: String,
    val cantidad: Int,
    val precioUnitarioCentavos: Long
)

@Serializable
data class Pedido(
    val id: String,
    val cliente: String,
    val items: List<ItemPedido>,
    val estado: EstadoPedido = EstadoPedido.PENDIENTE
) {
    val totalCentavos: Long get() = items.sumOf { it.cantidad * it.precioUnitarioCentavos }
}

@Serializable
data class MovimientoCaja(
    val id: String,
    val descripcion: String,
    val montoCentavos: Long
)

@Serializable
data class Jornada(
    val fecha: String,
    val activeSellerName: String,
    val inventario: List<InventarioProducto>,
    val pedidos: List<Pedido> = emptyList(),
    val gastos: List<MovimientoCaja> = emptyList(),
    val transferenciasManuales: List<MovimientoCaja> = emptyList(),
    val retirosDueno: List<MovimientoCaja> = emptyList(),
    val efectivoFisicoCentavos: Long = 0L
)
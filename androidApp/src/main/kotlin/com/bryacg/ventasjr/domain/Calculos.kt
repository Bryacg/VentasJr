package com.bryacg.ventasjr.domain

import kotlin.math.abs

fun Long.toCurrencyString(): String {
    val signo = if (this < 0) "-" else ""
    val valor = abs(this)
    val centavos = (valor % 100).toString().padStart(2, '0')
    return "$signo\$${valor / 100}.$centavos"
}

fun Jornada.stockTeorico(productoId: String): Int {
    val inv = inventario.first { it.productoId == productoId }
    val pedido = pedidos
        .flatMap { it.items }
        .filter { it.productoId == productoId }
        .sumOf { it.cantidad }
    return inv.totalDisponible - pedido - inv.consumoInterno
}

fun Jornada.tieneStockBajo(productoId: String): Boolean {
    val inv = inventario.first { it.productoId == productoId }
    return stockTeorico(productoId) <= inv.minStockAlert
}

// Se calcula desde los pedidos: al revertir un pago se resta solo
fun Jornada.totalTransferencias(): Long =
    transferenciasManuales.sumOf { it.montoCentavos } +
            pedidos.filter { it.estado == EstadoPedido.PAGADO_TRANSFERENCIA }
                .sumOf { it.totalCentavos }

data class LineaCierre(
    val productoId: String,
    val nombre: String,
    val vendidos: Int,
    val totalCentavos: Long
)

data class ResultadoCierre(
    val lineas: List<LineaCierre>,
    val unidadesVendidas: Int,
    val ventaBrutaCentavos: Long,
    val totalJustificadoCentavos: Long,
    val diferenciaCentavos: Long
)

fun Jornada.calcularCierre(): ResultadoCierre {
    val lineas = inventario.map { inv ->
        val final = requireNotNull(inv.stockFinalFisico) {
            "Falta contar el stock final de ${inv.nombre}"
        }
        require(final >= 0) { "Stock final negativo en ${inv.nombre}" }
        val vendidos = inv.totalDisponible - final - inv.consumoInterno
        require(vendidos >= 0) { "Sobran más unidades de las posibles en ${inv.nombre}" }
        LineaCierre(inv.productoId, inv.nombre, vendidos, vendidos * inv.precioCentavos)
    }
    val ventaBruta = lineas.sumOf { it.totalCentavos }
    val justificado = efectivoFisicoCentavos +
            gastos.sumOf { it.montoCentavos } +
            totalTransferencias() +
            retirosDueno.sumOf { it.montoCentavos }

    return ResultadoCierre(
        lineas = lineas,
        unidadesVendidas = lineas.sumOf { it.vendidos },
        ventaBrutaCentavos = ventaBruta,
        totalJustificadoCentavos = justificado,
        diferenciaCentavos = justificado - ventaBruta
    )
}
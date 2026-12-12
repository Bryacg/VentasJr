package com.bryacg.ventasjr.presentacion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bryacg.ventasjr.data.DatosVentas
import com.bryacg.ventasjr.data.VentasRepository
import com.bryacg.ventasjr.data.fechaDeHoy
import com.bryacg.ventasjr.data.nuevoId
import com.bryacg.ventasjr.domain.Categoria
import com.bryacg.ventasjr.domain.InventarioProducto
import com.bryacg.ventasjr.domain.Jornada
import com.bryacg.ventasjr.domain.Producto
import com.bryacg.ventasjr.domain.stockTeorico
import com.bryacg.ventasjr.domain.tieneStockBajo
import com.bryacg.ventasjr.domain.toCurrencyString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ProductoUi(
    val id: String,
    val nombre: String,
    val precio: String,
    val minStockAlert: Int,
    val stockTeorico: Int?,
    val totalReabastecido: Int,
    val consumoInterno: Int,
    val stockFinalFisico: Int?,
    val stockBajo: Boolean
)

data class InventarioUiState(
    val vendedor: String? = null,
    val fecha: String? = null,
    val productos: List<ProductoUi> = emptyList(),
    val error: String? = null
) {
    val hayJornada: Boolean get() = vendedor != null
}

class InventarioViewModel(private val repository: VentasRepository) : ViewModel() {

    private val error = MutableStateFlow(repository.errorCarga)

    val uiState: StateFlow<InventarioUiState> =
        combine(repository.datos, error) { datos, mensaje -> construirEstado(datos, mensaje) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                construirEstado(repository.datos.value, error.value)
            )

    fun agregarProducto(
        nombre: String,
        categoria: Categoria,
        precioCentavos: Long,
        unidadesPorLote: Int = 1,
        minStockAlert: Int = 6
    ) = ejecutar {
        require(nombre.isNotBlank()) { "Escribe el nombre del producto" }
        require(precioCentavos > 0) { "El precio debe ser mayor que cero" }
        require(unidadesPorLote > 0) { "Las unidades por lote deben ser mayores que cero" }
        require(minStockAlert >= 0) { "El umbral no puede ser negativo" }

        val producto = Producto(
            nuevoId(), nombre.trim(), categoria, precioCentavos, unidadesPorLote, minStockAlert
        )
        repository.actualizar { datos ->
            datos.copy(
                productos = datos.productos + producto,
                jornada = datos.jornada?.let {
                    it.copy(inventario = it.inventario + producto.aInventario(0))
                }
            )
        }
    }

    fun iniciarJornada(vendedor: String, stockInicial: Map<String, Int>) = ejecutar {
        require(vendedor.isNotBlank()) { "Escribe el nombre del vendedor" }
        require(stockInicial.values.all { it >= 0 }) { "El stock inicial no puede ser negativo" }

        repository.actualizar { datos ->
            check(datos.jornada == null) { "Ya hay una jornada abierta" }
            require(datos.productos.isNotEmpty()) { "Primero agrega productos" }
            datos.copy(
                jornada = Jornada(
                    fecha = fechaDeHoy(),
                    activeSellerName = vendedor.trim(),
                    inventario = datos.productos.map { it.aInventario(stockInicial[it.id] ?: 0) }
                )
            )
        }
    }

    fun reabastecer(productoId: String, lotes: Int, unidadesSueltas: Int) = ejecutar {
        require(lotes >= 0 && unidadesSueltas >= 0) { "Las cantidades no pueden ser negativas" }
        val producto = requireNotNull(repository.datos.value.productos.find { it.id == productoId }) {
            "Producto no encontrado"
        }
        val unidades = lotes * producto.unidadesPorLote + unidadesSueltas
        require(unidades > 0) { "Ingresa al menos una unidad" }

        cambiarInventario(productoId) { _, inv ->
            inv.copy(reabastecimientos = inv.reabastecimientos + unidades)
        }
    }

    fun registrarConsumo(productoId: String, cantidad: Int) = ejecutar {
        require(cantidad > 0) { "La cantidad debe ser mayor que cero" }
        cambiarInventario(productoId) { jornada, inv ->
            require(cantidad <= jornada.stockTeorico(productoId)) { "No hay suficiente stock" }
            inv.copy(consumoInterno = inv.consumoInterno + cantidad)
        }
    }

    fun registrarConteoFinal(productoId: String, cantidad: Int) = ejecutar {
        cambiarInventario(productoId) { _, inv ->
            require(cantidad in 0..(inv.totalDisponible - inv.consumoInterno)) {
                "El conteo no coincide con las unidades disponibles"
            }
            inv.copy(stockFinalFisico = cantidad)
        }
    }

    fun cambiarUmbral(productoId: String, umbral: Int) = ejecutar {
        require(umbral >= 0) { "El umbral no puede ser negativo" }
        repository.actualizar { datos ->
            datos.copy(
                productos = datos.productos.map {
                    if (it.id == productoId) it.copy(minStockAlert = umbral) else it
                },
                jornada = datos.jornada?.let { jornada ->
                    jornada.copy(inventario = jornada.inventario.map {
                        if (it.productoId == productoId) it.copy(minStockAlert = umbral) else it
                    })
                }
            )
        }
    }

    private fun cambiarInventario(
        productoId: String,
        cambio: (Jornada, InventarioProducto) -> InventarioProducto
    ) {
        repository.actualizar { datos ->
            val jornada = checkNotNull(datos.jornada) { "Primero inicia la jornada" }
            require(jornada.inventario.any { it.productoId == productoId }) {
                "Producto no encontrado"
            }
            datos.copy(
                jornada = jornada.copy(inventario = jornada.inventario.map {
                    if (it.productoId == productoId) cambio(jornada, it) else it
                })
            )
        }
    }

    private fun ejecutar(accion: () -> Unit) {
        error.value = try {
            accion()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        } catch (e: IllegalStateException) {
            e.message
        }
    }

    private fun construirEstado(datos: DatosVentas, mensaje: String?): InventarioUiState {
        val jornada = datos.jornada
        return InventarioUiState(
            vendedor = jornada?.activeSellerName,
            fecha = jornada?.fecha,
            productos = datos.productos.map { producto ->
                val inv = jornada?.inventario?.find { it.productoId == producto.id }
                ProductoUi(
                    id = producto.id,
                    nombre = producto.nombre,
                    precio = producto.precioCentavos.toCurrencyString(),
                    minStockAlert = producto.minStockAlert,
                    stockTeorico = inv?.let { jornada.stockTeorico(producto.id) },
                    totalReabastecido = inv?.totalReabastecido ?: 0,
                    consumoInterno = inv?.consumoInterno ?: 0,
                    stockFinalFisico = inv?.stockFinalFisico,
                    stockBajo = inv != null && jornada.tieneStockBajo(producto.id)
                )
            },
            error = mensaje
        )
    }

    private fun Producto.aInventario(stockInicial: Int) = InventarioProducto(
        productoId = id,
        nombre = nombre,
        precioCentavos = precioCentavos,
        minStockAlert = minStockAlert,
        stockInicial = stockInicial
    )
}
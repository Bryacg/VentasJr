package com.bryacg.ventasjr.data

import com.russhwolf.settings.MapSettings
import com.ventasjr.domain.Categoria
import com.ventasjr.domain.Producto
import kotlin.test.Test
import kotlin.test.assertEquals

class VentasRepositoryTest {
    @Test
    fun guardaYVuelveACargar() {
        val settings = MapSettings()
        val producto = Producto("cola", "Cola", Categoria.BEBIDA, 75)

        SettingsVentasRepository(settings).actualizar { it.copy(productos = listOf(producto)) }

        assertEquals(listOf(producto), SettingsVentasRepository(settings).datos.value.productos)
    }
}
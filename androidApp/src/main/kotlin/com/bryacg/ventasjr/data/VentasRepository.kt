package com.bryacg.ventasjr.data

import com.bryacg.ventasjr.domain.Jornada
import com.bryacg.ventasjr.domain.Producto
import com.russhwolf.settings.Settings
import com.ventasjr.domain.Jornada
import com.ventasjr.domain.Producto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class DatosVentas(
    val productos: List<Producto> = emptyList(),
    val jornada: Jornada? = null
)

interface VentasRepository {
    val datos: StateFlow<DatosVentas>
    val errorCarga: String?
    fun actualizar(cambio: (DatosVentas) -> DatosVentas)
}

class SettingsVentasRepository(private val settings: Settings) : VentasRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val cargados: Result<DatosVentas> = runCatching {
        settings.getStringOrNull(CLAVE)
            ?.let { json.decodeFromString<DatosVentas>(it) }
            ?: DatosVentas()
    }

    override val errorCarga: String? =
        if (cargados.isFailure) "No se pudieron leer los datos guardados" else null

    private val _datos = MutableStateFlow(cargados.getOrDefault(DatosVentas()))
    override val datos: StateFlow<DatosVentas> = _datos.asStateFlow()

    override fun actualizar(cambio: (DatosVentas) -> DatosVentas) {
        // Si la lectura falló, no se sobrescribe lo que ya estaba guardado
        check(errorCarga == null) { errorCarga.orEmpty() }
        val nuevos = cambio(_datos.value)
        settings.putString(CLAVE, json.encodeToString(nuevos))
        _datos.value = nuevos
    }

    private companion object {
        const val CLAVE = "ventas_datos_v1"
    }
}
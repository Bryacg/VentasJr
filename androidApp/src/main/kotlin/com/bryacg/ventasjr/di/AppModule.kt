package com.bryacg.ventasjr.di

import androidx.compose.ui.text.font.FontVariation.Settings
import com.bryacg.ventasjr.data.SettingsVentasRepository
import com.bryacg.ventasjr.data.VentasRepository



object AppModule {
    val repository: VentasRepository by lazy { SettingsVentasRepository(Settings()) }
}
package com.bryacg.ventasjr.data

import kotlin.random.Random
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun nuevoId(): String =
    "${Clock.System.now().toEpochMilliseconds()}-${Random.nextInt(100_000, 999_999)}"

fun fechaDeHoy(): String =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
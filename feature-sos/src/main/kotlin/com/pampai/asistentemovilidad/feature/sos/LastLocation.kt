package com.pampai.asistentemovilidad.feature.sos

import android.content.Context
import android.location.Location
import android.location.LocationManager

/**
 * Última ubicación conocida por GPS o red, sin pedir una lectura fresca (evita
 * la complejidad de un callback de un solo uso para este MVP). Devuelve `null`
 * si no hay permiso o el dispositivo todavía no tiene ninguna fijación previa.
 */
internal fun lastKnownLocation(context: Context): Location? {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return null
    return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstNotNullOfOrNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }
}

package mx.taxiruta

import android.content.Context
import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.Marker

/**
 * Mapa tipo Uber para taxista.
 *
 * - Capa base OpenStreetMap (osmdroid)
 * - Ubicación actual del taxista (GPS overlay)
 * - Marcador del taxista, del pasajero y del destino
 * - Polilínea de ruta entre puntos
 *
 * Implementación original de TaxiRuta (no derivada de Waze ni Uber).
 */
@Composable
fun Mapa(
    context: Context,
    modifier: Modifier = Modifier.fillMaxSize(),
    taxista: GeoPoint? = null,
    pasajero: GeoPoint? = null,
    destino: GeoPoint? = null,
    ruta: List<GeoPoint>? = null,
    viewKey: Any = Unit
) {
    AndroidView(
        factory = { ctx ->
            Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(16.0)

                // Overlay de ubicación actual (GPS del teléfono)
                val locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(ctx), this)
                locationOverlay.enableMyLocation()
                overlays.add(locationOverlay)

                // Marcador del taxista (conductor)
                taxista?.let { t ->
                    val m = Marker(this).apply {
                        setPosition(t)
                        title = "Taxista"
                        isDraggable = false
                    }
                    overlays.add(m)
                }

                // Marcador del pasajero (origen de la carrera)
                pasajero?.let { p ->
                    val m = Marker(this).apply {
                        setPosition(p)
                        title = "Pasajero"
                        isDraggable = false
                    }
                    overlays.add(m)
                }

                // Marcador del destino
                destino?.let { d ->
                    val m = Marker(this).apply {
                        setPosition(d)
                        title = "Destino"
                        isDraggable = false
                    }
                    overlays.add(m)
                }

                // Polilínea de ruta
                ruta?.takeIf { it.size >= 2 }?.let { puntos ->
                    val poly = Polyline(this).apply {
                        setPoints(puntos)
                        width = 7f
                        color = Color.parseColor("#FF3B30") // rojo tipo Uber
                    }
                    overlays.add(poly)
                }

                // Centrar cámara en el taxista si hay posición
                taxista?.let { controller.setCenter(it) }

                invalidate()
            }
        },
        modifier = modifier,
        key = viewKey
    )
}

/** Calcula una polilínea recta simple entre dos puntos (estimación visual). */
fun calcularRutaRecta(origen: GeoPoint, destino: GeoPoint): List<GeoPoint> {
    val pasos = 30
    val puntos = mutableListOf<GeoPoint>()
    for (i in 0..pasos) {
        val t = i / pasos.toDouble()
        val lat = origen.latitude + (destino.latitude - origen.latitude) * t
        val lon = origen.longitude + (destino.longitude - origen.longitude) * t
        puntos.add(GeoPoint(lat, lon))
    }
    return puntos
}

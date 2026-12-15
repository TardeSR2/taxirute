package mx.taxiruta

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import android.graphics.Color

/**
 * Mapa de Xalapa con:
 * - Capa base OpenStreetMap (osmdroid)
 * - Ubicación actual del taxista (GPS overlay)
 * - Marcador de origen y destino
 * - Polilínea de ruta entre origen y destino (cuando se proveen ambos puntos)
 *
 * Implementación original de TaxiRuta (no derivada de Waze).
 */
@Composable
fun Mapa(
    context: Context,
    modifier: Modifier = Modifier.fillMaxSize(),
    destino: GeoPoint? = null,
    ruta: MutableState<List<GeoPoint>?> = remember { mutableStateOf(null) }
) {
    AndroidView(
        factory = { ctx ->
            Configuration.getInstance().load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                controller.setZoom(14.0)
                controller.setCenter(GeoPoint(19.5438, -96.9102)) // Centro Xalapa
                setMultiTouchControls(true)

                // Overlay de ubicación actual (GPS)
                val locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(ctx), this)
                locationOverlay.enableMyLocation()
                locationOverlay.enableFollowLocation()
                overlays.add(locationOverlay)

                // Marcador de origen (posición actual del taxista)
                val origenMarker = Marker(this).apply {
                    setPosition(GeoPoint(19.5438, -96.9102))
                    title = "Tu ubicación"
                    isDraggable = false
                }
                overlays.add(origenMarker)

                // Marcador de destino, si se proporciona
                destino?.let { d ->
                    val destMarker = Marker(this).apply {
                        setPosition(d)
                        title = "Destino"
                        isDraggable = false
                    }
                    overlays.add(destMarker)
                }

                // Dibujar polilínea de ruta si hay puntos calculados
                ruta.value?.let { puntos ->
                    if (puntos.size >= 2) {
                        val poly = Polyline(this).apply {
                            setPoints(puntos)
                            width = 5f
                            color = Color.parseColor("#6B5000") // color marca TaxiRuta
                        }
                        overlays.add(poly)
                    }
                }

                invalidate()
            }
        },
        modifier = modifier
    )
}

/** Calcula una polilínea simple (recta) entre origen y destino para mostrar la ruta. */
fun calcularRutaRecta(origen: GeoPoint, destino: GeoPoint): List<GeoPoint> {
    val pasos = 20
    val puntos = mutableListOf<GeoPoint>()
    for (i in 0..pasos) {
        val t = i / pasos.toDouble()
        val lat = origen.latitude + (destino.latitude - origen.latitude) * t
        val lon = origen.longitude + (destino.longitude - origen.longitude) * t
        puntos.add(GeoPoint(lat, lon))
    }
    return puntos
}

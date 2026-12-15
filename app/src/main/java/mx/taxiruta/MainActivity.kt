package mx.taxiruta

import android.Manifest
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Power
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.taxiruta.tarifa.*
import org.osmdroid.util.GeoPoint
import java.time.LocalDate
import java.util.Locale

private data class Ubicacion(val lat: Double, val lon: Double)

private fun formatDistance(distanceKm: Double?): String =
    String.format(Locale.US, "%.1f", distanceKm ?: 0.0)

private fun destinoGeoPoint(destino: Destino?): GeoPoint? =
    destino?.let { GeoPoint(19.5438 + it.perimetro * 0.001, -96.9102 + it.perimetro * 0.001) }

class MainActivity : ComponentActivity() {

    private var locationPermissionLauncher by mutableStateOf(
        registerForActivityResult(RequestMultiplePermissions()) { granted ->
            if (granted.values.all { it }) {
                // Permisos concedidos: el mapa usará GPS
            }
        }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val datos = runCatching { Tarifario.leer(assets.open("tarifas.txt").bufferedReader().use { it.readText() }) }
        setContent {
            val colores = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF000000))
                else lightColorScheme(primary = Color(0xFF000000))
            MaterialTheme(colores) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    datos.fold({ TaxistaUI(it) }, {
                        Text("No se pudo leer el tarifario: ${it.message}", Modifier.padding(24.dp))
                    })
                }
            }
        }
    }
}
/** Pantalla principal tipo Uber para el conductor. */
@Composable
private fun TaxistaUI(tarifario: Tarifario) {
    var estado by remember { mutableStateOf(EstadoConductor.DISPONIBLE) }
    var mostrarPanelDestino by remember { mutableStateOf(false) }
    var textoDestino by remember { mutableStateOf("") }
    var destinoSeleccionado by remember { mutableStateOf<Destino?>(null) }
    var viajeActivo by remember { mutableStateOf<Viaje?>(null) }

    // Posición simulada del taxista (centro Xalapa)
    val taxistaPos = Ubicacion(19.5438, -96.9102)
    val taxistaGeo = GeoPoint(taxistaPos.lat, taxistaPos.lon)

    // Si hay destino y no hay viaje aún, calcular tarifa estimada
    val tarifaEstimada = if (destinoSeleccionado != null && viajeActivo == null) {
        val c = tarifario.cotizar(destinoSeleccionado, LocalDate.now())
        if (c is Cotizacion.Tabulador) c.pesos else 0
    } else 0

    Column(Modifier.fillMaxSize()) {
        // --- Mapa ocupa todo ---
        Box(Modifier.weight(1f)) {
            Mapa(
                context = LocalContext.current,
                modifier = Modifier.fillMaxSize(),
                taxista = taxistaGeo,
                pasajero = if (estado == EstadoConductor.ACEPTADO || estado == EstadoConductor.EN_CURSO)
                    viajeActivo?.origen else null,
                destino = if (estado == EstadoConductor.EN_CURSO || destinoSeleccionado != null)
                    destinoGeoPoint(destinoSeleccionado) else null,
                ruta = if (destinoSeleccionado != null && viajeActivo == null)
                    calcularRutaRecta(
                        taxistaGeo,
                        destinoGeoPoint(destinoSeleccionado) ?: taxistaGeo
                    )
                else null,
                viewKey = estado
            )

            // Botón flotante "Ir online" / "Ir offline"
            if (estado == EstadoConductor.DISPONIBLE) {
                FloatingActionButton(
                    onClick = { estado = EstadoConductor.DISPONIBLE },
                    containerColor = Color(0xFF000000)
                ) { Icon(Icons.Default.Power, contentDescription = null) }
            }
        }

        // --- Panel inferior tipo Uber ---
        when (estado) {
            EstadoConductor.DISPONIBLE -> PanelDisponible(
                onBuscarDestino = { mostrarPanelDestino = true },
                onAceptarViaje = {
                    // Simulación: aceptar un viaje de prueba
                    val d = tarifario.buscar("Sumidero").firstOrNull()
                        ?: tarifario.destinos.first()
                    destinoSeleccionado = d
                    estado = EstadoConductor.ACEPTADO
                    viajeActivo = Viaje(
                        pasajero = "Pasajero",
                        origen = GeoPoint(19.5300, -96.8950),
                        destino = destinoGeoPoint(d),
                        tarifaEstimada = tarifaEstimada,
                        distanciaKm = 4.2,
                        tiempoMin = 15
                    )
                }
            )

            EstadoConductor.ACEPTADO -> PanelAceptado(
                pasajero = viajeActivo?.pasajero ?: "Pasajero",
                distancia = "${formatDistance(viajeActivo?.distanciaKm)} km",
                tiempo = "${viajeActivo?.tiempoMin ?: 0} min",
                tarifa = viajeActivo?.tarifaEstimada ?: 0,
                onRecoger = { estado = EstadoConductor.EN_CURSO },
                onCancelar = { estado = EstadoConductor.DISPONIBLE; viajeActivo = null; destinoSeleccionado = null }
            )

            EstadoConductor.EN_CURSO -> PanelEnCurso(
                destino = viajeActivo?.destino?.let { "Destino" } ?: "Destino",
                distancia = "${formatDistance(viajeActivo?.distanciaKm)} km",
                tiempo = "${viajeActivo?.tiempoMin ?: 0} min",
                tarifa = viajeActivo?.tarifaEstimada ?: 0,
                onFinalizar = {
                    estado = EstadoConductor.FINALIZADO
                }
            )

            EstadoConductor.FINALIZADO -> PanelFinalizado(
                tarifa = viajeActivo?.tarifaEstimada ?: 0,
                onNuevoViaje = {
                    estado = EstadoConductor.DISPONIBLE
                    viajeActivo = null
                    destinoSeleccionado = null
                }
            )
        }

        // Panel de selección de destino (overlay)
        if (mostrarPanelDestino) {
            PanelDestino(
                tarifario = tarifario,
                texto = textoDestino,
                onTextoCambio = { textoDestino = it },
                onSeleccionar = { d ->
                    destinoSeleccionado = d
                    textoDestino = d.nombre
                    mostrarPanelDestino = false
                },
                onCerrar = { mostrarPanelDestino = false },
                origen = taxistaPos
            )
        }
    }
}

/* ---------------- Paneles inferiores ---------------- */

@Composable
private fun PanelDisponible(
    onBuscarDestino: () -> Unit,
    onAceptarViaje: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surface),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TaxiRuta", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Modo disponible. Esperando solicitudes.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        Button(
            onClick = onAceptarViaje,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF000000))
        ) {
            Text("Buscar pasajeros cercanos", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }

        Button(
            onClick = onBuscarDestino,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("Establecer destino personal", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun PanelAceptado(
    pasajero: String,
    distancia: String,
    tiempo: String,
    tarifa: Int,
    onRecoger: () -> Unit,
    onCancelar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surface),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Viaje aceptado", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Recoger a $pasajero", style = MaterialTheme.typography.bodyLarge)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Distancia: $distancia", style = MaterialTheme.typography.bodyMedium)
            Text("Tiempo: $tiempo", style = MaterialTheme.typography.bodyMedium)
        }
        Text("Tarifa estimada: $tarifa", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Button(
                onClick = onRecoger,
                modifier = Modifier.weight(1f).height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF000000))
            ) { Text("Llegué al pasajero") }
            Button(
                onClick = onCancelar,
                modifier = Modifier.weight(1f).height(52.dp)
            ) { Text("Cancelar") }
        }
    }
}

@Composable
private fun PanelEnCurso(
    destino: String,
    distancia: String,
    tiempo: String,
    tarifa: Int,
    onFinalizar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surface),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Viaje en curso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("$destino", style = MaterialTheme.typography.bodyLarge)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Faltan: $distancia", style = MaterialTheme.typography.bodyMedium)
            Text("ETA: $tiempo min", style = MaterialTheme.typography.bodyMedium)
        }
        Text("Ganancia estimada: $tarifa", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF006400))

        Button(
            onClick = onFinalizar,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF000000))
        ) {
            Text("Finalizar viaje", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun PanelFinalizado(
    tarifa: Int,
    onNuevoViaje: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surface),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Viaje finalizado", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Ganancia: $tarifa", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF006400))

        Button(
            onClick = onNuevoViaje,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF000000))
        ) {
            Text("Nuevo viaje", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

/* ---------------- Panel de selección de destino ---------------- */

@Composable
private fun PanelDestino(
    tarifario: Tarifario,
    texto: String,
    onTextoCambio: (String) -> Unit,
    onSeleccionar: (Destino) -> Unit,
    onCerrar: () -> Unit,
    origen: Ubicacion
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Destino", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onCerrar) { Icon(Icons.Default.Close, contentDescription = null) }
        }

        OutlinedTextField(
            value = texto,
            onValueChange = { onTextoCambio(it) },
            label = { Text("¿A dónde va el pasajero?") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        val lista = if (texto.isBlank()) tarifario.destinos else tarifario.buscar(texto)
        if (lista.isEmpty()) {
            Text("Destino sin registrar. Acuerde el precio.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error)
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(lista) { d ->
                val c = tarifario.cotizar(d, LocalDate.now())
                val tarifa = if (c is Cotizacion.Tabulador) c.pesos else null
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onSeleccionar(d) }.padding(vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(d.nombre, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Text("P${d.perimetro}${if (tarifa != null) " • $tarifa pesos" else " • Precio por acordar"}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (tarifa != null) "$tarifa" else "A convenir", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary)
                    HorizontalDivider()
                }
            }
        }
    }
}

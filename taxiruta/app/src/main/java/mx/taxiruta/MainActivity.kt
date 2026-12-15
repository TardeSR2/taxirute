package mx.taxiruta

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.taxiruta.tarifa.*
import org.osmdroid.util.GeoPoint
import java.time.LocalDate
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var locationPermissionLauncher: ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locationPermissionLauncher = registerForActivityResult(RequestMultiplePermissions()) { granted ->
            if (granted.values.all { it }) {
                // Permisos concedidos: el mapa ya usará GPS
            }
        }
        locationPermissionLauncher.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ))
        val datos = runCatching { Tarifario.leer(assets.open("tarifas.txt").bufferedReader().use { it.readText() }) }
        setContent {
            val colores = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFFFC933))
                else lightColorScheme(primary = Color(0xFF6B5000))
            MaterialTheme(colores) {
                Surface(Modifier.fillMaxSize()) {
                    datos.fold({ Cotizador(it) }, { Text("No se pudo leer el tarifario: ${it.message}", Modifier.safeDrawingPadding().padding(24.dp)) })
                }
            }
        }
    }
}

@Composable
fun Cotizador(tarifario: Tarifario) {
    var texto by remember { mutableStateOf("") }
    var elegido by remember { mutableStateOf<Destino?>(null) }
    var cobrado by remember { mutableStateOf("") }
    var mostrarMapa by remember { mutableStateOf(false) }
    val origen = Ubicacion(19.5438, -96.9102) // Centro de Xalapa
    val rutaPuntos = remember { mutableStateOf<List<GeoPoint>?>(null) }

    if (mostrarMapa) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopBar(title = "Mapa Xalapa", onBack = { mostrarMapa = false })
            Mapa(
                context = LocalContext.current,
                modifier = Modifier.weight(1f),
                destino = elegido?.ubicacion?.let { GeoPoint(it.lat, it.lon) },
                ruta = rutaPuntos
            )
        }
        // Dibujar la ruta al abrir el mapa si hay destino
        val destinoElegido = elegido
        if (destinoElegido != null && destinoElegido.ubicacion != null && rutaPuntos.value == null) {
            val dGeo = GeoPoint(destinoElegido.ubicacion!!.lat, destinoElegido.ubicacion!!.lon)
            val oGeo = GeoPoint(origen.lat, origen.lon)
            rutaPuntos.value = calcularRutaRecta(oGeo, dGeo)
        }
        return
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(10.dp)) {
        TopBar(title = "TaxiRuta", onBack = {})

        Text("¿A dónde va?", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(texto, { texto = it; elegido = null; cobrado = "" },
            label = { Text("Destino") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        if (elegido == null) {
            val lista = if (texto.isBlank()) tarifario.destinos else tarifario.buscar(texto)
            if (lista.isEmpty()) {
                Text("Destino sin registrar. Acuerde el precio antes de salir.", fontSize = 18.sp)
            }
            LazyColumn(Modifier.weight(1f)) {
                items(lista) { d ->
                    Row(Modifier.fillMaxWidth().clickable { elegido = d; texto = d.nombre }.padding(vertical = 14.dp)) {
                        Text(d.nombre, Modifier.weight(1f), fontSize = 18.sp)
                        Text("P${d.perimetro}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider()
                }
            }
        } else {
            val hoy = LocalDate.now()
            val destinoElegido = elegido
            val c = if (destinoElegido != null) {
                tarifario.cotizar(destinoElegido, hoy, origen)
            } else {
                return
            }

            ResumenCarrera(d = destinoElegido, c = c, origen = origen)

            Spacer(Modifier.weight(1f))

            OutlinedTextField(cobrado, { nuevo -> cobrado = nuevo.filter(Char::isDigit).take(4) },
                label = { Text("Precio acordado (pesos)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth())
            val cobradoInt = cobrado.toIntOrNull() ?: 0
            val oficial = c.oficial
            val extra = if (oficial is Cotizacion.Tabulador) maxOf(0, cobradoInt - oficial.pesos) else 0
            if (extra > 0) {
                Text("Excede el tabulador por $$extra.", color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            }
            if (!c.rentable && c.sugerida > 0) {
                Text("Advertencia: ganancia operativa baja (${c.gananciaOperativa.toInt()} pesos).", color = Color(0xFFFFA500), fontSize = 14.sp)
            }

            Button({ elegido = null; texto = ""; cobrado = "" }, Modifier.fillMaxWidth().height(52.dp)) {
                Text("Nueva cotización", fontSize = 18.sp)
            }
        }

        Spacer(Modifier.height(8.dp))
        Button({ mostrarMapa = true }, Modifier.fillMaxWidth().height(48.dp)) {
            Text("Ver mapa de Xalapa (tu ubicación)", fontSize = 16.sp)
        }
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Text("←")
        }
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
    }
    HorizontalDivider()
}

@Composable
fun ResumenCarrera(d: Destino, c: CotizacionDetallada, origen: Ubicacion) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Origen: Centro de Xalapa", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Destino: ${d.nombre}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        HorizontalDivider()

        fila("Distancia", "${formatearUno(c.distanciaKm)} km")
        fila("Tiempo estimado", "${c.tiempoEstimadoMin} min")
        fila("Tiempo por tráfico", "${c.tiempoTraficoMin} min")
        fila("Tiempo total", "${c.tiempoTotalMin} min")
        fila("Combustible estimado", "\$${formatearUno(c.costoCombustible)}")
        fila("Costo por km", "\$${formatearUno(c.costoPorKm)}")
        fila("Ingreso por hora", "\$${formatearUno(c.ingresoPorHora)}")
        fila("Ganancia operativa", "\$${formatearUno(c.gananciaOperativa)}")

        val oficial = c.oficial
        when (oficial) {
            is Cotizacion.Tabulador -> {
                fila("Tarifa oficial (perímetro ${oficial.perimetro})", "\$${oficial.pesos}")
                if (!oficial.verificado) {
                    Text("Nota: falta verificar ubicación oficial de este destino.", fontSize = 12.sp, color = Color(0xFFFFA500))
                }
            }
            Cotizacion.AConvenir -> fila("Tarifa oficial", "No aplica — acuerde precio")
        }

        fila("Precio sugerido", "\$${c.sugerida}", bold = true, color = MaterialTheme.colorScheme.primary)
        Text("Costo = Base + Recargo + (Km × PK) + (Min × PT). Tarifa sugerida ≠ tarifa oficial.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("Rutas alternativas:", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        LazyColumn(Modifier.fillMaxWidth()) {
            items(c.rutasAlternativas) { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(r.tipo, Modifier.weight(1f), fontSize = 15.sp)
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${formatearUno(r.distanciaKm)} km • ${r.tiempoMin} min", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun fila(etiqueta: String, valor: String, bold: Boolean = false, color: Color? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(etiqueta, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = color ?: Color.Unspecified)
    }
    HorizontalDivider()
}

private fun formatearUno(valor: Double): String =
    String.format(Locale.US, "%.1f", valor)
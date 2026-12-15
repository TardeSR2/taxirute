package mx.taxiruta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.taxiruta.tarifa.*
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    if (mostrarMapa) {
        val ctx = LocalContext.current
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Button({ mostrarMapa = false }, Modifier.fillMaxWidth().padding(8.dp)) { Text("Volver al cotizador") }
            Mapa(ctx, Modifier.weight(1f))
        }
        return
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), Arrangement.spacedBy(12.dp)) {
        Button({ mostrarMapa = true }, Modifier.fillMaxWidth().height(48.dp)) { Text("Ver mapa de Xalapa", fontSize = 16.sp) }
        OutlinedTextField(texto, { texto = it; elegido = null; cobrado = "" },
            label = { Text("¿A dónde va?") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        if (elegido == null) {
            val lista = if (texto.isBlank()) tarifario.destinos else tarifario.buscar(texto)
            if (lista.isEmpty()) Text("Destino sin registrar. Acuerde el precio antes de salir.", fontSize = 22.sp)
            LazyColumn(Modifier.weight(1f)) {
                items(lista) { d ->
                    Text(d.nombre, Modifier.fillMaxWidth().clickable { elegido = d; texto = d.nombre }.padding(vertical = 18.dp), fontSize = 20.sp)
                    HorizontalDivider()
                }
            }
        } else {
            val c = tarifario.cotizar(elegido, LocalDate.now())
            Spacer(Modifier.weight(1f))
            when (c) {
                is Cotizacion.Tabulador -> {
                    Text("$${c.pesos}", fontSize = 96.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(if (c.verificado) "Tarifa oficial, perímetro ${c.perimetro}"
                        else "Tabulador del perímetro ${c.perimetro}. Falta verificar la ubicación de este destino.", fontSize = 20.sp)
                    Text("Referencia para viajes desde el Centro (regla por confirmar).")
                    Text("Vigente desde ${tarifario.vigenteDesde}. ${tarifario.fuente}.")
                }
                Cotizacion.AConvenir -> Text("Acuerde el precio antes de salir.", fontSize = 28.sp)
            }
            Spacer(Modifier.weight(1f))
            OutlinedTextField(cobrado, { nuevo -> cobrado = nuevo.filter(Char::isDigit).take(4) },
                label = { Text("Precio acordado (pesos)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            val extra = excedente(c, cobrado.toIntOrNull() ?: 0)
            if (extra > 0) Text("Excede el tabulador por $$extra.", color = MaterialTheme.colorScheme.error, fontSize = 18.sp)
            Button({ elegido = null; texto = ""; cobrado = "" }, Modifier.fillMaxWidth().height(64.dp)) { Text("Nueva cotización", fontSize = 20.sp) }
        }
    }
}

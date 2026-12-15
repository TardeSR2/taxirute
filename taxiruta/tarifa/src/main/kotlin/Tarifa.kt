package mx.taxiruta.tarifa

import java.text.Normalizer
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.atan2
import kotlin.math.PI
import kotlin.math.max

data class Ubicacion(val lat: Double, val lon: Double)

data class Destino(
    val nombre: String,
    val perimetro: Int,
    val verificado: Boolean,
    val ubicacion: Ubicacion? = null
)

sealed interface Cotizacion {
    data class Tabulador(
        val pesos: Int,
        val perimetro: Int,
        val verificado: Boolean,
        val distanciaKm: Double,
        val tiempoMin: Int,
        val costoCombustible: Double,
        val gananciaOperativa: Double
    ) : Cotizacion
    data object AConvenir : Cotizacion
}

/** Resultado de cotización con tres alternativas de ruta y detalle de rentabilidad. */
data class CotizacionDetallada(
    val oficial: Cotizacion,
    val sugerida: Int,               // precio sugerido al pasajero (pesos)
    val distanciaKm: Double,
    val tiempoEstimadoMin: Int,
    val tiempoTraficoMin: Int,
    val tiempoTotalMin: Int,
    val costoCombustible: Double,
    val costoPorKm: Double,
    val ingresoPorHora: Double,
    val gananciaOperativa: Double,
    val rentable: Boolean,
    val rutasAlternativas: List<RutaAlternativa>
)

data class RutaAlternativa(
    val tipo: String,          // "Más rápida", "Más corta", "Más económica"
    val distanciaKm: Double,
    val tiempoMin: Int,
    val costoOperativo: Double
)

class Tarifario(
    val vigenteDesde: LocalDate,
    val fuente: String,
    private val montos: Map<Int, Int>,
    val destinos: List<Destino>
) {

    fun buscar(texto: String): List<Destino> {
        val q = normalizar(texto)
        return if (q.isEmpty()) emptyList() else destinos.filter { q in normalizar(it.nombre) }
    }

    fun cotizar(destino: Destino?, fecha: LocalDate, origen: Ubicacion): CotizacionDetallada {
        if (destino == null || fecha < vigenteDesde || destino.ubicacion == null) {
            return CotizacionDetallada(
                oficial = Cotizacion.AConvenir,
                sugerida = 0, distanciaKm = 0.0, tiempoEstimadoMin = 0,
                tiempoTraficoMin = 0, tiempoTotalMin = 0, costoCombustible = 0.0,
                costoPorKm = 0.0, ingresoPorHora = 0.0, gananciaOperativa = 0.0,
                rentable = false, rutasAlternativas = emptyList()
            )
        }

        val distanciaKm = haversine(origen, destino.ubicacion!!)
        val velocidadPromedio = 25.0 // km/h aproximado en ciudad (Xalapa)
        val tiempoBaseMin = (distanciaKm / velocidadPromedio * 60).toInt().coerceAtLeast(2)
        val tiempoTraficoMin = (tiempoBaseMin * 0.25).toInt().coerceAtLeast(1) // +25% tráfico
        val tiempoTotalMin = tiempoBaseMin + tiempoTraficoMin

        // Modelo tarifario: base + distancia + tiempo + recargos
        val base = montos[destino.perimetro] ?: 0
        val pk = 12.0   // precio por kilómetro (configurable, no oficial)
        val pt = 3.0    // precio por minuto (configurable, no oficial)
        val recargoBase = 30.0 // recargo base de arranque (pesos)
        val costoDistancia = distanciaKm * pk
        val costoTiempo = tiempoTotalMin * pt
        val sugerida = (base + recargoBase + costoDistancia + costoTiempo).toInt()

        // Tarifa oficial aplicable (perímetro) si existe
        val oficial: Cotizacion = if (base > 0) {
            Cotizacion.Tabulador(
                pesos = base,
                perimetro = destino.perimetro,
                verificado = destino.verificado,
                distanciaKm = distanciaKm,
                tiempoMin = tiempoTotalMin,
                costoCombustible = 0.0,
                gananciaOperativa = 0.0
            )
        } else Cotizacion.AConvenir

        // Rentabilidad (estimada)
        val rendimientoKmL = 12.0      // km/litro configurable
        val precioCombustible = 24.0   // pesos/litro configurable
        val litros = distanciaKm / rendimientoKmL
        val costoCombustible = litros * precioCombustible
        val desgastePorKm = 2.0        // pesos/km desgaste estimado
        val costoTotalOperativo = costoCombustible + (distanciaKm * desgastePorKm)
        val gananciaOperativa = sugerida.toDouble() - costoTotalOperativo
        val costoPorKm = if (distanciaKm > 0) costoTotalOperativo / distanciaKm else 0.0
        val ingresoPorHora = if (tiempoTotalMin > 0) (gananciaOperativa / tiempoTotalMin) * 60 else 0.0
        val rentable = gananciaOperativa > 0

        // Rutas alternativas (estimadas con multiplicadores)
        val rutasAlternativas = listOf(
            RutaAlternativa("Más rápida", distanciaKm, tiempoTotalMin, costoTotalOperativo * 1.05),
            RutaAlternativa("Más corta", distanciaKm * 0.9, (tiempoTotalMin * 1.1).toInt(), costoTotalOperativo * 0.95),
            RutaAlternativa("Más económica", distanciaKm * 0.85, (tiempoTotalMin * 1.25).toInt(), costoTotalOperativo * 0.8)
        )

        return CotizacionDetallada(
            oficial = oficial,
            sugerida = sugerida,
            distanciaKm = distanciaKm,
            tiempoEstimadoMin = tiempoBaseMin,
            tiempoTraficoMin = tiempoTraficoMin,
            tiempoTotalMin = tiempoTotalMin,
            costoCombustible = costoCombustible,
            costoPorKm = costoPorKm,
            ingresoPorHora = ingresoPorHora,
            gananciaOperativa = gananciaOperativa,
            rentable = rentable,
            rutasAlternativas = rutasAlternativas
        )
    }

    companion object {
        fun leer(texto: String): Tarifario {
            val filas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { it.split(";") }
            val version = requireNotNull(filas.singleOrNull { it[0] == "V" }) { "Falta una única línea V" }
            val montos = filas.filter { it[0] == "P" }.associate { it[1].toInt() to it[2].toInt() }
            require(montos.values.all { it > 0 }) { "Los montos deben ser positivos" }
            val destinos = filas.filter { it[0] == "D" }.map {
                val loc = if (it.size >= 6) Ubicacion(it[4].toDouble(), it[5].toDouble()) else null
                Destino(it[1], it[2].toInt(), it[3] == "si", loc)
            }
            require(destinos.all { it.perimetro in montos }) { "Hay destinos con un perímetro sin monto" }
            return Tarifario(LocalDate.parse(version[1]), version[2], montos, destinos)
        }
    }

    /** Distancia en km entre dos coordenadas (fórmula de Haversine). */
    private fun haversine(a: Ubicacion, b: Ubicacion): Double {
        val r = 6371.0 // radio terrestre km
        val dLat = (b.lat - a.lat) * PI / 180
        val dLon = (b.lon - a.lon) * PI / 180
        val lat1 = a.lat * PI / 180
        val lat2 = b.lat * PI / 180
        val h = sin(dLat / 2) * sin(dLat / 2) +
                cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(h), sqrt(1 - h))
    }
}

private fun normalizar(s: String) =
    Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
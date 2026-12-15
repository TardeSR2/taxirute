package mx.taxiruta.tarifa

import java.text.Normalizer
import java.time.LocalDate

data class Destino(val nombre: String, val perimetro: Int, val verificado: Boolean)

sealed interface Cotizacion {
    /** Monto del tabulador. Si [verificado] es false, falta confirmar que el destino esté en ese perímetro. */
    data class Tabulador(val pesos: Int, val perimetro: Int, val verificado: Boolean) : Cotizacion
    /** Sin tarifa aplicable: el precio se acuerda antes del viaje. */
    data object AConvenir : Cotizacion
}

class Tarifario(val vigenteDesde: LocalDate, val fuente: String, private val montos: Map<Int, Int>, val destinos: List<Destino>) {

    fun buscar(texto: String): List<Destino> {
        val q = normalizar(texto)
        return if (q.isEmpty()) emptyList() else destinos.filter { q in normalizar(it.nombre) }
    }

    fun cotizar(destino: Destino?, fecha: LocalDate): Cotizacion {
        if (destino == null || fecha < vigenteDesde) return Cotizacion.AConvenir
        val pesos = montos[destino.perimetro] ?: return Cotizacion.AConvenir
        return Cotizacion.Tabulador(pesos, destino.perimetro, destino.verificado)
    }

    companion object {
        fun leer(texto: String): Tarifario {
            val filas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { it.split(";") }
            val version = requireNotNull(filas.singleOrNull { it[0] == "V" }) { "Falta una única línea V" }
            val montos = filas.filter { it[0] == "P" }.associate { it[1].toInt() to it[2].toInt() }
            require(montos.values.all { it > 0 }) { "Los montos deben ser positivos" }
            val destinos = filas.filter { it[0] == "D" }.map { Destino(it[1], it[2].toInt(), it[3] == "si") }
            require(destinos.all { it.perimetro in montos }) { "Hay destinos con un perímetro sin monto" }
            return Tarifario(LocalDate.parse(version[1]), version[2], montos, destinos)
        }
    }
}

/** Pesos cobrados por encima del tabulador; 0 si no excede o no hay tarifa aplicable. */
fun excedente(cotizacion: Cotizacion, cobrado: Int): Int =
    if (cotizacion is Cotizacion.Tabulador) maxOf(0, cobrado - cotizacion.pesos) else 0

private fun normalizar(s: String) =
    Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

package mx.taxiruta

import org.osmdroid.util.GeoPoint

/** Estados del taxista (flujo tipo Uber). */
enum class EstadoConductor {
    DISPONIBLE,   // esperando solicitud
    ACEPTADO,     // pasajero solicitado, camino a recogerlo
    EN_CURSO,     // pasajero a bordo, camino al destino
    FINALIZADO    // viaje terminado
}

/** Datos de un viaje activo. */
data class Viaje(
    val pasajero: String = "Pasajero",
    val origen: GeoPoint? = null,       // donde está el pasajero
    val destino: GeoPoint? = null,      // a dónde va
    val tarifaEstimada: Int = 0,        // pesos
    val distanciaKm: Double = 0.0,
    val tiempoMin: Int = 0
)

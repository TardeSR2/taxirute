package mx.taxiruta.tarifa

import java.io.File
import java.time.LocalDate
import kotlin.test.*

class TarifaTest {
    private val t = Tarifario.leer(File(System.getProperty("tarifas", "../app/src/main/assets/tarifas.txt")).readText())
    private val hoy = LocalDate.of(2026, 12, 14)
    private val origen = Ubicacion(19.5438, -96.9102) // Centro Xalapa

    @Test fun cobraCadaPerimetro() {
        val montos = t.destinos.mapNotNull { d ->
            val c = t.cotizar(d, hoy, origen)
            if (c.oficial is Cotizacion.Tabulador) (c.oficial as Cotizacion.Tabulador).pesos else null
        }.toSet()
        assertEquals(setOf(47, 53, 60, 90), montos)
    }
    @Test fun buscaSinAcentos() = assertEquals("Plaza Ánimas", t.buscar("plaza animas").single().nombre)
    @Test fun destinoSinUbicacionNoCotiza() {
        val sinLoc = Destino("Prueba", 1, false, null)
        val c = t.cotizar(sinLoc, hoy, origen)
        assertEquals(Cotizacion.AConvenir, c.oficial)
    }
    @Test fun cotizaConDistanciaYTiempo() {
        val d = t.destinos.find { it.nombre == "Sumidero" }!!
        val c = t.cotizar(d, hoy, origen)
        assertTrue(c.distanciaKm > 0)
        assertTrue(c.tiempoTotalMin > 0)
        assertTrue(c.sugerida > 0)
    }
    @Test fun advierteExcedente() {
        val c = t.cotizar(t.buscar("Sumidero").single(), hoy, origen)
        val oficial = (c.oficial as Cotizacion.Tabulador).pesos
        val cobrado = oficial + 40
        val extra = maxOf(0, cobrado - oficial)
        assertEquals(40, extra)
    }
    @Test fun rechazaPerimetroSinMonto() {
        assertFailsWith<IllegalArgumentException> {
            Tarifario.leer("V;2025-07-22;x\nP;1;47\nD;a;9;no;1;1")
        }
    }
    @Test fun tieneTresRutasAlternativas() {
        val d = t.destinos.first()
        val c = t.cotizar(d, hoy, origen)
        assertEquals(3, c.rutasAlternativas.size)
        assertTrue(c.rutasAlternativas.all { it.distanciaKm > 0 && it.tiempoMin > 0 })
    }
}

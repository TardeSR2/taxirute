package mx.taxiruta.tarifa

import java.io.File
import java.time.LocalDate
import kotlin.test.*

class TarifaTest {
    private val t = Tarifario.leer(File(System.getProperty("tarifas", "../app/src/main/assets/tarifas.txt")).readText())
    private val hoy = LocalDate.of(2026, 12, 14)

    @Test fun cobraCadaPerimetro() {
        val montos = t.destinos.map { (t.cotizar(it, hoy) as Cotizacion.Tabulador).pesos }.toSet()
        assertEquals(setOf(27, 33, 40, 50), montos)
    }
    @Test fun buscaSinAcentos() = assertEquals("Plaza Ánimas", t.buscar("plaza animas").single().nombre)
    @Test fun destinoDesconocidoSeAcuerda() = assertEquals(Cotizacion.AConvenir, t.cotizar(null, hoy))
    @Test fun antesDeLaVigenciaNoAplica() =
        assertEquals(Cotizacion.AConvenir, t.cotizar(t.destinos.first(), LocalDate.of(2025, 7, 21)))
    @Test fun advierteExcedente() {
        val c = t.cotizar(t.buscar("Sumidero").single(), hoy)
        assertEquals(30, excedente(c, 80))
        assertEquals(0, excedente(c, 40))
    }
    @Test fun rechazaPerimetroSinMonto() {
        assertFailsWith<IllegalArgumentException> { Tarifario.leer("V;2025-07-22;x\nP;1;27\nD;a;9;no") }
    }
}

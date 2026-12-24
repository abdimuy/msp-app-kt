package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.model.TonoDeGarantia
import com.google.gson.Gson
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La banda de garantía (`garantia_abierta` y `garantias_por_vincular`) del DTO
 * al dominio, con el mismo Gson de producción.
 *
 * Gson no respeta los defaults de Kotlin: cada campo ausente llega `null` y no
 * puede tumbar la lectura ni inventar un paso.
 */
class BandaDeGarantiaDtoTest {

    private fun leer(json: String) =
        Gson().fromJson(json, VentasDelClienteDto::class.java).aDominio(24037)

    @Test
    fun `la banda del contrato llega tal cual al dominio`() {
        val cliente = leer(
            """
            {"ventas": [{"venta_id": 109874, "folio": "S00109874",
              "garantia_abierta": {"id": "8d0c", "folio": "GA-002781", "estado": "en_oficina",
                "paso": 3, "pasos_total": 5, "etiqueta": "En la oficina",
                "desde": "2026-12-19T16:00:00Z", "dias_en_fase": 4, "detenido": false,
                "tono": "en_curso", "te_toca": ""}}],
             "garantias_por_vincular": [{"id": "3f1e", "folio": "GA-002790",
                "estado": "por_recolectar", "paso": 1, "pasos_total": 5, "etiqueta": "Abierto",
                "desde": "2026-12-22T17:40:00Z", "dias_en_fase": 0, "detenido": true,
                "tono": "atencion", "te_toca": "Te toca recolectarlo"}]}
            """
        )

        val banda = checkNotNull(cliente.ventas.single().garantiaAbierta?.banda)
        assertEquals("en_oficina", banda.estado)
        assertEquals(3, banda.paso)
        assertEquals(5, banda.pasosTotal)
        assertEquals("En la oficina", banda.etiqueta)
        assertEquals(Instant.parse("2026-12-19T16:00:00Z"), banda.desde)
        assertEquals(4, banda.diasEnFase)
        assertFalse(banda.detenido)
        assertEquals(TonoDeGarantia.EN_CURSO, banda.tono)
        assertEquals("", banda.teToca)

        val porVincular = cliente.porVincular.single()
        assertEquals("3f1e", porVincular.id)
        assertEquals("GA-002790", porVincular.folio)
        assertEquals(TonoDeGarantia.ATENCION, porVincular.banda?.tono)
        assertTrue(porVincular.banda?.detenido == true)
        assertEquals("Te toca recolectarlo", porVincular.banda?.teToca)
    }

    @Test
    fun `un servidor anterior sin banda deja la garantia abierta y la banda en null`() {
        val cliente = leer(
            """{"ventas": [{"venta_id": 1, "folio": "S1",
                "garantia_abierta": {"id": "a", "folio": "GA-1"}}]}"""
        )

        val abierta = checkNotNull(cliente.ventas.single().garantiaAbierta)
        assertEquals("a", abierta.id)
        assertNull(abierta.banda)
        // Sin `garantias_por_vincular` en la respuesta: lista vacía, no null.
        assertTrue(cliente.porVincular.isEmpty())
    }

    @Test
    fun `campos null o desconocidos no tumban la lectura ni inventan un paso`() {
        val cliente = leer(
            """{"ventas": [{"venta_id": 1, "folio": "S1",
                "garantia_abierta": {"id": null, "folio": null, "etiqueta": "Recolectado",
                  "paso": null, "pasos_total": null, "desde": "no es fecha", "dias_en_fase": null,
                  "detenido": null, "tono": "violeta", "te_toca": null, "estado": null}}],
               "garantias_por_vincular": null}"""
        )

        val abierta = checkNotNull(cliente.ventas.single().garantiaAbierta)
        assertEquals("", abierta.id)
        val banda = assertNotNullAndGet(abierta.banda)
        assertEquals(0, banda.paso)
        assertEquals(0, banda.pasosTotal)
        assertNull(banda.desde)
        assertEquals(0, banda.diasEnFase)
        assertFalse(banda.detenido)
        assertEquals(TonoDeGarantia.EN_CURSO, banda.tono)
        assertEquals("", banda.teToca)
        assertEquals("", banda.estado)
        assertTrue(cliente.porVincular.isEmpty())
    }

    @Test
    fun `una etiqueta vacia es como no mandar banda`() {
        val cliente = leer(
            """{"ventas": [{"venta_id": 1, "folio": "S1",
                "garantia_abierta": {"id": "a", "etiqueta": "  ", "tono": "lista", "paso": 4}}]}"""
        )

        assertNull(cliente.ventas.single().garantiaAbierta?.banda)
    }

    private fun <T> assertNotNullAndGet(valor: T?): T {
        assertNotNull(valor)
        return checkNotNull(valor)
    }
}

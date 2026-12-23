package com.example.msp_app.feature.garantias.data.http

import com.example.msp_app.feature.garantias.domain.model.AccionesDelServidor
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Un folio "por vincular": `venta_id`, `estado_cuenta` y `vigencia_hasta` vienen
 * en `null` (o ausentes: Gson ignora los defaults de Kotlin) y el DTO no puede
 * tumbar la pantalla. `venta_por_vincular` ausente es `false`.
 */
class VentaPorVincularDtoTest {

    private val gson = Gson()

    private fun detalle(json: String) = gson.fromJson(json, DetalleDeGarantiaDto::class.java)

    @Test
    fun `un folio por vincular trae los campos de venta en null y se traduce`() {
        val dominio = detalle(
            """
            {"garantia":{"id":"g-1","folio":"GA-1","origen":"cliente","cliente_id":24037,
             "cliente_nombre":"JOSE LUIS RAMIREZ","venta_id":null,"estado_cuenta":null,
             "vigencia_hasta":null,"estado":"abierto","description":"no enciende",
             "venta_por_vincular":true,"venta_folio_capturado":"S00118233",
             "acciones_disponibles":[{"accion":"vincular_venta","etiqueta":"Vincular venta"}]},
             "eventos":[]}
            """.trimIndent()
        ).toDomain()

        assertTrue(dominio.ventaPorVincular)
        assertEquals("S00118233", dominio.ventaFolioCapturado)
        assertNull(dominio.ventaId)
        assertNull(dominio.estadoCuenta)
        assertNull(dominio.vigenciaHasta)
        assertTrue(dominio.admite(AccionesDelServidor.VINCULAR_VENTA))
    }

    @Test
    fun `con los campos ausentes el folio no es por vincular`() {
        val dominio = detalle(
            """{"garantia":{"id":"g-1","folio":"GA-1","origen":"cliente","estado":"abierto"}}"""
        ).toDomain()

        assertFalse(dominio.ventaPorVincular)
        assertNull(dominio.ventaFolioCapturado)
        assertNull(dominio.ventaId)
    }

    @Test
    fun `un folio capturado en blanco no cuenta`() {
        val dominio = detalle(
            """{"garantia":{"id":"g-1","folio":"GA-1","venta_por_vincular":true,"venta_folio_capturado":"  "}}"""
        ).toDomain()

        assertTrue(dominio.ventaPorVincular)
        assertNull(dominio.ventaFolioCapturado)
    }

    @Test
    fun `la bandeja y el seguimiento tambien traen el indicador`() {
        val remoto = gson.fromJson(
            """{"id":"g-1","folio":"GA-1","origen":"cliente","estado":"abierto","venta_por_vincular":true}""",
            GarantiaDto::class.java
        ).toFolioRemoto()
        val sinCampo = gson.fromJson(
            """{"id":"g-2","folio":"GA-2","estado":"abierto"}""",
            GarantiaDto::class.java
        ).toFolioRemoto()

        assertTrue(remoto.ventaPorVincular)
        assertNull(remoto.ventaId)
        assertFalse(sinCampo.ventaPorVincular)
    }
}

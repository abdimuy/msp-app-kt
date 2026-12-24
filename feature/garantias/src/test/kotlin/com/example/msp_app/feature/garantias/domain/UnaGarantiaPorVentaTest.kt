package com.example.msp_app.feature.garantias.domain

import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.ui.ContratoDeVentasDelCliente
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import java.time.Duration
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnaGarantiaPorVentaTest {

    private val ahora = GarantiasFixtures.AHORA
    private val base = ContratoDeVentasDelCliente.cliente().ventas.first()
    private val liquidada = base.copy(garantiaAbierta = null)
    private val conGarantia = base.copy(garantiaAbierta = GarantiaAbierta("srv", "GA-1"))

    private fun local(folioId: String?) = GarantiasFixtures.folio(id = "l", folioId = folioId)
        .copy(abiertoEn = ahora, actualizadoEn = ahora)

    @Test
    fun `un folio por enviar siempre bloquea`() {
        assertTrue(UnaGarantiaPorVenta.bloquea(local(null), liquidada, ahora.plusSeconds(60)))
    }

    @Test
    fun `confirmado y el servidor ya no la ve abierta en una lectura posterior no bloquea`() {
        assertFalse(UnaGarantiaPorVenta.bloquea(local("srv"), liquidada, ahora.plusSeconds(60)))
    }

    @Test
    fun `sin lectura del servidor manda lo local y bloquea`() {
        assertTrue(UnaGarantiaPorVenta.bloquea(local("srv"), null, null))
        assertTrue(UnaGarantiaPorVenta.bloquea(local("srv"), liquidada, null))
    }

    @Test
    fun `una lectura anterior al folio no lo da por cerrado`() {
        assertTrue(
            UnaGarantiaPorVenta.bloquea(local("srv"), liquidada, ahora.minus(Duration.ofMinutes(5)))
        )
    }

    @Test
    fun `si el servidor la ve abierta bloquea`() {
        assertTrue(UnaGarantiaPorVenta.bloquea(local("srv"), conGarantia, ahora.plusSeconds(60)))
    }
}

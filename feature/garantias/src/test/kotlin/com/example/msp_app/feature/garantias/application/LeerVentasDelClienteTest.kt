package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.ui.ContratoDeVentasDelCliente
import com.example.msp_app.feature.garantias.ui.RespuestaDeVentas
import com.example.msp_app.feature.garantias.ui.VentasDelClienteFalsas
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La lectura de las ventas del cliente traduce cada fallo a algo que la
 * pantalla sepa decir, y nunca la tumba.
 *
 * ## Qué protege
 *
 * Sin señal, sin permiso (`garantias:crear` + `clientes:leer`) y cliente no
 * encontrado (422 `warranty_client_not_found`) son tres avisos distintos. Una
 * respuesta ilegible es "otro". La cancelación sí se propaga: tragarla dejaría
 * una corrutina viva después de salir de la pantalla.
 */
class LeerVentasDelClienteTest {

    @Test
    fun `una respuesta del servidor llega tal cual`() = runTest {
        val leer = LeerVentasDelCliente(
            VentasDelClienteFalsas(RespuestaDeVentas.ok(ContratoDeVentasDelCliente.cliente()))
        )

        val leidas = leer.ejecutar(24037)

        assertEquals(VentasLeidas.Listas(ContratoDeVentasDelCliente.cliente()), leidas)
    }

    @Test
    fun `sin senal es sin senal`() = runTest {
        assertEquals(fallo(IOException("timeout")), VentasLeidas.Fallo(FalloDeVentas.SIN_SENAL))
    }

    @Test
    fun `401 y 403 son sin permiso`() = runTest {
        assertEquals(fallo(FalloDelServidor(401)), VentasLeidas.Fallo(FalloDeVentas.SIN_PERMISO))
        assertEquals(fallo(FalloDelServidor(403)), VentasLeidas.Fallo(FalloDeVentas.SIN_PERMISO))
    }

    @Test
    fun `422 es cliente no encontrado`() = runTest {
        assertEquals(
            fallo(FalloDelServidor(422)),
            VentasLeidas.Fallo(FalloDeVentas.CLIENTE_NO_ENCONTRADO)
        )
    }

    @Test
    fun `un 500 o una respuesta ilegible es otro`() = runTest {
        assertEquals(fallo(FalloDelServidor(500)), VentasLeidas.Fallo(FalloDeVentas.OTRO))
        assertEquals(
            fallo(IllegalStateException("json ilegible")),
            VentasLeidas.Fallo(FalloDeVentas.OTRO)
        )
    }

    @Test
    fun `la cancelacion se propaga`() = runTest {
        val resultado = runCatching { fallo(CancellationException("salió")) }
        assertTrue(resultado.exceptionOrNull() is CancellationException)
    }

    private suspend fun fallo(error: Throwable): VentasLeidas =
        LeerVentasDelCliente(VentasDelClienteFalsas(RespuestaDeVentas.falla(error))).ejecutar(1)
}

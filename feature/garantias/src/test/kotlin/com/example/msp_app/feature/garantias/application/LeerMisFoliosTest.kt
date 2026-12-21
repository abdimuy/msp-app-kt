package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.ui.ColaFalsa
import com.example.msp_app.feature.garantias.ui.FoliosFalsos
import com.example.msp_app.feature.garantias.ui.FotosFalsas
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import com.example.msp_app.feature.garantias.ui.RemotasFalsas
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El aviso de "envíos detenidos" de la bandeja.
 *
 * Sólo el teléfono sabe qué envío suyo no llegó. Lo que protege este archivo:
 * que el aviso se apague cuando el rechazo se descarta (no se queda prendido
 * por un error viejo escrito en la fila del folio) y que `seguimiento.detenido`
 * del servidor —días en la etapa— no se cuele como si fuera un envío fallido.
 */
class LeerMisFoliosTest {

    private suspend fun leer(
        folio: FolioSeguido,
        comandos: List<ComandoDeGarantia>
    ): FolioEnBandeja = LeerMisFolios(
        folios = FoliosFalsos(mutableListOf(folio)),
        cola = ColaFalsa(comandos.toMutableList()),
        fotos = FotosFalsas(),
        remotas = RemotasFalsas(sinSenal = true)
    ).ejecutar().single()

    @Test
    fun `un rechazo en la cola enciende el aviso con el mensaje del servidor`() = runTest {
        val enBandeja = leer(
            GarantiasFixtures.folio(
                folioId = "folio-servidor-1",
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            ),
            listOf(
                GarantiasFixtures.comando(
                    id = 1,
                    estado = EstadoDeComando.RECHAZADO,
                    ultimoError = "el folio todavía no está listo para entregar"
                )
            )
        )

        assertEquals("el folio todavía no está listo para entregar", enBandeja.ultimoError)
        assertTrue(enBandeja.tieneProblema)
    }

    @Test
    fun `un error viejo en un folio que ya no esta rechazado no enciende el aviso`() = runTest {
        val enBandeja = leer(
            GarantiasFixtures.folio(
                folioId = "folio-servidor-1",
                estadoLocal = EstadoLocalDeFolio.ABIERTO,
                ultimoError = "Origen inválido"
            ),
            listOf(GarantiasFixtures.comando(id = 1, estado = EstadoDeComando.ENVIADO))
        )

        assertNull(enBandeja.ultimoError)
        assertFalse(enBandeja.tieneProblema)
    }

    @Test
    fun `un folio rechazado conserva su motivo mientras siga rechazado`() = runTest {
        val enBandeja = leer(
            GarantiasFixtures.folio(
                estadoLocal = EstadoLocalDeFolio.RECHAZADO,
                ultimoError = "Origen inválido"
            ),
            emptyList()
        )

        assertEquals("Origen inválido", enBandeja.ultimoError)
        assertTrue(enBandeja.tieneProblema)
    }

    @Test
    fun `seguimiento detenido del servidor no cuenta como envio con problema`() {
        val enBandeja = FolioEnBandeja(
            folio = GarantiasFixtures.folio(
                folioId = "folio-servidor-1",
                estadoLocal = EstadoLocalDeFolio.ABIERTO
            ),
            comandosPendientes = 0,
            fotosPendientes = 0,
            ultimoError = null,
            detenidoRemoto = true
        )

        assertFalse(enBandeja.tieneProblema)
    }
}

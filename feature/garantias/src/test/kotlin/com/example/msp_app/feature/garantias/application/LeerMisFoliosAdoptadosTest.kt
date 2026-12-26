package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.model.CodigoEtiqueta
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.SeguimientoDeGarantia
import com.example.msp_app.feature.garantias.ui.ColaFalsa
import com.example.msp_app.feature.garantias.ui.FoliosFalsos
import com.example.msp_app.feature.garantias.ui.FotosFalsas
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import com.example.msp_app.feature.garantias.ui.RemotasFalsas
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Una garantía que abrió la oficina y el teléfono adoptó para recolectarla no
 * viene en `?mios=true`: la bandeja la completa con su detalle.
 */
class LeerMisFoliosAdoptadosTest {

    private val adoptado = GarantiasFixtures.folio(
        id = "folio-servidor-9",
        folioId = "folio-servidor-9",
        estadoLocal = EstadoLocalDeFolio.ABIERTO
    )

    private fun leer(remotas: RemotasFalsas) = LeerMisFolios(
        folios = FoliosFalsos(mutableListOf(adoptado)),
        cola = ColaFalsa(mutableListOf()),
        fotos = FotosFalsas(),
        remotas = remotas
    )

    @Test
    fun `una garantia adoptada muestra su numero y no su id interno`() = runTest {
        val remotas = RemotasFalsas(detalle = GarantiasFixtures.detalle(id = "folio-servidor-9"))

        val fila = leer(remotas).ejecutar().single()

        assertEquals("G-0001", fila.folioLegible)
        assertEquals("abierto", fila.estadoRemoto)
    }

    @Test
    fun `una garantia adoptada que la oficina ya cerro sale de la bandeja`() = runTest {
        val cerrada = GarantiasFixtures.detalle(id = "folio-servidor-9", estado = "cerrado").copy(
            seguimiento = SeguimientoDeGarantia(grupoApp = CodigoEtiqueta("terminado", "Terminada"))
        )

        val filas = leer(RemotasFalsas(detalle = cerrada)).ejecutar()

        assertTrue(filas.isEmpty())
    }
}

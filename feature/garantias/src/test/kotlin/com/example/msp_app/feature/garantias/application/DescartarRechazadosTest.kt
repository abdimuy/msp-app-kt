package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.port.ArchivosDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.DescarteDeFolio
import com.example.msp_app.feature.garantias.ui.ReintentoFalso
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * "Descartar" saca de la cola lo que el servidor rechazó y **después** borra
 * los archivos de sus fotos: al revés, un corte dejaría filas apuntando a
 * archivos que ya no existen.
 */
class DescartarRechazadosTest {

    @Test
    fun `descarta el folio y despues borra los archivos de sus fotos`() = runTest {
        val bitacora = mutableListOf<String>()
        val archivos = object : ArchivosDeGarantiaPort {
            override suspend fun leer(ruta: String): ByteArray? = null
            override suspend fun borrar(ruta: String) {
                bitacora += "borrar:$ruta"
            }
        }
        val caso = DescartarRechazados(
            reintento = ReintentoFalso(
                bitacora,
                DescarteDeFolio(2, listOf("fotos/a.jpg", "fotos/b.jpg"), folioEliminado = false)
            ),
            archivos = archivos
        )

        val descarte = caso.ejecutar("folio-local-1")

        assertEquals(2, descarte.comandos)
        assertEquals(
            listOf("descartar:folio-local-1", "borrar:fotos/a.jpg", "borrar:fotos/b.jpg"),
            bitacora
        )
    }
}

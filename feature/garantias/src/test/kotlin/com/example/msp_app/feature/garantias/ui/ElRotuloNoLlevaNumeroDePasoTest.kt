package com.example.msp_app.feature.garantias.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/** Los pasos cambian según el modo de la captura: un rótulo con "4 ·" sobra o miente. */
class ElRotuloNoLlevaNumeroDePasoTest {

    @Test
    fun `ningun rotulo de seccion lleva numero de paso`() {
        val rotulos = listOf(
            TextosDeGarantias.SECCION_CLIENTE,
            TextosDeGarantias.SECCION_VENTA,
            TextosDeGarantias.SECCION_ARTICULOS_FALLA,
            TextosDeGarantias.SECCION_QUE_PASO,
            TextosDeGarantias.ARTICULO_DE_PISO,
            TextosDeGarantias.ARTICULO_CON_FALLA
        )
        rotulos.forEach {
            assertTrue(
                "lleva número de paso: $it",
                !Regex("^\\d\\s*·").containsMatchIn(it)
            )
        }
    }
}

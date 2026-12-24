package com.example.msp_app.feature.garantias.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Una tarjeta de la línea de tiempo siempre dice qué pasó, venga o no la etiqueta del servidor. */
class LaLineaDeTiempoNuncaQuedaVaciaTest {

    @Test
    fun `la etiqueta del servidor manda`() {
        assertEquals(
            "Recolectado",
            TextosDeGarantias.tituloDelEvento("Recolectado", "etapa_avanzada")
        )
    }

    @Test
    fun `sin etiqueta se usa el texto local del tipo`() {
        assertEquals(
            "Entregada al cliente",
            TextosDeGarantias.tituloDelEvento(null, "folio_entregado")
        )
        assertEquals(
            "Garantía registrada",
            TextosDeGarantias.tituloDelEvento("  ", "folio_abierto")
        )
    }

    @Test
    fun `un tipo desconocido o vacio tampoco deja la tarjeta sin titulo`() {
        assertEquals("Tipo nuevo", TextosDeGarantias.tituloDelEvento(null, "tipo_nuevo"))
        assertEquals("Movimiento de la garantía", TextosDeGarantias.tituloDelEvento(null, ""))
    }

    @Test
    fun `las etapas del servidor salen en espanol`() {
        assertEquals("Listo para entregar", TextosDeGarantias.etapa("listo_entrega"))
        assertEquals("Etapa nueva", TextosDeGarantias.etapa("etapa_nueva"))
    }
}

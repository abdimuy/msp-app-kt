package com.example.msp_app.feature.garantias.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Los argumentos de la entrada desde `:app` deciden dónde arranca la captura.
 * Un id ausente llega como `-1` (default de `IntType`): no cuenta como venta.
 */
class GarantiasV2RutasTest {

    @Test
    fun `sin argumentos arranca en la bandeja`() {
        assertEquals(EntradaDeGarantias.Bandeja, entradaDe(-1, -1, null))
    }

    @Test
    fun `con cliente y venta arranca en abrir folio`() {
        assertEquals(
            EntradaDeGarantias.AbrirDesdeVenta(24037, 118233),
            entradaDe(24037, 118233, null)
        )
        assertEquals(EntradaDeGarantias.Bandeja, entradaDe(24037, -1, null))
    }

    @Test
    fun `con folio arranca en su detalle`() {
        assertEquals(EntradaDeGarantias.VerFolio("f-1"), entradaDe(-1, -1, "f-1"))
    }

    @Test
    fun `abrir desde venta usa los nombres de argumento registrados`() {
        assertEquals(
            "garantias-v2/abrir?clienteId=24037&ventaId=118233",
            GarantiasV2Rutas.abrirDesdeVenta(24037, 118233)
        )
        assertEquals(
            "garantias-v2/abrir?clienteId={clienteId}&ventaId={ventaId}",
            GarantiasV2Rutas.ABRIR_CON_VENTA
        )
    }
}

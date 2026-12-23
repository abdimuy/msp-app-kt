package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.core.testing.RobolectricTestBase
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Los argumentos de la entrada desde `:app` deciden dónde arranca la captura.
 * Un id ausente llega como `-1` (default de `IntType`): no cuenta como venta.
 */
class GarantiasV2RutasTest : RobolectricTestBase() {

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
            "garantias-v2/abrir?clienteId={clienteId}&ventaId={ventaId}&ventaFolio={ventaFolio}" +
                "&clienteNombre={clienteNombre}&ventaFecha={ventaFecha}&sinVenta={sinVenta}",
            GarantiasV2Rutas.ABRIR_CON_VENTA
        )
    }

    @Test
    fun `desde la venta del telefono la entrada lleva cliente y folio codificado`() {
        assertEquals(
            "garantias-v2/entrada?clienteId=24037&ventaFolio=S00118233",
            GarantiasV2Rutas.entradaAbrirDesdeVentaLocal(24037, "S00118233")
        )
        // Un folio con caracteres de ruta no rompe la dirección.
        assertEquals(
            "garantias-v2/entrada?clienteId=1&ventaFolio=A%2FB%201%26",
            GarantiasV2Rutas.entradaAbrirDesdeVentaLocal(1, "A/B 1&")
        )
    }

    @Test
    fun `con cliente y folio de venta arranca en abrir desde la venta del telefono`() {
        assertEquals(
            EntradaDeGarantias.AbrirDesdeVentaLocal(24037, "S00118233"),
            entradaDe(24037, -1, null, "S00118233")
        )
        assertEquals(EntradaDeGarantias.Bandeja, entradaDe(-1, -1, null, "S00118233"))
        assertEquals(EntradaDeGarantias.Bandeja, entradaDe(24037, -1, null, " "))
        // La venta del servidor gana al folio.
        assertEquals(
            EntradaDeGarantias.AbrirDesdeVenta(24037, 118233),
            entradaDe(24037, 118233, null, "S00118233")
        )
        assertEquals(
            GarantiasV2Rutas.ABRIR_CON_VENTA,
            inicioDe(EntradaDeGarantias.AbrirDesdeVentaLocal(24037, "S1"))
        )
    }

    @Test
    fun `la entrada desde la venta lleva el nombre y la fecha codificados`() {
        assertEquals(
            "garantias-v2/entrada?clienteId=24037&ventaFolio=S00118233" +
                "&clienteNombre=JOS%C3%89%20L.%20RAM%C3%8DREZ&ventaFecha=2026-03-14",
            GarantiasV2Rutas.entradaAbrirDesdeVentaLocal(
                24037,
                "S00118233",
                "JOSÉ L. RAMÍREZ",
                "2026-03-14"
            )
        )
        assertEquals(
            EntradaDeGarantias.AbrirDesdeVentaLocal(24037, "S1", "ANA", "2026-03-14"),
            entradaDe(24037, -1, null, "S1", "ANA", "2026-03-14")
        )
        // Sin nombre ni fecha la ruta es la de antes.
        assertEquals(
            EntradaDeGarantias.AbrirDesdeVentaLocal(24037, "S1", "", null),
            entradaDe(24037, -1, null, "S1", null, " ")
        )
    }

    @Test
    fun `no esta en el telefono arma la entrada sin venta con el cliente y su nombre`() {
        assertEquals(
            "garantias-v2/entrada?clienteId=24037&sinVenta=true&clienteNombre=Jos%C3%A9%20Luis",
            GarantiasV2Rutas.entradaAbrirSinVenta(24037, "José Luis")
        )
        assertEquals(
            EntradaDeGarantias.AbrirSinVentaDeCliente(24037, "José Luis"),
            entradaDe(
                clienteId = 24037,
                ventaId = GarantiasV2Rutas.SIN_ID,
                folioId = null,
                clienteNombre = "José Luis",
                sinVenta = true
            )
        )
        // Sin la bandera, el mismo cliente sin venta no abre captura sin venta.
        assertEquals(
            EntradaDeGarantias.Bandeja,
            entradaDe(clienteId = 24037, ventaId = GarantiasV2Rutas.SIN_ID, folioId = null)
        )
    }
}

package com.example.msp_app.feature.garantias.screenshot

import androidx.compose.runtime.Composable
import com.example.msp_app.core.designsystem.theme.FontSizeLevel
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.domain.model.FolioRemoto
import com.example.msp_app.feature.garantias.domain.model.MotivoNoEntrega
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.ui.FiltroHistorial
import com.example.msp_app.feature.garantias.ui.HistorialGarantiasContenido
import com.example.msp_app.feature.garantias.ui.HistorialGarantiasUiState
import com.example.msp_app.feature.garantias.ui.NoSePudoEntregarContenido
import com.example.msp_app.feature.garantias.ui.NoSePudoEntregarUiState
import java.time.Instant
import org.junit.Test

/**
 * Capturas de "No se pudo entregar" y del historial de folios terminados.
 *
 * Van en su propio archivo para no chocar con las del resto del flujo.
 */
class GarantiasNoEntregaHistorialScreenshotTest : GarantiasScreenshotTest() {

    private val instante = Instant.parse("2026-12-09T17:40:00Z")

    private val motivos = listOf(
        MotivoNoEntrega("no_habia_nadie", "No había nadie"),
        MotivoNoEntrega("no_lo_quiso_recibir", "No lo quiso recibir"),
        MotivoNoEntrega("direccion_no_encontrada", "No encontré la dirección"),
        MotivoNoEntrega("otro", "Otro motivo")
    )

    private val conMotivos = NoSePudoEntregarUiState(
        cargando = false,
        motivos = motivos,
        motivoElegido = "no_habia_nadie",
        nota = "La vecina dice que regresan el lunes"
    )

    @Test
    fun `no entregado con motivos en toda la matriz`() = matrizDe("garantias_no_entregado") {
        noEntregado(conMotivos)
    }

    @Test
    fun `no entregado sin catalogo light normal`() = capture(
        name = "garantias_no_entregado_sin_catalogo_light_1_0"
    ) {
        noEntregado(NoSePudoEntregarUiState(cargando = false))
    }

    @Test
    fun `no entregado con folio rechazado light normal`() = capture(
        name = "garantias_no_entregado_fallo_light_1_0"
    ) {
        noEntregado(conMotivos.copy(fallo = FalloDeCaptura.FOLIO_RECHAZADO))
    }

    @Test
    fun `historial con folios en toda la matriz`() = matrizDe("garantias_historial_folios") {
        historial(
            HistorialGarantiasUiState(
                filtro = FiltroHistorial.ENTREGADOS,
                cargando = false,
                folios = listOf(
                    folio("G-0101", OrigenDeFolio.CLIENTE),
                    folio("G-0098", OrigenDeFolio.PISO)
                )
            )
        )
    }

    @Test
    fun `historial vacio en cerrados light normal`() = capture(
        name = "garantias_historial_vacio_light_1_0"
    ) {
        historial(HistorialGarantiasUiState(filtro = FiltroHistorial.CERRADOS, cargando = false))
    }

    @Test
    fun `historial cargando light normal`() = capture(
        name = "garantias_historial_carga_light_1_0"
    ) {
        historial(HistorialGarantiasUiState(cargando = true))
    }

    @Test
    fun `historial con fallo light normal`() = capture(
        name = "garantias_historial_fallo_light_1_0"
    ) {
        historial(HistorialGarantiasUiState(cargando = false, fallo = true))
    }

    @Composable
    private fun noEntregado(state: NoSePudoEntregarUiState) {
        NoSePudoEntregarContenido(
            subtitulo = "G-0101 · Juan Pérez",
            state = state,
            onMotivo = {},
            onNota = {},
            onRegistrar = {},
            onAtras = {}
        )
    }

    @Composable
    private fun historial(state: HistorialGarantiasUiState) {
        HistorialGarantiasContenido(
            state = state,
            onFiltro = {},
            onFolio = {},
            onRecargar = {},
            onAtras = {}
        )
    }

    private fun folio(folio: String, origen: OrigenDeFolio): FolioRemoto = FolioRemoto(
        id = "id-$folio",
        folio = folio,
        origen = origen,
        estado = "entregado",
        abiertoPor = "Rubén Ortiz Medina",
        creadoEn = instante,
        actualizadoEn = instante
    )

    private fun matrizDe(nombre: String, contenido: @Composable () -> Unit) {
        listOf(false, true).forEach { dark ->
            listOf(
                FontSizeLevel.NORMAL,
                FontSizeLevel.GRANDE,
                FontSizeLevel.MUY_GRANDE
            ).forEach { nivel ->
                capture(
                    name = "${nombre}_${if (dark) "dark" else "light"}_${sufijoDe(nivel)}",
                    dark = dark,
                    nivel = nivel,
                    content = contenido
                )
            }
        }
    }
}

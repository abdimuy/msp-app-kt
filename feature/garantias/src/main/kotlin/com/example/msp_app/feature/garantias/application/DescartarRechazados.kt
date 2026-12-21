package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.port.ArchivosDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.DescarteDeFolio
import com.example.msp_app.feature.garantias.domain.port.ReintentoDeFolioPort
import javax.inject.Inject

/**
 * "Descartar" del detalle del folio: la salida de un envío que el servidor
 * rechazó.
 *
 * Un rechazo de negocio (un 422, un 403, el 409 de clave con otro contenido)
 * no se reintenta: los mismos bytes con la misma clave darían el mismo rechazo
 * para siempre. El cobrador lo ve con el mensaje del servidor y lo descarta;
 * si todavía hace falta, lo vuelve a capturar y sale con otra clave.
 *
 * Los archivos de las fotos se borran **después** de que la transacción sacó
 * sus filas de la cola: al revés, un corte dejaría filas apuntando a archivos
 * que ya no existen.
 */
class DescartarRechazados @Inject constructor(
    private val reintento: ReintentoDeFolioPort,
    private val archivos: ArchivosDeGarantiaPort
) {

    suspend fun ejecutar(folioRef: String): DescarteDeFolio {
        val descarte = reintento.descartar(folioRef)
        descarte.rutasDeFotos.forEach { archivos.borrar(it) }
        return descarte
    }
}

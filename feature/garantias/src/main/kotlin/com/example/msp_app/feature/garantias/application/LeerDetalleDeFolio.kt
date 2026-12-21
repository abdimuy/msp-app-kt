package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.FoliosSeguidosPort
import com.example.msp_app.feature.garantias.domain.port.FotosDeGarantiaPort
import com.example.msp_app.feature.garantias.domain.port.GarantiasRemotasPort
import javax.inject.Inject

/**
 * Lee el folio completo y lo deja listo para pintar, con su línea de tiempo.
 *
 * ## Nunca deja la pantalla en blanco
 *
 * Si el folio todavía no existe en el servidor, si no hay señal o si `abrir`
 * fue rechazado, devuelve igual el folio local con sus contadores de pendientes:
 * el cobrador ve lo que capturó y qué falta, en vez de un error de red. La
 * lectura remota es un adorno del detalle, no su fuente de verdad.
 *
 * ## La referencia local de cada artículo
 *
 * "Recolectar" necesita el `articuloRef` con el que se encoló el artículo,
 * porque el comando `avanzar` se enlaza a esa referencia y no al id del
 * servidor (D4). Se busca en los comandos del folio por el `articuloId` que la
 * cola ya resolvió; un artículo que este teléfono no encoló no se puede
 * recolectar desde acá.
 */
class LeerDetalleDeFolio @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val fotos: FotosDeGarantiaPort,
    private val remotas: GarantiasRemotasPort
) {

    // La lectura es un adorno y la pantalla ya tiene la verdad local, así que
    // casi cualquier fallo se pinta como "sin señal". La excepción es un 401/403
    // del servidor: eso no es falta de red, es "sin permiso". Atrapar sólo
    // `IOException` dejaría caer un 404 o un cuerpo raro y cerraría la pantalla.
    @Suppress("TooGenericExceptionCaught")
    suspend fun ejecutar(folioRef: String): DetalleDelFolio {
        val folio = folios.porId(folioRef) ?: folios.porFolioId(folioRef)
            ?: return leerSoloRemoto(folioRef)
        val comandos = cola.delFolio(folio.id)
        val pendientes = comandos.count { it.estado == EstadoDeComando.PENDIENTE }
        val entregaPendiente = comandos.any {
            it.operacion == OperacionDeGarantia.ENTREGAR && it.estado == EstadoDeComando.PENDIENTE
        }
        val fotosPendientes = fotos.pendientes().count { it.folioRef == folio.id }
        val detenidos = comandos
            .filter { it.estado == EstadoDeComando.DETENIDO }
            .map { ComandoDetenido(it.operacion, it.ultimoError ?: MOTIVO_DETENIDO) }
        val rechazados = comandos
            .filter { it.estado == EstadoDeComando.RECHAZADO }
            .map { ComandoDetenido(it.operacion, it.ultimoError ?: MOTIVO_RECHAZADO) }

        if (folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO) {
            return DetalleDelFolio(
                folio = folio,
                estado = EstadoDeLaLectura.RECHAZADO,
                comandosPendientes = pendientes,
                fotosPendientes = fotosPendientes,
                motivo = motivoDelRechazo(folio, comandos),
                detenidos = detenidos,
                rechazados = rechazados
            )
        }

        val folioId = folio.folioId ?: return DetalleDelFolio(
            folio = folio,
            estado = EstadoDeLaLectura.PENDIENTE_ENVIO,
            comandosPendientes = pendientes,
            fotosPendientes = fotosPendientes,
            detenidos = detenidos,
            rechazados = rechazados
        )

        return leerDelServidor(
            folio = folio,
            folioId = folioId,
            comandos = comandos,
            pendientes = pendientes,
            fotosPendientes = fotosPendientes,
            detenidos = detenidos,
            rechazados = rechazados,
            entregaPendiente = entregaPendiente
        )
    }

    @Suppress("TooGenericExceptionCaught", "LongParameterList") // ver el comentario de `ejecutar`.
    private suspend fun leerDelServidor(
        folio: FolioSeguido,
        folioId: String,
        comandos: List<ComandoDeGarantia>,
        pendientes: Int,
        fotosPendientes: Int,
        detenidos: List<ComandoDetenido>,
        rechazados: List<ComandoDetenido>,
        entregaPendiente: Boolean
    ): DetalleDelFolio = try {
        val detalle = remotas.detalle(folioId)
        DetalleDelFolio(
            folio = folio,
            estado = EstadoDeLaLectura.DISPONIBLE,
            comandosPendientes = pendientes,
            fotosPendientes = fotosPendientes,
            detalle = detalle,
            articulos = detalle.articulos.map { articulo ->
                ArticuloDelFolio(
                    remoto = articulo,
                    articuloRef = comandos.firstOrNull { it.articuloId == articulo.id }
                        ?.articuloRef
                )
            },
            eventos = detalle.eventos,
            detenidos = detenidos,
            rechazados = rechazados,
            entregaPendiente = entregaPendiente
        )
    } catch (fallo: FalloDelServidor) {
        DetalleDelFolio(
            folio = folio,
            estado = if (fallo.sinPermiso) {
                EstadoDeLaLectura.SIN_PERMISO
            } else {
                EstadoDeLaLectura.SIN_SENAL
            },
            comandosPendientes = pendientes,
            fotosPendientes = fotosPendientes,
            motivo = if (fallo.sinPermiso) null else folio.ultimoError,
            detenidos = detenidos,
            rechazados = rechazados
        )
    } catch (_: Exception) {
        DetalleDelFolio(
            folio = folio,
            estado = EstadoDeLaLectura.SIN_SENAL,
            comandosPendientes = pendientes,
            fotosPendientes = fotosPendientes,
            motivo = folio.ultimoError,
            detenidos = detenidos,
            rechazados = rechazados
        )
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun leerSoloRemoto(folioId: String): DetalleDelFolio = try {
        val detalle = remotas.detalle(folioId)
        val folio = FolioSeguido(
            id = detalle.id,
            folioId = detalle.id,
            origen = detalle.origen,
            clienteId = detalle.clienteId,
            ventaId = detalle.ventaId,
            estadoLocal = EstadoLocalDeFolio.ABIERTO,
            abiertoEn = detalle.creadoEn,
            actualizadoEn = detalle.actualizadoEn
        )
        DetalleDelFolio(
            folio = folio,
            estado = EstadoDeLaLectura.DISPONIBLE,
            detalle = detalle,
            articulos = detalle.articulos.map { ArticuloDelFolio(remoto = it, articuloRef = null) },
            eventos = detalle.eventos,
            soloRemoto = true
        )
    } catch (fallo: FalloDelServidor) {
        if (fallo.sinPermiso) {
            DetalleDelFolio(folio = null, estado = EstadoDeLaLectura.SIN_PERMISO)
        } else {
            DetalleDelFolio.noEncontrado()
        }
    } catch (_: Exception) {
        DetalleDelFolio.noEncontrado()
    }

    private fun motivoDelRechazo(folio: FolioSeguido, comandos: List<ComandoDeGarantia>): String? =
        folio.ultimoError
            ?: comandos.firstOrNull { it.estado == EstadoDeComando.RECHAZADO }?.ultimoError

    private companion object {
        const val MOTIVO_DETENIDO = "Detenido"
        const val MOTIVO_RECHAZADO = "Envío rechazado"
    }
}

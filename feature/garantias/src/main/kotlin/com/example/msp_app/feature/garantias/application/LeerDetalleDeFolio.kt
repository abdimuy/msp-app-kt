package com.example.msp_app.feature.garantias.application

import com.example.msp_app.feature.garantias.domain.FalloDelServidor
import com.example.msp_app.feature.garantias.domain.RecoleccionRecienAbierta
import com.example.msp_app.feature.garantias.domain.SalidaDeComandos
import com.example.msp_app.feature.garantias.domain.model.ArticuloDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.port.ColaDeComandosPort
import com.example.msp_app.feature.garantias.domain.port.CuerposDeComandoPort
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
 *
 * ## Los artículos que el servidor todavía no conoce
 *
 * Un folio recién abierto sin señal no tiene detalle remoto, pero el cobrador
 * sí capturó sus artículos: se pintan desde los `agregar_articulo` que siguen
 * en la cola ([ArticuloDelFolio.soloEnElTelefono]). Su única acción posible es
 * la que decide [RecoleccionRecienAbierta]; ninguna otra se arma localmente.
 */
class LeerDetalleDeFolio @Inject constructor(
    private val folios: FoliosSeguidosPort,
    private val cola: ColaDeComandosPort,
    private val fotos: FotosDeGarantiaPort,
    private val remotas: GarantiasRemotasPort,
    private val cuerpos: CuerposDeComandoPort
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
        val fotosPendientes = fotos.pendientes().count { it.folioRef == folio.id }
        val detenidos = SalidaDeComandos.reintentables(comandos)
            .map { ComandoDetenido(it.operacion, it.ultimoError ?: MOTIVO_DETENIDO) }
        val rechazados = SalidaDeComandos.descartables(comandos)
            .sortedBy { if (it.estado == EstadoDeComando.RECHAZADO) 0 else 1 }
            .map { ComandoDetenido(it.operacion, it.ultimoError ?: MOTIVO_RECHAZADO) }
        val entregaEnCola = comandos.any {
            it.operacion == OperacionDeGarantia.ENTREGAR && it.estado in ESTADOS_EN_COLA
        }

        if (folio.estadoLocal == EstadoLocalDeFolio.RECHAZADO) {
            return DetalleDelFolio(
                folio = folio,
                estado = EstadoDeLaLectura.RECHAZADO,
                comandosPendientes = pendientes,
                fotosPendientes = fotosPendientes,
                motivo = motivoDelRechazo(folio, comandos),
                articulos = articulosSinEnviar(folio, comandos, estadoRemoto = null),
                detenidos = detenidos,
                rechazados = rechazados,
                entregaEnCola = entregaEnCola
            )
        }

        val folioId = folio.folioId ?: return DetalleDelFolio(
            folio = folio,
            estado = EstadoDeLaLectura.PENDIENTE_ENVIO,
            comandosPendientes = pendientes,
            fotosPendientes = fotosPendientes,
            articulos = articulosSinEnviar(folio, comandos, estadoRemoto = null),
            detenidos = detenidos,
            rechazados = rechazados,
            entregaEnCola = entregaEnCola
        )

        val vinculacionEnCola = comandos.any {
            it.operacion == OperacionDeGarantia.VINCULAR_VENTA && it.estado in ESTADOS_EN_COLA
        }

        return leerDelServidor(
            folio = folio,
            folioId = folioId,
            comandos = comandos,
            pendientes = pendientes,
            fotosPendientes = fotosPendientes,
            sinSalida = detenidos to rechazados
        ).copy(entregaEnCola = entregaEnCola, vinculacionEnCola = vinculacionEnCola)
    }

    /**
     * Los artículos de [folio] que sólo existen en este teléfono, con la
     * recolección que [RecoleccionRecienAbierta] admita para cada uno.
     */
    private fun articulosSinEnviar(
        folio: FolioSeguido,
        comandos: List<ComandoDeGarantia>,
        estadoRemoto: String?
    ): List<ArticuloDelFolio> =
        RecoleccionRecienAbierta.articulosSinEnviar(comandos).mapNotNull { comando ->
            val referencia = comando.articuloRef ?: return@mapNotNull null
            val texto = comando.cuerpo ?: return@mapNotNull null
            val capturado = cuerpos.leerArticulo(texto) ?: return@mapNotNull null
            ArticuloDelFolio(
                remoto = ArticuloDeGarantia(
                    id = "",
                    rol = "",
                    articuloId = capturado.articuloId,
                    clave = capturado.clave,
                    descripcion = capturado.descripcion,
                    etapa = ETAPA_REGISTRADO,
                    ubicacion = "",
                    creadoEn = comando.creadoEn,
                    actualizadoEn = comando.actualizadoEn
                ),
                articuloRef = referencia,
                soloEnElTelefono = true,
                recoleccionRecienAbierta = RecoleccionRecienAbierta.accionPara(
                    folio = folio,
                    comandos = comandos,
                    articuloRef = referencia,
                    estadoRemotoDelFolio = estadoRemoto
                )
            )
        }

    @Suppress("TooGenericExceptionCaught") // ver el comentario de `ejecutar`.
    private suspend fun leerDelServidor(
        folio: FolioSeguido,
        folioId: String,
        comandos: List<ComandoDeGarantia>,
        pendientes: Int,
        fotosPendientes: Int,
        sinSalida: Pair<List<ComandoDetenido>, List<ComandoDetenido>>
    ): DetalleDelFolio {
        val local = DetalleDelFolio(
            folio = folio,
            estado = EstadoDeLaLectura.SIN_SENAL,
            comandosPendientes = pendientes,
            fotosPendientes = fotosPendientes,
            motivo = folio.ultimoError,
            articulos = articulosSinEnviar(folio, comandos, estadoRemoto = null),
            detenidos = sinSalida.first,
            rechazados = sinSalida.second
        )
        return try {
            val detalle = remotas.detalle(folioId)
            local.copy(
                estado = EstadoDeLaLectura.DISPONIBLE,
                motivo = null,
                detalle = detalle,
                articulos = detalle.articulos.map { articulo ->
                    // Sin un `agregar` de este teléfono, la referencia es el id del
                    // servidor: el artículo ya existe y el avance lleva ese id.
                    val referencia = comandos.firstOrNull { it.articuloId == articulo.id }
                        ?.articuloRef ?: articulo.id
                    ArticuloDelFolio(
                        remoto = articulo,
                        articuloRef = referencia,
                        avanceEnCola = RecoleccionRecienAbierta.hayAvanceEnCola(comandos, referencia)
                    )
                } + articulosSinEnviar(folio, comandos, estadoRemoto = detalle.estado),
                eventos = detalle.eventos
            )
        } catch (fallo: FalloDelServidor) {
            if (fallo.sinPermiso) {
                local.copy(estado = EstadoDeLaLectura.SIN_PERMISO, motivo = null)
            } else {
                local
            }
        } catch (_: Exception) {
            local
        }
    }

    /**
     * Una garantía que este teléfono no abrió (la abrió la oficina u otro
     * teléfono). Al abrirla, el teléfono **la empieza a seguir** con el id del
     * servidor como referencia local: así el cobrador puede recolectarla y
     * entregarla, y sus acciones esperan en la cola aunque se vaya la señal.
     */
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
        folios.guardar(folio)
        DetalleDelFolio(
            folio = folio,
            estado = EstadoDeLaLectura.DISPONIBLE,
            detalle = detalle,
            articulos = detalle.articulos.map {
                ArticuloDelFolio(
                    remoto = it,
                    articuloRef = it.id
                )
            },
            eventos = detalle.eventos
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
        const val ETAPA_REGISTRADO = "registrado"

        /** Una entrega que todavía puede salir: la pendiente y la detenida que se reintenta. */
        val ESTADOS_EN_COLA = setOf(EstadoDeComando.PENDIENTE, EstadoDeComando.DETENIDO)

        const val MOTIVO_DETENIDO = "Detenido"
        const val MOTIVO_RECHAZADO = "Rechazado"
    }
}

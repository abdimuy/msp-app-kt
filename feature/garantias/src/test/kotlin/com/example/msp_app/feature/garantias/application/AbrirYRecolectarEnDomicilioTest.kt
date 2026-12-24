package com.example.msp_app.feature.garantias.application

import com.example.msp_app.core.testing.time.FakeClock
import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.ComandoDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ComandoNuevo
import com.example.msp_app.feature.garantias.domain.model.EstadoDeComando
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.FotoDeCaptura
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio
import com.example.msp_app.feature.garantias.domain.model.RecoleccionDeGarantia
import com.example.msp_app.feature.garantias.ui.AperturasFalsas
import com.example.msp_app.feature.garantias.ui.ClavesFalsas
import com.example.msp_app.feature.garantias.ui.ColaFalsa
import com.example.msp_app.feature.garantias.ui.CuerposFalsos
import com.example.msp_app.feature.garantias.ui.EncoladoFalso
import com.example.msp_app.feature.garantias.ui.FoliosFalsos
import com.example.msp_app.feature.garantias.ui.FotosFalsas
import com.example.msp_app.feature.garantias.ui.GarantiasFixtures
import com.example.msp_app.feature.garantias.ui.RemotasFalsas
import com.example.msp_app.feature.garantias.ui.RespuestasDelServidorMedidas
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El flujo del cobrador en casa del cliente: abre el folio y recolecta el
 * artículo en el mismo momento.
 *
 * ## Qué protege
 *
 * El servidor hace `iniciar_proceso` + `pendiente_recoleccion` + `recolectado`
 * en una sola transacción cuando recibe **un** `avanzar_articulo` a
 * `recolectado` sobre un folio de cliente `abierto` con el artículo
 * `registrado` ("Recolectar en domicilio" del contrato). La cola tiene que
 * quedar exactamente `abrir_folio`, `agregar_articulo`, `avanzar_articulo`:
 * ni un `iniciar_proceso` ni un avance a `pendiente_recoleccion` de más.
 *
 * Se prueba con y sin señal. Sin señal no hay `acciones_disponibles`: la acción
 * sale de `RecoleccionRecienAbierta`, que sólo la admite para el artículo que
 * el servidor todavía no conoce de un folio de cliente.
 */
class AbrirYRecolectarEnDomicilioTest {

    @Test
    fun `sin senal abrir y recolectar deja en la cola abrir agregar y un solo avance`() = runTest {
        val mundo = Mundo(origen = OrigenDeFolio.CLIENTE)
        val folioRef = mundo.abrir()
        mundo.remotas.sinSenal = true

        val detalle = mundo.leer.ejecutar(folioRef)

        assertEquals(EstadoDeLaLectura.PENDIENTE_ENVIO, detalle.estado)
        val articulo = detalle.articulos.single()
        assertTrue(articulo.soloEnElTelefono)
        assertEquals("Refrigerador 19 pies", articulo.remoto.descripcion)
        assertTrue(articulo.sePuedeRecolectar)
        val accion = checkNotNull(articulo.recoleccion)
        assertEquals("recolectado", accion.etapaDestino)
        assertEquals("Recolectar", accion.etiqueta)

        mundo.recolectar(folioRef, checkNotNull(articulo.articuloRef), accion.etapaDestino!!)

        assertEquals(
            listOf(
                OperacionDeGarantia.ABRIR_FOLIO,
                OperacionDeGarantia.AGREGAR_ARTICULO,
                OperacionDeGarantia.AVANZAR_ARTICULO
            ),
            mundo.comandos.map { it.operacion }
        )
        val avance = mundo.comandos.last()
        assertEquals(articulo.articuloRef, avance.articuloRef)
        assertEquals("""{"etapa":"recolectado"}""", avance.cuerpo)
    }

    @Test
    fun `con senal la accion sale del servidor y tambien se encola un solo avance`() = runTest {
        val mundo = Mundo(origen = OrigenDeFolio.CLIENTE)
        val folioRef = mundo.abrir()
        // El trabajador ya mandó el alta: el folio y el artículo tienen id.
        mundo.servidorConfirmaElAlta(folioRef)
        mundo.remotas.detalle = RespuestasDelServidorMedidas.detalle(
            origen = "cliente",
            estado = "abierto",
            etapa = "registrado",
            ubicacion = "domicilio_cliente",
            accionesDelArticulo =
            RespuestasDelServidorMedidas.ARTICULO_CLIENTE_ABIERTO_REGISTRADO,
            accionesDelFolio = RespuestasDelServidorMedidas.FOLIO_CLIENTE_ABIERTO
        )

        val detalle = mundo.leer.ejecutar(folioRef)

        assertEquals(EstadoDeLaLectura.DISPONIBLE, detalle.estado)
        val articulo = detalle.articulos.single()
        assertTrue(!articulo.soloEnElTelefono)
        val accion = checkNotNull(articulo.recoleccion)
        assertEquals("recolectado", accion.etapaDestino)

        mundo.recolectar(folioRef, checkNotNull(articulo.articuloRef), accion.etapaDestino!!)

        assertEquals(
            listOf(
                OperacionDeGarantia.ABRIR_FOLIO,
                OperacionDeGarantia.AGREGAR_ARTICULO,
                OperacionDeGarantia.AVANZAR_ARTICULO
            ),
            mundo.comandos.map { it.operacion }
        )
        // El servidor sigue listando "Recolectar" hasta que el avance llegue:
        // con el avance en la cola, el detalle ya no lo ofrece.
        assertNull(mundo.leer.ejecutar(folioRef).articulos.single().recoleccion)
    }

    @Test
    fun `un folio de piso recien abierto sin senal no ofrece recolectar`() = runTest {
        val mundo = Mundo(origen = OrigenDeFolio.PISO)
        val folioRef = mundo.abrir()
        mundo.remotas.sinSenal = true

        val articulo = mundo.leer.ejecutar(folioRef).articulos.single()

        assertNull(articulo.recoleccion)
        assertTrue(!articulo.sePuedeRecolectar)
    }

    @Test
    fun `despues de encolar la recoleccion el articulo ya no ofrece otra`() = runTest {
        val mundo = Mundo(origen = OrigenDeFolio.CLIENTE)
        val folioRef = mundo.abrir()
        mundo.remotas.sinSenal = true
        val articuloRef = checkNotNull(mundo.leer.ejecutar(folioRef).articulos.single().articuloRef)
        mundo.recolectar(folioRef, articuloRef, "recolectado")

        val articulo = mundo.leer.ejecutar(folioRef).articulos.single()

        assertNull(articulo.recoleccion)
    }

    /**
     * Una cola en memoria compartida por el alta y la recolección: lo que
     * [AbrirFolioDeGarantia] guarda y lo que [RecolectarGarantia] encola quedan
     * en [comandos] con `ID` ascendente, como en Room.
     */
    private class Mundo(origen: OrigenDeFolio) {
        val comandos = mutableListOf<ComandoDeGarantia>()
        val remotas = RemotasFalsas()
        private val apertura = AperturaDeGarantia(
            ubicacion = GarantiasFixtures.UBICACION,
            origen = origen,
            descripcion = "No enfría",
            articulos = listOf(
                ArticuloNuevo(clave = "REF-19KG", descripcion = "Refrigerador 19 pies")
            ),
            clienteId = if (origen == OrigenDeFolio.CLIENTE) CLIENTE else null,
            ventaId = if (origen == OrigenDeFolio.CLIENTE) VENTA else null
        )
        private val claves = ClavesFalsas()
        private val reloj = FakeClock(GarantiasFixtures.AHORA)
        private val aperturas = AperturasFalsas()
        private val foliosGuardados = mutableListOf<FolioSeguido>()
        private val folios = FoliosFalsos(foliosGuardados)
        private val cola = ColaFalsa(comandos)
        val leer = LeerDetalleDeFolio(
            folios = folios,
            cola = cola,
            fotos = FotosFalsas(),
            remotas = remotas,
            cuerpos = CuerposFalsos()
        )
        private val recolectar = RecolectarGarantia(
            folios = folios,
            cola = cola,
            cuerpos = CuerposFalsos(),
            claves = claves,
            encolado = EncoladoFalso(),
            reloj = reloj
        )

        suspend fun abrir(): String {
            val resultado = AbrirFolioDeGarantia(
                aperturas = aperturas,
                cuerpos = CuerposFalsos(),
                claves = claves,
                encolado = EncoladoFalso(),
                reloj = reloj
            ).ejecutar(apertura)
            val folioRef = (resultado as ResultadoDeCaptura.Encolado).folioRef
            val guardada = aperturas.guardadas.single()
            folios.guardar(guardada.folio)
            (listOf(guardada.abrir) + guardada.articulos).forEach { comandos += it.guardado() }
            return folioRef
        }

        fun servidorConfirmaElAlta(folioRef: String) {
            comandos.replaceAll { comando ->
                when (comando.operacion) {
                    OperacionDeGarantia.ABRIR_FOLIO -> comando.copy(
                        estado = EstadoDeComando.ENVIADO
                    )
                    OperacionDeGarantia.AGREGAR_ARTICULO -> comando.copy(
                        estado = EstadoDeComando.ENVIADO,
                        folioId = "folio-servidor-1",
                        articuloId = "articulo-servidor-1"
                    )
                    else -> comando
                }
            }
            foliosGuardados.replaceAll {
                if (it.id == folioRef) {
                    it.copy(folioId = "folio-servidor-1", estadoLocal = EstadoLocalDeFolio.ABIERTO)
                } else {
                    it
                }
            }
        }

        suspend fun recolectar(folioRef: String, articuloRef: String, etapaDestino: String) {
            val antes = cola.encolados.size
            val resultado = recolectar.ejecutar(
                RecoleccionDeGarantia(
                    ubicacion = GarantiasFixtures.UBICACION,
                    folioRef = folioRef,
                    articuloRef = articuloRef,
                    etapaDestino = etapaDestino,
                    fotos = listOf(FotoDeCaptura("foto-1", "fotos/foto-1.jpg", "image/jpeg"))
                )
            )
            assertEquals(ResultadoDeCaptura.Encolado(folioRef), resultado)
            cola.encolados.drop(antes).forEach { comandos += it.guardado() }
        }

        private fun ComandoNuevo.guardado(): ComandoDeGarantia = ComandoDeGarantia(
            id = comandos.size + 1L,
            clave = clave,
            operacion = operacion,
            metodo = metodo,
            ruta = ruta,
            cuerpo = cuerpo,
            contentType = contentType,
            deviceCreatedAt = deviceCreatedAt,
            estado = EstadoDeComando.PENDIENTE,
            intentos = 0,
            creadoEn = deviceCreatedAt,
            actualizadoEn = deviceCreatedAt,
            folioRef = folioRef,
            articuloRef = articuloRef,
            eventoRef = eventoRef
        )
    }

    private companion object {
        const val CLIENTE = 4_211
        const val VENTA = 98_310
    }
}

package com.example.msp_app.feature.garantias.domain.port

import com.example.msp_app.feature.garantias.domain.model.AperturaDeGarantia
import com.example.msp_app.feature.garantias.domain.model.ArticuloNuevo
import com.example.msp_app.feature.garantias.domain.model.CuerpoDeComando
import com.example.msp_app.feature.garantias.domain.model.FirmaDeConformidad
import com.example.msp_app.feature.garantias.domain.model.Ubicacion
import java.time.Instant

/**
 * Serializa los cuerpos de los cinco comandos de la captura.
 *
 * ## Por qué es un puerto
 *
 * La cola guarda texto, pero `application` no puede armar JSON a mano ni
 * importar `data.*`: si lo hiciera, el formato del contrato se repartiría por
 * los casos de uso y un cambio de campo obligaría a tocar cuatro pantallas.
 * Acá el formato vive en un solo adaptador (`data/http`), que conoce los
 * nombres del API y el boundary fijo del multipart.
 *
 * **Una llamada, una serialización.** El caso de uso llama una vez, guarda el
 * texto que recibe y la cola no lo vuelve a pedir: regenerarlo en un reintento
 * cambiaría la hora o el orden y rompería la idempotencia (D3, mutante A2).
 *
 * [apertura] no recibe ubicación a propósito: el GPS del cobrador nunca se
 * manda como domicilio del cliente (D5).
 */
interface CuerposDeComandoPort {

    /** El cuerpo de `POST /v2/garantias`. */
    fun apertura(apertura: AperturaDeGarantia, deviceCreatedAt: Instant): CuerpoDeComando

    /** El cuerpo de `POST /v2/garantias/{id}/articulos`. */
    fun articulo(
        articulo: ArticuloNuevo,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion? = null
    ): CuerpoDeComando

    /**
     * Lee de vuelta la clave y la descripción de un cuerpo que armó [articulo],
     * para pintar un artículo que todavía no llega al servidor. `null` si el
     * texto no es un cuerpo de artículo. No se usa para reenviar: la cola manda
     * siempre el texto guardado.
     */
    fun leerArticulo(cuerpo: String): ArticuloNuevo?

    /**
     * El cuerpo de `POST /v2/garantias/{id}/iniciar-proceso`.
     *
     * Es el `ComandoBase` del API: `device_created_at` y, si la captura la
     * tiene, la ubicación. No lleva etapa ni artículo.
     */
    fun inicioDeProceso(deviceCreatedAt: Instant, ubicacion: Ubicacion? = null): CuerpoDeComando

    /** El cuerpo de `POST /v2/garantias/{id}/articulos/{aid}/avanzar`. */
    fun avance(
        etapaDestino: String,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion? = null
    ): CuerpoDeComando

    /**
     * Los campos de texto de la entrega, con la ruta local de la firma.
     *
     * El `Content-Type` es el multipart de boundary fijo; los bytes del PNG se
     * leen al enviar y no se guardan en la cola.
     */
    fun entrega(
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion,
        firma: FirmaDeConformidad
    ): CuerpoDeComando

    /**
     * El cuerpo JSON de la entrega sin firma y con ubicación opcional (D7).
     *
     * Si [ubicacion] es `null` (pasaron 30 s sin señal GPS), omite `gps_lat` y
     * `gps_lon` para que la oficina lo vea como "Sin ubicación".
     */
    fun entregaSinFirma(deviceCreatedAt: Instant, ubicacion: Ubicacion?): CuerpoDeComando

    /**
     * El cuerpo JSON de `POST /v2/garantias/{id}/vincular-venta`: la venta, la
     * hora del teléfono y la ubicación si la hay. La clave de idempotencia
     * viaja en el encabezado, como en los demás comandos.
     */
    fun vinculacion(
        ventaId: Int,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion? = null
    ): CuerpoDeComando

    /** El cuerpo JSON de `POST /v2/garantias/{id}/no-entregado`. */
    fun noEntregado(
        motivo: String,
        nota: String?,
        deviceCreatedAt: Instant,
        ubicacion: Ubicacion?
    ): CuerpoDeComando
}

package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.data.http.VentasDelClienteDto
import com.example.msp_app.feature.garantias.data.http.aDominio
import com.example.msp_app.feature.garantias.domain.model.ClienteConVentas
import com.example.msp_app.feature.garantias.domain.model.GarantiaAbierta
import com.example.msp_app.feature.garantias.domain.model.LecturaGuardada
import com.example.msp_app.feature.garantias.domain.port.VentasDelClientePort
import com.google.gson.Gson

/**
 * Las ventas del cliente que el servidor devuelve: una respuesta por llamada,
 * en orden; la última se repite. Una respuesta puede ser una excepción
 * (`IOException` sin señal, `FalloDelServidor` con status).
 */
internal class VentasDelClienteFalsas(
    vararg respuestas: RespuestaDeVentas
) : VentasDelClientePort {

    private val pendientes = respuestas.toMutableList()
    val pedidos = mutableListOf<Int>()

    override suspend fun ventas(clienteId: Int): ClienteConVentas {
        pedidos += clienteId
        val respuesta = if (pendientes.size > 1) pendientes.removeAt(0) else pendientes.single()
        return respuesta.resultado.getOrThrow()
    }

    /** Los folios que se buscaron uno por uno, en orden. */
    val foliosPedidos = mutableListOf<String>()

    /** `null`: la consulta por folio no existe en el servidor (falla con 404). */
    var porFolio: ((String) -> ClienteConVentas)? = null

    /** Lo último que "bajó" en este teléfono; `null` = nunca bajó nada. */
    var guardada: LecturaGuardada? = null

    override suspend fun ultimaLectura(clienteId: Int): LecturaGuardada? = guardada

    override suspend fun ventaPorFolio(clienteId: Int, folio: String): ClienteConVentas {
        foliosPedidos += folio
        val buscar = porFolio ?: throw com.example.msp_app.feature.garantias.domain.FalloDelServidor(404)
        return buscar(folio)
    }
}

/** Una respuesta del servidor falso (`Result` no puede ir en un `vararg`). */
internal class RespuestaDeVentas private constructor(val resultado: Result<ClienteConVentas>) {
    companion object {
        fun ok(cliente: ClienteConVentas) = RespuestaDeVentas(Result.success(cliente))
        fun falla(error: Throwable) = RespuestaDeVentas(Result.failure(error))
    }
}

/**
 * La respuesta de ejemplo de `GET /v2/garantias/clientes/{cliente_id}/ventas`,
 * copiada de `docs/garantias-contrato-diseno.md` (punto 4) de `msp-api`.
 */
internal object ContratoDeVentasDelCliente {

    const val JSON: String = """
{
  "cliente": {
    "cliente_id": 24037,
    "nombre": "JOSÉ LUIS RAMÍREZ OCHOA",
    "domicilio": {
      "calle": "AV 15 DE MAYO OTE",
      "numero_exterior": "106",
      "colonia": "SAN ISIDRO",
      "localidad": "SANTIAGO MIAHUATLAN",
      "ciudad": "TEHUACAN",
      "codigo_postal": "75820"
    }
  },
  "ventas": [
    {
      "venta_id": 118233,
      "folio": "S00118233",
      "fecha": "2026-03-14",
      "estado_cuenta": {"codigo": "liquidada", "etiqueta": "Liquidada"},
      "vigencia_hasta": "2027-03-14",
      "garantia_vigente": true,
      "articulos": [
        {"articulo_id": 5012, "clave": "SALA-TOS", "nombre": "SALA MODULAR TOSCANA", "unidades": "1"},
        {"articulo_id": 5013, "clave": "MESA-TOS", "nombre": "MESA DE CENTRO TOSCANA", "unidades": "1"}
      ]
    },
    {
      "venta_id": 109874,
      "folio": "S00109874",
      "fecha": "2025-08-02",
      "estado_cuenta": {"codigo": "saldo_pendiente", "etiqueta": "Saldo pendiente"},
      "vigencia_hasta": "2026-08-02",
      "garantia_vigente": false,
      "articulos": [
        {"articulo_id": 6101, "clave": "LAV-19", "nombre": "LAVADORA 19 KG", "unidades": "1"}
      ],
      "garantia_abierta": {"id": "8d0c6f0e-3b0a-4a77-9a55-2a8f5c1d7e10", "folio": "GA-002781"}
    }
  ]
}
"""

    const val CLIENTE_ID: Int = 24037
    const val VENTA_LIQUIDADA: Int = 118233
    const val VENTA_CON_GARANTIA: Int = 109874

    val GARANTIA_ABIERTA = GarantiaAbierta(
        id = "8d0c6f0e-3b0a-4a77-9a55-2a8f5c1d7e10",
        folio = "GA-002781"
    )

    /** El ejemplo del contrato, ya en dominio. */
    fun cliente(): ClienteConVentas =
        Gson().fromJson(JSON, VentasDelClienteDto::class.java).aDominio(CLIENTE_ID)

    /** El mismo cliente sin calle en Microsip: el teléfono debe pedirla. */
    fun clienteSinCalle(): ClienteConVentas = cliente().let {
        it.copy(domicilio = it.domicilio.copy(calle = ""))
    }

    /** La venta liquidada ya con un folio abierto desde otro teléfono. */
    fun clienteConAmbasAbiertas(): ClienteConVentas = cliente().let { c ->
        c.copy(
            ventas = c.ventas.map {
                if (it.ventaId == VENTA_LIQUIDADA) {
                    it.copy(garantiaAbierta = GarantiaAbierta("otro-folio-id", "GA-002900"))
                } else {
                    it
                }
            }
        )
    }
}

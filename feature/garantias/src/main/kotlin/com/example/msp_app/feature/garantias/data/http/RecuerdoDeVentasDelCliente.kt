package com.example.msp_app.feature.garantias.data.http

import android.content.Context
import com.example.msp_app.feature.garantias.data.files.DirectorioDeGarantias
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.time.Instant
import javax.inject.Inject

/**
 * Dónde se guarda la última respuesta buena de las ventas del cliente, para
 * pintar la banda de garantía sin señal ("lo último que bajó").
 *
 * Guarda el JSON del DTO **tal como llegó**: al leerlo se traduce con el mismo
 * `aDominio`, así que lo guardado nunca decide nada distinto de lo que el
 * servidor dijo.
 */
interface RecuerdoDeVentasDelCliente {
    fun guardar(clienteId: Int, respuesta: VentasDelClienteDto)

    /** La respuesta guardada y cuándo se guardó, o `null`. */
    fun leer(clienteId: Int): Pair<VentasDelClienteDto, Instant>?

    /** Sin memoria: lo que usan las pruebas que construyen el adaptador a mano. */
    object Nada : RecuerdoDeVentasDelCliente {
        override fun guardar(clienteId: Int, respuesta: VentasDelClienteDto) = Unit
        override fun leer(clienteId: Int): Pair<VentasDelClienteDto, Instant>? = null
    }
}

/**
 * Un archivo por cliente en `filesDir/garantias/lecturas/`. Dentro de la raíz
 * de garantías por la misma razón que las fotos (ver [DirectorioDeGarantias]).
 *
 * Un archivo ilegible o que no se puede escribir no tumba nada: sólo no hay
 * qué pintar sin señal.
 */
class RecuerdoEnArchivo @Inject constructor(
    @ApplicationContext context: Context
) : RecuerdoDeVentasDelCliente {

    private val carpeta = File(File(context.filesDir, DirectorioDeGarantias.CARPETA_RAIZ), CARPETA)
    private val gson = Gson()

    override fun guardar(clienteId: Int, respuesta: VentasDelClienteDto) {
        try {
            carpeta.mkdirs()
            val destino = archivo(clienteId)
            val temporal = File(carpeta, "${destino.name}.tmp")
            temporal.writeText(gson.toJson(respuesta))
            if (!temporal.renameTo(destino)) {
                destino.writeText(temporal.readText())
                temporal.delete()
            }
        } catch (_: IOException) {
            // Sin espacio o sin permiso: sin señal no habrá banda guardada.
        }
    }

    @Suppress("TooGenericExceptionCaught")
    override fun leer(clienteId: Int): Pair<VentasDelClienteDto, Instant>? {
        val origen = archivo(clienteId)
        if (!origen.isFile) return null
        return try {
            gson.fromJson(origen.readText(), VentasDelClienteDto::class.java)
                ?.let { it to Instant.ofEpochMilli(origen.lastModified()) }
        } catch (_: RuntimeException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun archivo(clienteId: Int) = File(carpeta, "ventas-$clienteId.json")

    private companion object {
        const val CARPETA = "lecturas"
    }
}

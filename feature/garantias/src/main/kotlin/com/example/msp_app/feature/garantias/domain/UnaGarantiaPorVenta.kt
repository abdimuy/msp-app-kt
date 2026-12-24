package com.example.msp_app.feature.garantias.domain

import com.example.msp_app.feature.garantias.domain.model.FolioSeguido
import com.example.msp_app.feature.garantias.domain.model.VentaDeGarantia
import java.time.Instant

/**
 * "Una garantía por venta" con lo que este teléfono guardó: ¿el folio local sigue
 * impidiendo abrir otra para la venta?
 *
 * - Sin ser enviado: sí, siempre.
 * - Ya confirmado: manda el servidor cuando hay una lectura **más nueva que el
 *   folio** y nombra la venta (si no trae garantía abierta, ya se cerró o se
 *   canceló: no bloquea). Sin esa lectura (sin señal, o la venta no salió en la
 *   lista) manda lo local, que no sabe de cierres.
 */
object UnaGarantiaPorVenta {
    fun bloquea(
        local: FolioSeguido,
        ventaDelServidor: VentaDeGarantia?,
        leidaEn: Instant?
    ): Boolean {
        if (local.folioId == null) return true
        if (ventaDelServidor == null || leidaEn == null) return true
        if (ventaDelServidor.garantiaAbierta != null) return true
        // El servidor no la ve abierta: sólo cuenta si la lectura es posterior al folio.
        return local.actualizadoEn > leidaEn
    }
}

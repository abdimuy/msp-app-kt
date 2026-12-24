package com.example.msp_app.feature.garantias.ui

import com.example.msp_app.feature.garantias.application.EstadoDeLaLectura
import com.example.msp_app.feature.garantias.application.FalloDeCaptura
import com.example.msp_app.feature.garantias.application.FalloDeVentas
import com.example.msp_app.feature.garantias.domain.BloqueoDeEntrega
import com.example.msp_app.feature.garantias.domain.model.EstadoLocalDeFolio
import com.example.msp_app.feature.garantias.domain.model.OperacionDeGarantia
import com.example.msp_app.feature.garantias.domain.model.OrigenDeFolio

/**
 * Todo el texto de usuario de la captura de garantías, en un solo lugar.
 *
 * ## Por qué un objeto y no literales sueltos
 *
 * El repositorio pide texto en español, con mayúscula inicial, de dos a cuatro
 * palabras y sin punto final. Repartir esas frases por cinco pantallas hace que
 * una corrección de redacción toque cinco archivos y que la próxima pantalla
 * invente otra variante. Acá el bloqueo del dominio se traduce **una vez** y la
 * pantalla sólo lo pinta.
 *
 * Las claves de [FalloDeCaptura], [BloqueoDeEntrega] y los estados son enums:
 * la pantalla no decide qué decir, elige la frase que ya existe.
 */
internal object TextosDeGarantias {

    // ── Encabezados ─────────────────────────────────────────────────────────

    const val TITULO_BANDEJA: String = "Garantías"
    const val TITULO_ABRIR: String = "Nueva garantía"
    const val TITULO_DETALLE: String = "Detalle de la garantía"
    const val TITULO_RECOLECCION: String = "Recolectar"
    const val TITULO_ENTREGA: String = "Entregar"
    const val TITULO_NO_ENTREGADO: String = "No se pudo entregar"
    const val TITULO_HISTORIAL: String = "Entregados y cerrados"
    const val FILTRO_ENTREGADOS: String = "Entregados"
    const val FILTRO_CERRADOS: String = "Cerrados"
    const val SIN_HISTORIAL: String = "Sin garantías terminadas"
    const val VOLVER: String = "Volver"

    // ── Bandeja ─────────────────────────────────────────────────────────────

    const val NUEVO_FOLIO: String = "Nueva garantía"
    const val SIN_FOLIOS: String = "Sin garantías"
    const val SIN_FOLIOS_PIE: String = "Abre uno desde la venta del cliente"
    const val GRUPO_POR_ENTREGAR: String = "Por entregar"
    const val GRUPO_POR_RECOLECTAR: String = "Por recolectar"
    const val GRUPO_EN_OFICINA: String = "En la oficina"
    const val LISTO_PARA_ENTREGAR: String = "Listo para entregar"
    const val EN_LA_OFICINA: String = "En la oficina"
    const val VER_CERRADOS: String = "Ver entregados y cerrados"
    const val SIN_CONEXION_AVISO: String = "Sin conexión · se envía después"
    const val AVISA_A_OFICINA: String = "Avisa a la oficina"
    const val RECARGAR: String = "Volver a cargar"
    const val CARGANDO: String = "Cargando"
    const val PENDIENTES: String = "Por enviar"
    const val NO_SE_PUDO_LEER: String = "No se pudo leer"

    // ── Abrir folio ─────────────────────────────────────────────────────────

    const val ORIGEN: String = "Origen"
    const val ORIGEN_PISO: String = "De la tienda"
    const val ORIGEN_CLIENTE: String = "De un cliente"
    const val MUEBLE_DE_CLIENTE: String = "Mueble de un cliente"
    const val MUEBLE_DE_CLIENTE_PIE: String = "Lo compró un cliente y tiene una falla"
    const val MUEBLE_DE_TIENDA: String = "Mueble de la tienda"
    const val MUEBLE_DE_TIENDA_PIE: String = "Exhibición o bodega, sin cliente"
    const val ARTICULOS_CON_FALLA: String = "Artículos con falla"
    const val CAMBIAR: String = "Cambiar"
    const val SECCION_CLIENTE: String = "Cliente"
    const val SECCION_VENTA: String = "Venta"
    const val SECCION_ARTICULOS_FALLA: String = "Artículos con falla"
    const val SECCION_QUE_PASO: String = "¿Qué le pasó?"
    const val ARTICULO_DE_PISO: String = "Artículo de la tienda"
    const val CLAVE_CORTA: String = "Clave"
    const val DESCRIPCION_CORTA: String = "Descripción"
    const val BUSCAR_CLIENTE: String = "Buscar cliente"
    const val NOMBRE_DEL_CLIENTE: String = "Nombre del cliente"
    const val SIN_CLIENTES: String = "Sin coincidencias"
    const val CLIENTE_ELEGIDO: String = "Cliente elegido"
    const val SIN_VENTAS: String = "Sin ventas"
    const val CARGANDO_VENTAS: String = "Cargando ventas"
    const val CARGANDO_ARTICULOS: String = "Cargando artículos"
    const val CALLE: String = "Calle"
    const val VER_FOLIO: String = "Ver garantía"
    const val GARANTIA: String = "Garantía"
    const val VENTA_CON_GARANTIA_ABIERTA: String = "La venta ya tiene abierta la garantía"
    const val VIGENTE_HASTA: String = "Garantía vigente hasta"
    const val VENCIDA_EL: String = "Garantía vencida el"
    const val DESCRIPCION_DEL_FOLIO: String = "¿Qué le pasó?"
    const val DESCRIPCION_DEL_FOLIO_MARCADOR: String = "Falla reportada por el cliente"
    const val CLAVE_DEL_ARTICULO: String = "Clave del artículo"
    const val DESCRIPCION_DEL_ARTICULO: String = "Descripción del artículo"
    const val GUARDAR_FOLIO: String = "Registrar garantía"
    const val GUARDANDO: String = "Guardando garantía"
    const val PRIMER_ARTICULO: String = "Primer artículo"
    const val NO_SE_PUDO_GUARDAR: String = "No se pudo guardar"

    // ── Detalle ─────────────────────────────────────────────────────────────

    const val LINEA_DE_TIEMPO: String = "Línea de tiempo"
    const val SIN_EVENTOS: String = "Sin eventos todavía"
    const val ARTICULOS: String = "Artículos"
    const val SIN_ARTICULOS: String = "Sin artículos"
    const val RECOLECTAR: String = "Recolectar"
    const val ENTREGAR: String = "Entregar"
    const val FOLIO_CERRADO: String = "Garantía cerrada"
    const val SIN_SENAL: String = "Sin señal"
    const val SIN_PERMISO: String = "Sin permiso"
    const val PENDIENTE_ENVIO: String = "Pendiente de envío"
    const val FOLIO_RECHAZADO: String = "Garantía rechazada"
    const val FOLIO_DESCONOCIDO: String = "Garantía desconocida"
    const val DETENIDOS: String = "Detenidos"
    const val ENVIO_DETENIDO: String = "Envío detenido"
    const val REINTENTAR: String = "Reintentar"
    const val ENVIO_RECHAZADO: String = "Envío rechazado"
    const val DESCARTAR: String = "Descartar"
    const val ENTREGA_EN_COLA: String = "Entrega ya en cola"
    const val AVANCE_EN_COLA: String = "Recolección ya en cola"
    const val PASO_ABIERTO: String = "Abierto"
    const val PASO_RECOLECTADO: String = "Recolectado"
    const val PASO_EN_OFICINA: String = "En la oficina"
    const val PASO_LISTO: String = "Listo"
    const val PASO_ENTREGADO: String = "Entregado"
    const val UBICACION_REGISTRADA: String = "Ubicación registrada"
    const val SIN_UBICACION: String = "Sin ubicación"
    const val IMAGENES: String = "Imágenes"
    const val CARGANDO_IMAGEN: String = "Cargando imagen"
    const val ERROR_AL_CARGAR_IMAGEN: String = "No se pudo cargar"
    const val ETAPA: String = "Etapa"

    /** Lo que falta para poder marcar recolectado (el botón no se queda mudo). */
    const val FALTA_UNA_FOTO: String = "Toma al menos una foto"
    const val FALTA_UNA_ACCION: String = "Elige la acción"

    private val ETAPAS = mapOf(
        "registrado" to "Registrada",
        "recolectado" to "Recolectado",
        "en_taller" to "En taller",
        "reparado_taller" to "Reparado en taller",
        "dictamen_recibido" to "Dictamen recibido",
        "listo_entrega" to "Listo para entregar",
        "entregado" to "Entregado",
        "cerrado" to "Cerrada",
        "cancelado" to "Cancelada"
    )

    private val EVENTOS = mapOf(
        "folio_abierto" to "Garantía registrada",
        "folio_en_proceso" to "Garantía en proceso",
        "folio_listo_entrega" to "Lista para entregar",
        "articulo_agregado" to "Artículo agregado",
        "articulo_movido" to "Artículo movido",
        "etapa_avanzada" to "Avance del artículo",
        "diagnostico_registrado" to "Diagnóstico registrado",
        "dictamen_registrado" to "Dictamen registrado",
        "cambio_autorizado" to "Cambio autorizado",
        "desenlace_registrado" to "Desenlace registrado",
        "devolucion_fallida" to "Devolución fallida",
        "folio_entregado" to "Entregada al cliente",
        "folio_cerrado" to "Garantía cerrada",
        "folio_cancelado" to "Garantía cancelada",
        "evidencia_adjuntada" to "Evidencia adjuntada",
        "correccion" to "Corrección",
        "nota" to "Nota",
        "entrega_fallida" to "No se pudo entregar",
        "venta_vinculada" to "Venta vinculada"
    )

    /**
     * El título de una tarjeta de la línea de tiempo: la etiqueta del servidor, o
     * un texto local por tipo. Nunca queda vacío.
     */
    fun tituloDelEvento(etiqueta: String?, tipo: String): String =
        etiqueta?.takeIf { it.isNotBlank() }
            ?: EVENTOS[tipo.trim()]
            ?: tipo.trim().replace('_', ' ').replaceFirstChar { it.uppercase() }
                .ifBlank { "Movimiento de la garantía" }

    /** La etapa del servidor en español: del mapa, o el código sin guiones bajos. */
    fun etapa(codigo: String): String {
        val limpio = codigo.trim()
        if (limpio.isEmpty()) return ""
        return ETAPAS[limpio] ?: limpio.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    // ── Recolección ─────────────────────────────────────────────────────────

    const val FOTOS: String = "Fotos"
    const val FOTOS_DEL_ARTICULO: String = "Fotos del artículo"
    const val TOMAR_FOTO: String = "Tomar foto"
    const val SIN_FOTOS: String = "Sin fotos"
    const val UBICACION_DE_LA_RECOLECCION: String = "Ubicación de la recolección"
    const val PEDIR_UBICACION: String = "Tomar ubicación"
    const val GUARDAR_RECOLECCION: String = "Marcar recolectado"
    const val GUARDANDO_RECOLECCION: String = "Guardando recolección"
    const val PIE_RECOLECCION: String = "Al guardar pasa a oficina; sin señal se envía después"
    const val SIN_CATALOGO: String = "Sin catálogo. Conéctate para descargarlo"
    const val SIN_ACCIONES: String = "Sin acciones disponibles"
    const val QUITAR: String = "Quitar"
    const val ACCION: String = "Acción"

    // ── Entrega ─────────────────────────────────────────────────────────────

    const val FIRMA: String = "Firma del cliente"
    const val FIRMA_MARCADOR: String = "Firma aquí"
    const val LIMPIAR_FIRMA: String = "Limpiar firma"
    const val SE_ENTREGA: String = "Se entrega"
    const val UBICACION_TITULO: String = "Ubicación"
    const val UBICACION_LISTA: String = "Ubicación lista"
    const val PRECISION_PREFIJO: String = "Precisión"
    const val NOTA_SIN_FIRMA: String = "Sin firma, queda con hora y ubicación"
    const val NO_SE_PUDO_ENTREGAR: String = "No se pudo entregar"
    const val QUE_PASO: String = "¿Qué pasó?"
    const val MOTIVO_NO_HABIA_NADIE: String = "No había nadie"
    const val MOTIVO_NO_QUISIERON: String = "No lo quiso recibir"
    const val MOTIVO_SIN_DIRECCION: String = "No encontré la dirección"
    const val MOTIVO_OTRO: String = "Otro motivo"
    const val NOTA_NO_ENTREGADO: String = "Nota"
    const val OPCIONAL: String = "Opcional"
    const val PIE_NO_ENTREGADO: String = "El artículo regresa y la garantía sigue abierta"
    const val REGISTRAR: String = "Registrar"
    const val UBICACION_DE_LA_ENTREGA: String = "Ubicación de la entrega"
    const val ESPERANDO_UBICACION: String = "Buscando ubicación…"
    const val FALTA_LA_UBICACION: String = "Sin ubicación · se avisará a la oficina"
    const val ABRIR_AJUSTES: String = "Abrir ajustes"
    const val SIN_UBICACION_REINTENTAR: String = "Toca para intentar de nuevo"
    const val GUARDAR_ENTREGA: String = "Guardar entrega"
    const val GUARDANDO_ENTREGA: String = "Guardando entrega"
    const val ENTREGA_GUARDADA: String = "Entrega guardada"
    const val RECOLECCION_GUARDADA: String = "Recolección guardada"

    // ── Venta por vincular ──────────────────────────────────────────────────

    const val SIN_SENAL_VIGENCIA: String = "Sin señal · la oficina revisa la vigencia"
    const val ABRIR_GARANTIA: String = "Abrir garantía"
    const val VER_GARANTIA: String = "Ver garantía"
    const val GARANTIA_ABIERTA: String = "Garantía abierta"
    const val VIGENCIA_EN_OFICINA: String = "La oficina revisa la vigencia"
    const val SIN_VENTA: String = "Sin venta · se vincula después"
    const val VENTA_POR_VINCULAR: String = "Venta por vincular"
    const val VINCULAR_VENTA: String = "Vincular venta"
    const val VINCULAR: String = "Vincular"
    const val CANCELAR: String = "Cancelar"
    const val ELIGE_LA_VENTA: String = "Elige la venta"
    const val VINCULACION_EN_COLA: String = "Vinculación ya en cola"
    const val VENTA_CAPTURADA: String = "Venta capturada"
    const val SIN_VENTAS_PARA_VINCULAR: String = "Sin ventas para vincular"
    const val CLAVE_OPCIONAL: String = "Clave (opcional)"
    const val ARTICULO_CON_FALLA: String = "Artículo con falla"

    // ── Traducciones de estado ──────────────────────────────────────────────

    /** La frase que el cobrador lee para un folio de origen [OrigenDeFolio]. */
    fun textoDe(origen: OrigenDeFolio): String = when (origen) {
        OrigenDeFolio.PISO -> ORIGEN_PISO
        OrigenDeFolio.CLIENTE -> ORIGEN_CLIENTE
    }

    /** El estado local del folio, tal como lo pinta la bandeja. */
    fun textoDe(estado: EstadoLocalDeFolio): String = when (estado) {
        EstadoLocalDeFolio.PENDIENTE_ENVIO -> PENDIENTE_ENVIO
        EstadoLocalDeFolio.ABIERTO -> "Abierto"
        EstadoLocalDeFolio.RECHAZADO -> FOLIO_RECHAZADO
    }

    /** El aviso de la cabecera del detalle cuando el folio no está completo. */
    fun textoDe(estado: EstadoDeLaLectura): String = when (estado) {
        EstadoDeLaLectura.DISPONIBLE -> ""
        EstadoDeLaLectura.SIN_SENAL -> SIN_SENAL
        EstadoDeLaLectura.SIN_PERMISO -> SIN_PERMISO
        EstadoDeLaLectura.PENDIENTE_ENVIO -> PENDIENTE_ENVIO
        EstadoDeLaLectura.RECHAZADO -> FOLIO_RECHAZADO
        EstadoDeLaLectura.NO_ENCONTRADO -> FOLIO_DESCONOCIDO
    }

    /** El nombre corto de un comando detenido, para la sección del detalle. */
    fun textoDe(operacion: OperacionDeGarantia): String = when (operacion) {
        OperacionDeGarantia.ABRIR_FOLIO -> "Registrar garantía"
        OperacionDeGarantia.AGREGAR_ARTICULO -> "Agregar artículo"
        OperacionDeGarantia.INICIAR_PROCESO -> "Iniciar proceso"
        OperacionDeGarantia.AVANZAR_ARTICULO -> "Recolectar"
        OperacionDeGarantia.ENTREGAR -> ENTREGAR
        OperacionDeGarantia.NO_ENTREGADO -> NO_SE_PUDO_ENTREGAR
        OperacionDeGarantia.VINCULAR_VENTA -> VINCULAR_VENTA
    }

    /** El rótulo corto de una imagen en la línea de tiempo. */
    fun textoDeImagen(tipo: String): String = when (tipo) {
        "firma" -> FIRMA
        "evidencia" -> "Evidencia"
        else -> "Imagen"
    }

    /**
     * Por qué una captura no se encoló.
     *
     * La complejidad es alta porque es una tabla plana —una rama por valor del
     * enum, sin anidar—; partirla en dos `when` obligaría a un `else` y se
     * perdería la comprobación de exhaustividad del compilador, que es lo que
     * garantiza que un valor nuevo no se quede sin texto.
     */
    @Suppress("CyclomaticComplexMethod")
    fun textoDe(fallo: FalloDeCaptura): String = when (fallo) {
        FalloDeCaptura.SIN_DESCRIPCION -> "Falta la descripción"
        FalloDeCaptura.DESCRIPCION_MUY_LARGA -> "Descripción demasiado larga"
        FalloDeCaptura.SIN_CLAVE_DEL_ARTICULO -> "Falta la clave"
        FalloDeCaptura.CLAVE_DEL_ARTICULO_MUY_LARGA -> "Clave demasiado larga"
        FalloDeCaptura.SIN_DESCRIPCION_DEL_ARTICULO -> "Falta describir el artículo"
        FalloDeCaptura.DESCRIPCION_DEL_ARTICULO_MUY_LARGA -> "Descripción del artículo larga"
        FalloDeCaptura.SIN_DATOS_DEL_CLIENTE -> "Elige cliente y venta"
        FalloDeCaptura.SIN_ARTICULOS -> "Elige al menos un artículo"
        FalloDeCaptura.SIN_CALLE -> "Falta la calle"
        FalloDeCaptura.FOLIO_DESCONOCIDO -> FOLIO_DESCONOCIDO
        FalloDeCaptura.FOLIO_RECHAZADO -> FOLIO_RECHAZADO
        FalloDeCaptura.SIN_ACCION -> SIN_ACCIONES
        FalloDeCaptura.SIN_UBICACION -> ESPERANDO_UBICACION
        FalloDeCaptura.SIN_FIRMA -> "Falta la firma"
        FalloDeCaptura.FIRMA_VACIA -> "Firma vacía"
        FalloDeCaptura.FIRMA_MUY_GRANDE -> "Firma muy grande"
        FalloDeCaptura.FIRMA_NO_GUARDADA -> "No se guardó la firma"
        FalloDeCaptura.FOTO_NO_GUARDADA -> "No se guardó la foto"
        FalloDeCaptura.SIN_FOTOS -> "Falta una foto"
        FalloDeCaptura.SIN_MOTIVO -> "Elige un motivo"
        FalloDeCaptura.NOTA_MUY_LARGA -> "Nota demasiado larga"
        FalloDeCaptura.ENTREGA_YA_EN_COLA -> ENTREGA_EN_COLA
        FalloDeCaptura.AVANCE_YA_EN_COLA -> AVANCE_EN_COLA
        FalloDeCaptura.FOLIO_DE_PISO -> "Garantía de la tienda: no se entrega"
        FalloDeCaptura.SIN_VENTA_ELEGIDA -> "Elige una venta"
        FalloDeCaptura.VINCULACION_YA_EN_COLA -> VINCULACION_EN_COLA
    }

    /** Por qué no se pudieron leer las ventas del cliente. */
    fun textoDe(fallo: FalloDeVentas): String = when (fallo) {
        FalloDeVentas.SIN_SENAL -> "Sin señal para leer las ventas"
        FalloDeVentas.SIN_PERMISO -> SIN_PERMISO
        FalloDeVentas.CLIENTE_NO_ENCONTRADO -> "Cliente no encontrado"
        FalloDeVentas.OTRO -> "No se pudieron leer las ventas"
    }

    /** Por qué todavía no se puede entregar. */
    fun textoDe(bloqueo: BloqueoDeEntrega): String = when (bloqueo) {
        BloqueoDeEntrega.SIN_UBICACION -> ESPERANDO_UBICACION
        BloqueoDeEntrega.SIN_FIRMA -> "Falta la firma"
        BloqueoDeEntrega.FIRMA_VACIA -> "Firma vacía"
        BloqueoDeEntrega.FIRMA_MUY_GRANDE -> "Firma muy grande"
    }
}

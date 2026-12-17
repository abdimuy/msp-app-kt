# Reporte de pruebas en dispositivo físico y ecosistema completo — Garantías

**Fecha:** 17 de diciembre de 2026  
**Dispositivo físico:** Xiaomi `22071219CG` (Android 14), variante local de desarrollo (`devlocalDebug`)  
**Ecosistema probado:** Aplicación móvil (`feat/garantias-captura`, commit `64f9d84a`) ↔ API local en Docker (`integra/garantias-20261203`, commit `e87621f4`) ↔ Base de datos Firebird 4.0 en Docker ↔ Aplicación de escritorio (`feat/garantias-oficina`, commit `2c8bd00`)  
**Sesiones utilizadas:** Cobrador `gabriel.roque@msp.com` en el dispositivo móvil; usuarios de oficina `kevin+garantias@msp.com` (permisos completos) y `kevin+sin-autorizar@msp.com` (sin permiso de autorización) en el escritorio.

> **Criterio de evidencias:** Este reporte incluye capturas únicamente para las pruebas en las que se detectaron errores, fallas o comportamientos anómalos. Las pruebas que concluyeron de forma exitosa se documentan con el detalle completo del procedimiento y el resultado verificado, sin adjuntar capturas.

---

## 1. Hallazgos con error, defecto o comportamiento anómalo (con evidencia)

### Hallazgo 1 — La pantalla *Detalle del folio* no se actualiza automáticamente tras sincronizar un comando

**Severidad:** Alta

#### Prueba realizada
Validación del alta de un folio nuevo con conexión activa y actualización automática de la vista de detalle en el dispositivo móvil, repetida posteriormente al confirmar la entrega del mismo folio.

**Paso a paso:**
1. Desde la pantalla **Inicio** de la aplicación móvil, se abrió el menú lateral y se ingresó a la pantalla **Garantías**.
2. Se presionó el botón **Abrir folio** para acceder a la pantalla **Abrir folio**.
3. Se seleccionó la pestaña **De piso** y se capturaron los campos: Clave (`F3-LAV-01`), Descripción (`Lavadora Fase3 E2E`) y Falla reportada por el cliente (`Ruido en motor prueba E2E`).
4. Se presionó el botón **Abrir folio** para guardar el registro; la aplicación navegó automáticamente a la pantalla **Detalle del folio**.
5. Se permaneció en la pantalla **Detalle del folio** durante más de 30 segundos sin salir ni recargar manualmente, verificando en paralelo los registros de la API local y la pantalla **Garantías (Escritorio)**.
6. Posteriormente, se presionó **Volver** para regresar a la pantalla **Garantías** y se seleccionó el folio `GA-002798` para reingresar a **Detalle del folio**.
7. Más adelante, una vez que oficina marcó el folio `GA-002798` como listo para entrega, se ingresó a la pantalla **Entregar**, se presionó **Guardar entrega** y se observó el comportamiento al regresar automáticamente a **Detalle del folio**.

#### Qué sucedió
La sincronización en segundo plano hacia la API local finalizó correctamente en menos de 70 milisegundos: el alta del folio (`POST /v2/garantias`, `200 OK` en 31 ms), el alta del artículo (`POST /v2/garantias/{id}/articulos`, `200 OK` en 24 ms) y la lectura posterior del detalle (`GET /v2/garantias/{id}`, `200 OK` en 13 ms) terminaron sin errores, generando el folio `GA-002798` y reflejándolo de inmediato en la pantalla **Garantías (Escritorio)** y en Firebird.

Sin embargo, en el dispositivo móvil la pantalla **Detalle del folio** no se actualizó por sí sola mientras permaneció abierta: incluso tras esperar más de 30 segundos, siguió mostrando *"Pendiente de envío"*, *"Por enviar: 2"*, *"Sin artículos"* y *"Sin eventos todavía"*. Los datos sincronizados (`Por enviar: 0`, el artículo `Lavadora Fase3 E2E` con clave `F3-LAV-01` y los dos eventos iniciales) aparecieron únicamente al salir con **Volver** hacia la pantalla **Garantías** y volver a abrir el folio.

El mismo comportamiento se repitió al confirmar la entrega desde la pantalla **Entregar**: aunque `POST /v2/garantias/{id}/entregar` respondió `200 OK` en 18 ms y el folio quedó en estado `entregado` tanto en Firebird como en la pantalla **Garantías (Escritorio)**, al regresar a **Detalle del folio** la vista mantuvo *"Por enviar: 1"* y dejó visible el botón **Entregar**, lo cual puede hacer creer al cobrador que la entrega no se registró o llevarlo a reintentarla.

#### Evidencias

**Evidencia 1 — Pantalla *Detalle del folio* (inmediatamente después de abrir `GA-002798`):** muestra *"Pendiente de envío"*, *"Por enviar: 2"*, *"Sin artículos"* y *"Sin eventos todavía"* cuando la API ya había confirmado el alta con `200 OK`.

![Evidencia 1 — Pantalla Detalle del folio recién abierto](evidencia-garantias-2026-12-17/evidencia-01-detalle-recien-abierto.png)

**Evidencia 2 — Pantalla *Detalle del folio* (tras más de 30 segundos de espera sin navegar):** conserva exactamente el mismo estado desactualizado sin refrescarse automáticamente.

![Evidencia 2 — Pantalla Detalle del folio tras esperar sin navegar](evidencia-garantias-2026-12-17/evidencia-02-detalle-tras-espera.png)

**Evidencia 3 — Pantalla *Detalle del folio* (inmediatamente después de guardar la entrega):** mantiene *"Por enviar: 1"* y el botón **Entregar** visible pese a que la entrega ya había sido confirmada por el servidor con `200 OK`.

![Evidencia 3 — Pantalla Detalle del folio tras confirmar entrega](evidencia-garantias-2026-12-17/evidencia-03-detalle-tras-entrega.png)

---

### Hallazgo 2 — La opción *No se pudo entregar* se habilita en folios *De piso* y el servidor la rechaza con error `422`

**Severidad:** Alta

#### Prueba realizada
Verificación del flujo **No se pudo entregar** sobre un folio marcado como listo para entrega desde la aplicación de escritorio, seleccionando un motivo del catálogo y una nota opcional.

**Paso a paso:**
1. Con el folio `GA-002798` (origen **De piso**) en estado `listo_entrega`, se abrió su vista en la pantalla **Detalle del folio** desde el grupo **Por entregar** de la pantalla **Garantías**.
2. Se presionó el botón **Entregar** para abrir la pantalla **Entregar**.
3. En la parte inferior de la pantalla **Entregar** se presionó el enlace **No se pudo entregar**, ingresando a la pantalla **No se pudo entregar**.
4. Se seleccionó el motivo del catálogo **No había nadie** y se capturó la nota opcional `"Prueba fase 3 no habia nadie"`.
5. Se presionó **Registrar** y se revisaron la pantalla **Detalle del folio**, la cola local del dispositivo y la respuesta de la API local.

#### Qué sucedió
La pantalla **Entregar** ofreció la acción **No se pudo entregar** sin restringirla por el origen del folio. Al enviarse el comando (`POST /v2/garantias/202fd95f-1774-456d-8009-0447749b689c/no-entregado`), la API lo rechazó con **`HTTP 422`** (`request_id=bb09ab57-d57d-43ca-8b5b-bd6ef7089453`, 239 bytes). En la cola local del teléfono el comando quedó marcado en estado `rechazado` con el mensaje del servidor: *"el folio no admite esa operación en su estado actual"*.

En consecuencia, el evento no se agregó a la línea de tiempo y el cobrador pudo ejecutar un flujo que estaba condenado al rechazo en un folio **De piso**, sin que se le impidiera o advirtiera antes de capturarlo.

#### Evidencias

**Evidencia 4 — Pantalla *Entregar* (sobre folio `GA-002798` de origen *De piso*):** muestra disponible el botón **No se pudo entregar** en la parte inferior.

![Evidencia 4 — Pantalla Entregar mostrando botón No se pudo entregar en folio De piso](evidencia-garantias-2026-12-17/evidencia-04-entregar-boton-no-entregado.png)

**Evidencia 5 — Pantalla *No se pudo entregar* (formulario completo antes de pulsar *Registrar*):** captura del motivo **No había nadie** y nota opcional que derivó en el rechazo `422` del servidor.

![Evidencia 5 — Pantalla No se pudo entregar con motivo y nota capturados](evidencia-garantias-2026-12-17/evidencia-05-no-entregado-registro.png)

---

### Hallazgo 3 — La pantalla *No se pudo entregar* muestra el UUID interno local en lugar del número de folio

**Severidad:** Media

#### Prueba realizada
Inspección del encabezado y datos visibles al navegar desde la pantalla **Entregar** hacia la pantalla **No se pudo entregar**.

**Paso a paso:**
1. Desde la pantalla **Detalle del folio** de `GA-002798`, se ingresó a la pantalla **Entregar** (donde el subtítulo muestra correctamente `GA-002798`).
2. Se presionó **No se pudo entregar** para abrir la pantalla **No se pudo entregar**.
3. Se revisó el encabezado y la lista de motivos cargados desde el catálogo del servidor.

#### Qué sucedió
Aunque los cuatro motivos del catálogo (*No había nadie*, *No lo quiso recibir*, *No encontré la dirección* y *Otro motivo*) cargaron correctamente, el subtítulo superior de la pantalla **No se pudo entregar** mostró el identificador técnico interno **`ee855bd7-bef8-4394-b643-d5106493edcc`** en lugar del folio legible **`GA-002798`**, rompiendo la consistencia con las pantallas **Recolectar** y **Entregar**.

#### Evidencia

**Evidencia 6 — Pantalla *No se pudo entregar*:** el subtítulo superior expone el UUID interno del folio (`ee855bd7-bef8-4394-b643-d5106493edcc`) en vez de `GA-002798`.

![Evidencia 6 — Pantalla No se pudo entregar exponiendo UUID interno](evidencia-garantias-2026-12-17/evidencia-06-no-entregado-uuid-visible.png)

---

### Hallazgo 4 — El botón *Recolectar* sigue visible en la tarjeta del artículo cuando el folio ya está *Listo para entregar*

**Severidad:** Media

#### Prueba realizada
Verificación de las acciones disponibles en la pantalla **Detalle del folio** una vez que oficina completó el proceso de taller y marcó el folio como listo para entrega.

**Paso a paso:**
1. Desde la pantalla **Garantías (Escritorio)** se llevó el folio `GA-002798` hasta el estado `listo_entrega` (con el artículo `F3-LAV-01` reingresado a inventario).
2. En el dispositivo móvil se volvió a la pantalla **Garantías**, donde `GA-002798` apareció correctamente en la sección **Por entregar · 1**.
3. Se abrió el folio en la pantalla **Detalle del folio** para verificar los botones habilitados.

#### Qué sucedió
El botón inferior **Entregar** apareció correctamente al pasar el folio a listo para entrega. Sin embargo, dentro de la tarjeta del artículo `Lavadora Fase3 E2E` (`F3-LAV-01`), que ya había concluido su recolección y se encontraba en etapa `reingresado_inventario`, el botón **Recolectar** permaneció visible y habilitado.

#### Evidencia

**Evidencia 7 — Pantalla *Detalle del folio* (`GA-002798` en estado *Listo para entregar*):** coexisten el botón inferior **Entregar** y el botón **Recolectar** sobre un artículo ya reingresado a inventario.

![Evidencia 7 — Pantalla Detalle del folio mostrando botón Recolectar estando listo para entregar](evidencia-garantias-2026-12-17/evidencia-07-detalle-listo-con-recolectar.png)

---

### Hallazgo 5 — Las etapas y transiciones de artículos se muestran en código técnico `snake_case`

**Severidad:** Baja (interfaz de usuario)

#### Prueba realizada
Revisión de textos visibles para el cobrador en la tarjeta del artículo, la línea de tiempo de la pantalla **Detalle del folio** y el resumen de la pantalla **Entregar**.

**Paso a paso:**
1. Se abrió el folio `GA-002798` en la pantalla **Detalle del folio** recién sincronizado (etapa inicial).
2. Tras avanzar el folio en oficina hasta listo para entrega, se volvió a inspeccionar la pantalla **Detalle del folio** (tarjeta del artículo y línea de tiempo desplazada hacia abajo) y la pantalla **Entregar**.

#### Qué sucedió
Mientras campos como **Ruta** muestran etiquetas legibles en español con mayúscula inicial (*"Según el diagnóstico"*, *"Taller"*), el campo **Etapa** y los registros de transición de la línea de tiempo muestran los códigos crudos de la API en minúsculas y con guiones bajos:
- `registrado`
- `reingresado_inventario`
- `registrado → en_revision`
- `en_revision → en_taller`
- `en_taller → reparado_taller`
- `reparado_taller → listo_entrega`
- `listo_entrega → reingresado_inventario`

El mismo código crudo `reingresado_inventario` aparece también debajo del nombre del artículo en la pantalla **Entregar** (visible igualmente en la Evidencia 4).

#### Evidencias

**Evidencia 8 — Pantalla *Detalle del folio* (`GA-002798` recién sincronizado):** el campo **Etapa** muestra `registrado` en minúsculas.

![Evidencia 8 — Pantalla Detalle del folio con etapa en minúsculas](evidencia-garantias-2026-12-17/evidencia-08-detalle-etapa-registrado.png)

**Evidencia 9 — Pantalla *Detalle del folio* (línea de tiempo desplazada):** las transiciones de oficina se muestran en formato técnico `snake_case` (`en_revision → en_taller`, `en_taller → reparado_taller`, `reparado_taller → listo_entrega`, `listo_entrega → reingresado_inventario`).

![Evidencia 9 — Línea de tiempo con etapas en formato técnico snake_case](evidencia-garantias-2026-12-17/evidencia-09-detalle-transiciones-snake-case.png)

---

### Hallazgo 6 — El aviso *Sin señal* no se muestra en la pantalla *Garantías* al quedarse sin red ni al ingresar desde cero sin conexión

**Severidad:** Media

#### Prueba realizada
Verificación del indicador de estado sin conexión en la pantalla **Garantías** en dos escenarios: perdiendo conectividad con la pantalla abierta y entrando desde cero sin conexión.

**Paso a paso:**
1. **Escenario A:** Estando en la pantalla **Garantías**, se activó el **Modo avión** en el teléfono y se removió el túnel local de red (`adb reverse`), dejando al dispositivo sin ruta alguna hacia la API. Se realizó el gesto de deslizar hacia abajo para refrescar la bandeja.
2. **Escenario B:** Se regresó a la pantalla **Inicio**, se activó nuevamente el **Modo avión** sin túnel de red y se ingresó desde cero a la pantalla **Garantías** a través del menú lateral, esperando 4 segundos a que fallara la consulta inicial.

#### Qué sucedió
En ambos escenarios la pantalla **Garantías** mostró los folios previamente almacenados en caché local (4 folios abiertos en el escenario A; 5 folios abiertos en el escenario B), pero **en ningún momento desplegó el aviso o banner de `Sin señal`** para indicar al cobrador que la información mostrada no está actualizada respecto al servidor.

#### Evidencias

**Evidencia 10 — Pantalla *Garantías* (Escenario A, modo avión activo + gesto de refresco):** muestra la bandeja cacheada sin ningún indicador de `Sin señal`.

![Evidencia 10 — Pantalla Garantías sin aviso Sin señal tras refrescar desconectado](evidencia-garantias-2026-12-17/evidencia-10-bandeja-sin-senal-pull.png)

**Evidencia 11 — Pantalla *Garantías* (Escenario B, ingreso fresco desde Inicio con modo avión activo y sin túnel de red):** muestra los 5 folios locales sin desplegar el indicador de `Sin señal`.

![Evidencia 11 — Pantalla Garantías sin aviso Sin señal al entrar desde cero sin red](evidencia-garantias-2026-12-17/evidencia-11-bandeja-sin-senal-entrada-fresca.png)

---

### Observación de entorno — Apertura desde venta y validación de conflicto `409` bloqueadas por ausencia de ventas en la base Docker local

**Severidad:** Bloqueo de datos del entorno local (no es un defecto confirmado de la aplicación)

#### Prueba realizada
Intento de apertura de un folio desde la pestaña **De cliente** en la pantalla **Abrir folio** buscando un cliente real existente en la base Firebird local.

**Paso a paso:**
1. Desde la pantalla **Garantías**, se ingresó a la pantalla **Abrir folio** en la pestaña predeterminada **De cliente**.
2. En el campo **Buscar cliente** se ingresó `"ABIGAIL"` (correspondiente a un cliente existente en el directorio de Firebird).
3. En paralelo, se consultó el endpoint de ventas de cliente de la API local y el conteo de documentos de venta en la base Firebird de Docker.

#### Qué sucedió
La pantalla **Abrir folio** mostró *"Sin coincidencias"* porque la búsqueda consulta los clientes sincronizados localmente en la zona del cobrador y, en la base Firebird local de Docker, las tablas de ventas (`DOCTOS_PV` y `DOCTOS_CC`) tienen **0 registros**. Por ese motivo, tampoco fue posible ejecutar desde dispositivo real la selección de artículos de una venta ni el caso de conflicto `409` por venta con garantía abierta; queda pendiente validar ese flujo en cuanto se cuente con una base de pruebas con ventas cargadas.

#### Evidencia

**Evidencia 12 — Pantalla *Abrir folio* (pestaña *De cliente*):** muestra *"Sin coincidencias"* al buscar `"ABIGAIL"` debido a que la base local de Docker no contiene ventas ni clientes asignados a la zona del cobrador.

![Evidencia 12 — Pantalla Abrir folio búsqueda de cliente sin coincidencias](evidencia-garantias-2026-12-17/evidencia-12-abrir-buscar-cliente-sin-coincidencias.png)

---

## 2. Pruebas ejecutadas que pasaron correctamente (sin evidencia gráfica)

### Prueba 1 — Comunicación completa del ecosistema (`App móvil ↔ API ↔ Escritorio`)
- **Paso a paso:** Se levantaron Firebird 4.0, Meilisearch y la API local en Docker (aplicando las 8 migraciones pendientes `000066`–`000075`), se inició la aplicación de escritorio en modo local, se configuraron los túneles USB hacia los puertos locales y se inició sesión en el teléfono (`gabriel.roque@msp.com`) y en el escritorio (`kevin+garantias@msp.com`). Se abrió la pantalla **Garantías** en ambos clientes.
- **Resultado:** Tanto la aplicación móvil como la aplicación de escritorio consultaron la misma API y base de datos Firebird con respuestas `200 OK` (`GET /v2/garantias/catalogos`, `GET /v2/garantias?mios=true`, `GET /v2/garantias?limit=20` y `GET /v2/garantias/contadores`), mostrando de forma consistente los mismos folios iniciales (`GA-002792` a `GA-002797`) y la bandeja móvil agrupada por `seguimiento.grupo_app` (*Por recolectar* y *En la oficina*).

### Prueba 2 — Alta de folio *De piso* desde móvil y visibilidad inmediata en *Garantías (Escritorio)*
- **Paso a paso:** Desde la pantalla **Abrir folio** (pestaña **De piso**) se registró el artículo `F3-LAV-01` (`Lavadora Fase3 E2E`, falla `"Ruido en motor prueba E2E"`). Se verificaron los registros de la API y se actualizó la pantalla **Garantías (Escritorio)**.
- **Resultado:** La API creó el folio `GA-002798` (`202fd95f-1774-456d-8009-0447749b689c`) y su artículo en `200 OK`. Al refrescar **Garantías (Escritorio)**, el contador subió de 6 a 7 folios y al abrir el detalle de `GA-002798` se mostraron correctamente la descripción, la clave `F3-LAV-01`, el artículo, la hora de apertura y el usuario `gabriel.roque`. Al volver a entrar al folio en la pantalla **Garantías** del teléfono, apareció en **Por recolectar · 3** sin mostrar el botón **Entregar**.

### Prueba 3 — Validación de foto obligatoria y recolección con fotografía real de cámara
- **Paso a paso:** En la pantalla **Detalle del folio** de `GA-002798` se presionó **Recolectar** para abrir la pantalla **Recolectar**. Primero se intentó presionar **Marcar recolectado** sin adjuntar ninguna foto. Después se presionó **Tomar foto**, se abrió la cámara real del teléfono, se capturó y confirmó una fotografía y finalmente se presionó **Marcar recolectado**.
- **Resultado:** Sin fotografía, la pantalla **Recolectar** impidió guardar y permaneció en la misma vista. Al adjuntar la foto real y guardar, la aplicación ejecutó en orden automático `POST .../iniciar-proceso` (`200 OK`, 22 ms), `POST .../avanzar` (`200 OK`, 15 ms) y la subida multipart `POST .../imagenes` (`200 OK`, 135 ms). En **Garantías (Escritorio)** el folio pasó a *En proceso*, la etapa cambió a *En revisión* y la foto tomada en el teléfono se descargó y visualizó correctamente (`200 OK`).

### Prueba 4 — Ciclo de oficina en *Garantías (Escritorio)* hasta *Listo para entrega* y entrega sin firma con GPS en móvil
- **Paso a paso:** Desde el detalle de `GA-002798` en **Garantías (Escritorio)** se registró diagnóstico hacia *Taller* (decisor *Oficina*), se marcó el artículo como *Reparado*, luego *Listo para entrega*, se reingresó a inventario y se marcó el folio como **Listo para entrega** (`POST .../listo-entrega`, `200 OK`). En el teléfono se regresó a la pantalla **Garantías**, se abrió `GA-002798` desde **Por entregar · 1**, se presionó **Entregar** y en la pantalla **Entregar** (con ubicación lista a precisión de 100 m y sin solicitud de firma) se presionó **Guardar entrega**.
- **Resultado:** El teléfono reflejó automáticamente el folio en **Por entregar · 1** y habilitó el botón **Entregar**. Al guardar, `POST .../entregar` respondió `200 OK` en 18 ms. En Firebird el folio quedó con `ESTADO = entregado`, `10` eventos y `1` imagen; en **Garantías (Escritorio)** pasó a mostrar estado *Entregado* con siguiente paso *Cerrar garantía*.

### Prueba 5 — Operación sin señal, cierre forzado de la aplicación y sincronización automática al reconectar
- **Paso a paso:** Con **Modo avión** activado y sin túnel `adb reverse`, se abrió en la pantalla **Abrir folio** (pestaña **De piso**) un folio nuevo (`F3-OFF-02`, `Microondas Offline E2E`, falla `"No calienta prueba sin senal"`). Inmediatamente después se forzó el cierre completo de la aplicación móvil mientras el teléfono seguía sin red. Luego se desactivó el modo avión, se restauró el túnel hacia la API local y se volvió a abrir la aplicación sin pulsar botones manuales de reenvío.
- **Resultado:** El alta se guardó localmente sin errores. Al reabrir la aplicación con red disponible, la cola sincronizó automáticamente en orden (`POST /v2/garantias` `200 OK`, `POST .../articulos` `200 OK` y `GET /v2/garantias/{id}` `200 OK`), generando el folio `GA-002799` (`e339794a-b26b-47e5-a04f-11d0d1545875`) sin duplicados y haciéndolo visible en **Garantías (Escritorio)** (contador en 8 folios).

### Prueba 6 — Idempotencia ante reintento con la misma `Idempotency-Key`
- **Paso a paso:** Sobre el folio `GA-002799` recién sincronizado se enviaron dos solicitudes consecutivas de `POST /v2/garantias/{id}/iniciar-proceso` utilizando exactamente la misma `Idempotency-Key` (`03dc6d4f-b656-456d-9b45-1b105906dd40`) para simular pérdida de respuesta y reintento. Posteriormente se consultó la tabla de eventos en Firebird.
- **Resultado:** Ambas llamadas devolvieron `200 OK` con estado `en_proceso` y en Firebird se confirmó exactamente **1 sola fila** de tipo `folio_en_proceso` (junto con 1 `folio_abierto` y 1 `articulo_agregado`), sin duplicación de eventos.

### Prueba 7 — Validaciones de campos vacíos y longitud máxima de clave en *Abrir folio*
- **Paso a paso:** En la pantalla **Abrir folio** (pestaña **De piso**) se presionó **Abrir folio** con todos los campos vacíos. Después se introdujo una clave de 60 caracteres (excediendo el límite de 50), descripción y falla válidas, y se presionó nuevamente **Abrir folio**.
- **Resultado:** La aplicación bloqueó ambos intentos antes de encolar ningún comando hacia la API y mostró el mensaje de validación exacto *"Clave demasiado larga"*.

### Prueba 8 — Historial (*Entregados y cerrados*) en modo solo lectura y descarga autenticada de fotografía
- **Paso a paso:** Desde la pantalla **Garantías** se ingresó a la pantalla **Entregados y cerrados**, se verificaron las pestañas **Entregados** y **Cerrados**, se abrió el folio `GA-002798` desde **Entregados** y se desplazó la pantalla hacia la línea de tiempo.
- **Resultado:** `GA-002798` apareció listado en **Entregados** junto con `GA-002796` y `GA-002794`. Al abrirlo desde el historial se presentó en modo estrictamente de solo lectura (sin botones **Entregar** ni **Recolectar**) y descargó la fotografía de recolección con token de sesión (`GET .../imagenes/9a18a848-...` → `200 OK`, 2.49 MB en 34 ms), renderizándola en la línea de tiempo.

### Prueba 9 — Cierre de garantía y movimiento de ubicación de artículo desde *Garantías (Escritorio)*
- **Paso a paso:** En **Garantías (Escritorio)** se abrió `GA-002798` (*Entregado*) y se ejecutó **Ir a cerrar garantía** → **Confirmar cierre**. Luego se abrió `GA-002799` (*En proceso*) y en el artículo `F3-OFF-02` se ejecutó **Más acciones** → **Mover de ubicación** hacia *Taller*.
- **Resultado:** `POST .../cerrar` respondió `200 OK`, cambiando `GA-002798` a estado *Cerrado* con registro en auditoría. `POST .../mover` respondió `200 OK`, actualizando de inmediato la ubicación de `F3-OFF-02` a *Taller* e incrementando el contador de historial de 3 a 4.

### Prueba 10 — Control de permisos de oficina (`sin-autorizar`)
- **Paso a paso:** Con el usuario de oficina `kevin+sin-autorizar@msp.com` (que cuenta con `garantias:leer`, `crear`, `actualizar`, `cerrar` y `clientes:leer`, pero carece de `garantias:autorizar`), se intentó ejecutar la acción restringida `POST .../articulos/{aid}/no-devuelto` sobre el artículo `F3-OFF-02` de `GA-002799`.
- **Resultado:** La API rechazó correctamente la operación con **`HTTP 403 Forbidden`**, respetando la matriz de permisos.

### Prueba 11 — Regresión visual en tema oscuro en el dispositivo móvil
- **Paso a paso:** Desde la pantalla **Inicio** se activó el modo oscuro con el botón de tema, se navegó a la pantalla **Garantías** y a la pantalla **Entregados y cerrados** (pestaña **Cerrados**) para revisar legibilidad, contraste y barra de estado, y al finalizar se restauró el tema claro original del teléfono.
- **Resultado:** Las pantallas se adaptaron correctamente al tema oscuro manteniendo legibilidad en textos, secciones y barra de estado, y el dispositivo quedó nuevamente en tema claro.

---

## 3. Resumen ejecutivo de resultados

- **Pruebas ejecutadas en total:** 18 escenarios (11 exitosos + 6 hallazgos funcionales/visuales + 1 bloqueo de datos del entorno Docker).
- **Flujo principal `App móvil ↔ API ↔ Escritorio`:** Operativo de punta a punta (alta, recolección con foto real, diagnóstico/taller/listo para entrega en escritorio, entrega sin firma con GPS, cierre, movimiento de ubicación, operación offline con cierre forzado, idempotencia, historial y permisos).
- **Prioridad recomendada de corrección antes de salida a producción:**
  1. **Hallazgo 1 (Alta):** refresco reactivo de la pantalla **Detalle del folio** al concluir la sincronización de comandos.
  2. **Hallazgo 2 (Alta):** ocultar o restringir **No se pudo entregar** en la pantalla **Entregar** cuando el folio no admite dicha operación (como origen **De piso**).
  3. **Hallazgos 3, 4 y 6 (Media):** mostrar el número de folio en lugar del UUID en **No se pudo entregar**, ocultar **Recolectar** cuando el artículo ya avanzó y asegurar que el banner **Sin señal** se muestre en la pantalla **Garantías** al fallar la consulta de red.
  4. **Hallazgo 5 (Baja):** mapear etapas y transiciones de `snake_case` a etiquetas legibles del catálogo.

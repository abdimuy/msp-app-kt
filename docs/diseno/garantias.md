# Garantías · diseño de pantallas (app Android)

Diseño aprobado del módulo de Garantías para el cobrador. Sirve para construir
las pantallas en la arquitectura nueva (`:feature:*` / `:core:*`). El lado de la
oficina (escritorio) está en el documento equivalente de `sistema-cobro-web`.

El flujo de punta a punta —quién hace cada paso y qué ve el otro— está en la
primera imagen:

![Flujo de una garantía](garantias/01-flujo.png)

## Decisiones aprobadas

Las 10 decisiones quedaron en la opción **B**:

![Decisiones](garantias/02-decisiones.png)

| # | Tema | Queda así (B) |
|---|------|---------------|
| D1 | App · entrada | Agrupada por lo que le toca al cobrador: Por entregar, Por recolectar, En la oficina y Con problema. |
| D2 | App · etapas | Cinco pasos simples: Abierto, Recolectado, En la oficina, Listo para entregar, Entregado. La etapa interna sólo en el detalle. |
| D3 | App · aviso | Contador en el menú lateral y el folio arriba en Por entregar. La notificación push queda para después. |
| D4 | Escritorio · bandeja | Igual que Ventas Locales, con Vistas de pendientes y su contador, y la columna Siguiente paso. |
| D5 | Escritorio · artículo | Un botón principal con el paso que sigue según el servidor, y Más acciones para lo poco común. |
| D6 | App · sin señal | Aviso arriba del folio y de la lista: qué pasó en pocas palabras y qué hacer (Reintentar o Avisa a la oficina). |
| D7 | App · entrega | Espera 30 s la ubicación; si no llega, deja guardar y la oficina lo ve como Sin ubicación en la auditoría. |
| D8 | App · recolección | Al menos una foto del artículo para poder guardar. |
| D9 | Escritorio · detalle | Tabla a todo el ancho y el detalle en la ventana grande con pestañas, igual que Ventas Locales. |
| D10 | Los dos | Estados con color: en la app, chips de su propia paleta; en escritorio, el anillo de Fase de Ventas Locales. |

Además se decidió:

- **Sin firma en la entrega.** La entrega queda con la hora y la ubicación.
- **El folio de cliente se abre desde una venta**: cliente → venta → artículos con
  falla → qué le pasó. La vigencia sale de la venta. También se llega desde la
  ficha del cliente, con cliente y venta ya elegidos.
- En escritorio la bandeja y el detalle son iguales a Ventas Locales (anillo de
  Fase de 5 pasos, bitácora al pasar el cursor, Ruta del artículo con sólo los
  pasos de su ruta). La app no muestra esas etapas internas (D2).

## Regla: las reglas viven en el API

Nombres de estado, pasos, siguiente paso, grupo de cada folio y opciones (p. ej.
motivos de "no se pudo entregar") salen del API (catálogo y transiciones). La
pantalla sólo los muestra; no arma reglas.

Lo que el API todavía no entrega está marcado **lo agrega el API (en curso)**:

- Quitar la firma obligatoria en la entrega.
- Abrir desde una venta: vigencia, estado de cuenta y dirección tomados de la
  venta, y consulta de ventas del cliente con sus artículos.
- Mis folios filtrado por quien lo abrió.
- Siguiente paso, días en la fase, bandera de detenido y contadores.
- Ruta de cada artículo.
- Entrega sin ubicación.
- Motivo de "no se pudo entregar".

**Días para marcar detenido** (propuesta, sujeta a confirmación): abierto 2 d,
en proceso 10 d, listo para entrega 3 d. El cálculo lo hace el API.

## Estilo

Design system de la arquitectura nueva (`:core:designsystem`): Manrope,
`MspCard`, `MspStatusChip`, `MspPrimaryFieldButton`. Textos de 2 a 4 palabras.
Nunca decir "ciclo" (se dice "semana"). Las ubicaciones son estimaciones: no se
rotulan "casa" ni "domicilio"; se habla de "ubicación" y de su precisión.

## Pantallas

### Garantías (inicio)

![Garantías](garantias/app-misfolios.png)

Qué muestra: los folios del cobrador agrupados por lo que le toca (Por
entregar, Por recolectar, En la oficina) y, arriba, el aviso de envío detenido.

- **☰**: menú lateral. **↻**: actualiza.
- **Aviso detenido**: abre el folio con el problema.
- **Tarjeta de folio**: abre el detalle.
- **Ver entregados y cerrados**: historial.
- **Abrir folio**: abre un folio nuevo.

Datos del API: folios del cobrador filtrados por quien lo abrió (**lo agrega el
API (en curso)**), grupo, estado y fecha del estado. "Por enviar: N" es lo
pendiente en el teléfono.

### Menú con contador

![Menú](garantias/app-menu.png)

Garantías con contador: sólo cuenta los folios listos para entregar (D3).
Dato del API: contador de Por entregar (**lo agrega el API (en curso)**).

### Detalle del folio

![Detalle con envío detenido](garantias/app-detalle.png)

Qué muestra: aviso de envío detenido (si aplica), cliente y ubicación del
cliente, chip de estado y barra de 5 pasos, artículos y línea de tiempo con fotos.

- **Reintentar** (en el aviso): reenvía lo detenido.
- **Entregar**: va a Entregar (sólo cuando el API dice que sigue entregar).
- **‹**: vuelve.

Sin envío detenido:

![Detalle sin aviso](garantias/app-detalle-en-curso.png)

Datos del API: folio, estado, pasos con fecha, artículos con su etapa, eventos
y fotos; siguiente paso (**lo agrega el API (en curso)**).

### Recolectar

![Recolectar](garantias/app-recolectar.png)

Artículo, fotos (al menos una para guardar, D8), ubicación con su precisión.
**Tomar foto**, **×** quita una foto, **Marcar recolectado** guarda; sin señal
se envía después.

### Entregar (sin firma)

![Entregar](garantias/app-entregar.png)

Lo que se entrega y la ubicación. **Guardar entrega** guarda con hora y
ubicación; **No se pudo entregar** va a esa pantalla.

Sin ubicación tras 30 s (D7): deja guardar y la oficina lo ve.

![Entregar sin ubicación](garantias/app-entregar-sin-gps.png)

Datos del API: artículos a devolver. Entrega sin firma y sin ubicación: **lo
agrega el API (en curso)**.

### No se pudo entregar

![No se pudo entregar](garantias/app-noentregado.png)

Motivo (No había nadie, No lo quiso recibir, No encontré la dirección, Otro
motivo), nota opcional y **Registrar**. El artículo regresa a la oficina y el
folio sigue abierto. Motivos desde el catálogo: **lo agrega el API (en curso)**.

### Abrir folio desde una venta

![Abrir folio de cliente](garantias/app-abrir.png)

De cliente: 1 · Cliente (**Cambiar**), 2 · Venta (con estado de cuenta), 3 ·
Artículos con falla, vigencia de la garantía, 4 · ¿Qué le pasó?. El botón
dice cuántos artículos lleva (**Abrir folio con 1 artículo**).

De piso: clave, descripción y falla; **Abrir folio**.

![Abrir folio de piso](garantias/app-abrir-de-piso.png)

Datos del API: ventas del cliente con artículos, vigencia y estado de cuenta
(**lo agrega el API (en curso)**).

### Abrir garantía desde el cliente

![Desde el cliente](garantias/app-desdecliente.png)

En la ficha del cliente, cada venta con **Garantía** (abre el folio con cliente
y venta ya elegidos). Si la venta ya tiene una garantía abierta se muestra el
chip con el folio y **Ver folio** en lugar de abrir otra.

### Vacío, sin señal y cargando

![Estados](garantias/app-estados.png)

- **Vacío**: "Sin folios" + **Abrir folio**.
- **Sin señal**: aviso "Sin conexión · se envía después"; lo hecho se guarda en
  el teléfono y se envía solo al volver la conexión.
- **Cargando**: primero se pinta lo guardado en el teléfono; lo del servidor se
  agrega al llegar.
- **Error**: si el API rechaza un envío, aviso arriba del folio con qué pasó y
  qué hacer (**Reintentar** o Avisa a la oficina), como en el detalle.

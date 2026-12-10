# Modelo de datos de RulaJuego (Firebase)

Proyecto Firebase: **rulajuego** · Firestore `(default)` en **europe-southwest1 (Madrid)** · Login con **correo y contraseña** (Firebase Auth).

Las reglas de seguridad están en [`firestore.rules`](../../Downloads/firestore.rules). Si alguien las cambia, hay que pegarlas también en la consola: Firestore → Reglas → Publicar.

> Las colecciones se crean solas al guardar el primer documento. **No crear colecciones con otros nombres**: si hace falta un campo o colección nueva, se añade aquí primero.

## Colecciones

### `usuarios/{uid}` — perfil público
El id del documento es el `uid` de Firebase Auth. Lo puede leer cualquier usuario con sesión iniciada.

| Campo | Tipo | Ejemplo |
|---|---|---|
| `username` | string | `"MarioDAM"` |
| `ciudad` | string | `"Sevilla"` |
| `valoracion` | number | `4.8` |
| `numValoraciones` | number | `12` |
| `fechaRegistro` | timestamp | (lo pone el servidor) |
| `foto` | string | foto de perfil: JPEG de 480 px como máximo, en Base64 (vacío = se muestra la inicial). Se cambia en Perfil |

### `usuarios/{uid}/privado/perfil` — datos privados
Solo los ve y edita el propio usuario.

| Campo | Tipo | Ejemplo |
|---|---|---|
| `email` | string | `"mario@gmail.com"` |
| `direccion` | string | `"C/ Feria 12, Sevilla"` |
| `notificaciones` | boolean | `true` (pantalla de Ajustes) |

### `usuarios/{uid}/bloqueados/{otroUid}` — usuarios que he bloqueado

| Campo | Tipo | Descripción |
|---|---|---|
| `nombre` | string | Nombre del usuario bloqueado (para la lista de Ajustes) |
| `fecha` | timestamp | Cuándo se bloqueó |

Solo lo lee y lo edita el propio usuario. Las reglas impiden que alguien bloqueado
cree o escriba en un chat, pida un juego o reserve un juego del usuario que le bloqueó.

### Términos y cuenta eliminada

- `usuarios/{uid}/privado/perfil.terminosVersion` (number) y `terminosFecha` (timestamp): versión de los
  Términos y la Política de privacidad aceptada y cuándo. Se guarda al registrarse; si es menor que
  `Legal.VERSION`, la app pide aceptarlos al abrirla.
- Al eliminar la cuenta: se borran el usuario de Authentication, `privado/perfil`, sus `juegos` y sus
  `bloqueados`; `usuarios/{uid}` queda con `username = "Usuario eliminado"`, `ciudad = ""`, sin `foto`
  y con `eliminado = true`. Chats, operaciones y reportes se conservan.

### `juegos/{juegoId}` — juegos publicados
Los puede ver cualquiera, también los invitados. Solo el dueño puede editarlos o borrarlos. Otro usuario solo puede cambiar `reservadoPor` para reservarlo o anular su propia reserva.

| Campo | Tipo | Valores / ejemplo |
|---|---|---|
| `titulo` | string | `"Halo Infinite"` |
| `plataforma` | string | `"PlayStation"` · `"Xbox"` · `"Nintendo"` (filtro de consolas) |
| `consola` | string | `"PS5"`, `"Xbox Series X"`, `"Switch"` |
| `modalidad` | string | `"intercambio"` · `"alquiler"` · `"prestamo"` (pestañas de inicio) |
| `estado` | string | `"Precintado"` · `"Como nuevo"` · `"Buen estado"` |
| `descripcion` | string | |
| `precioDia` | number | `2.70` (0 si es préstamo o intercambio) |
| `duenoId` | string | uid del dueño |
| `duenoNombre` | string | `"Alex_Xbox"` (copia del username, para no hacer otra consulta) |
| `duenoValoracion` | number | `4.9` (copia de la valoración del dueño; 0 = nuevo) |
| `imagenUrl` | string | URL de la carátula (opcional) |
| `caratula` | string | imagen incluida en la app: `"call"`, `"kart"`, `"halo"`… (vacío = logo) |
| `foto` | string | foto hecha al publicar: JPEG de 480 px como máximo, en Base64 (vacío = sin foto). Va en el documento porque Cloud Storage exige el plan de pago Blaze |
| `disponible` | boolean | `true` |
| `reservadoPor` | string o null | uid de quien lo reserva |
| `fechaPublicacion` | timestamp | |
| `ejemplo` | boolean | `true` en los tres juegos de ejemplo que sube Ajustes |

### `operaciones/{opId}` — alquileres, préstamos, intercambios y envíos
Solo la ven el dueño y el solicitante. La crea el solicitante con "Solicitar envío" en la ficha técnica, y los dos la siguen en la pantalla **Envíos**.

Cambios de estado: el dueño acepta o rechaza (`pendiente` → `aceptada` / `cancelada`), marca enviado (`enviada`) y, en alquiler y préstamo, marca devuelto (`devuelta`). El solicitante solo puede cancelar mientras está `pendiente`. Al aceptar, el juego pasa a `disponible: false`; al devolverse (o cancelar una aceptada), vuelve a `disponible: true`.

| Campo | Tipo | Valores / ejemplo |
|---|---|---|
| `juegoId` | string | |
| `juegoTitulo` | string | |
| `tipo` | string | `"alquiler"` · `"prestamo"` · `"intercambio"` |
| `duenoId` | string | uid |
| `duenoNombre` | string | `"Carlos_PS"` |
| `solicitanteId` | string | uid |
| `solicitanteNombre` | string | `"MarioDAM"` |
| `estado` | string | `"pendiente"` → `"aceptada"` → `"enviada"` → `"devuelta"` · o `"cancelada"` |
| `dias` | number | `5` (0 en intercambio) |
| `seguro` | boolean | seguro antirrotura |
| `precioTotal` | number | |
| `empresaEnvio` | string | `"Correos Express"`, `"SEUR"`… |
| `fechaRecogida` | string | `"12/12/2026"` (dd/MM/aaaa) |
| `direccionEntrega` | string | |
| `fechaCreacion` | timestamp | |

### `chats/{chatId}` y `chats/{chatId}/mensajes/{mensajeId}`
Solo los ven los dos participantes. Hay un chat por juego y por interesado: su id es `<juegoId>_<uidInteresado>`. Se abre con "Chat / Reservar" en la ficha técnica.

**Chat**

| Campo | Tipo | |
|---|---|---|
| `juegoId` | string | |
| `juegoTitulo` | string | |
| `juegoConsola` | string | `"PS5"` |
| `juegoTipo` | string | `"Alquiler"` · `"Préstamo"` · `"Intercambio"` |
| `duenoId` · `duenoNombre` | string | dueño del juego |
| `interesadoId` · `interesadoNombre` | string | quien abre el chat |
| `participantes` | array de string | `[uidDueno, uidInteresado]` |
| `ultimoMensaje` | string | para la lista de chats |
| `ultimoRemitenteId` | string | para poner "Tú:" delante |
| `fechaUltimoMensaje` | timestamp | para ordenar la lista |
| `reservado` | boolean | el interesado tiene el juego reservado |

**Mensaje**

| Campo | Tipo | |
|---|---|---|
| `remitenteId` | string | uid de quien lo envía |
| `texto` | string | |
| `fecha` | timestamp | |
| `tipo` | string | `"usuario"` · `"sistema"` (ej. "MarioDAM ha reservado el juego"). Los de sistema también llevan como `remitenteId` a quien hace la acción, porque las reglas lo exigen |

### `reportes/{reportadorUid}_{reportadoUid}` — reportes de usuarios

Un reporte abierto por persona y usuario reportado. Lo crea quien reporta y lo gestiona un administrador.

| Campo | Tipo | Descripción |
|---|---|---|
| `reportadorId` / `reportadorNombre` | string | Quién reporta |
| `reportadoId` / `reportadoNombre` | string | A quién se reporta |
| `motivo` | string | `estafa`, `no_devuelto`, `no_como_anuncio`, `acoso`, `inapropiado`, `suplantacion`, `spam` u `otro` |
| `descripcion` | string | Texto libre (máx. 500); obligatorio si el motivo es `otro` |
| `juegoId` / `juegoTitulo` | string | Juego desde el que se reportó (vacío si no aplica) |
| `chatId` | string | Chat desde el que se reportó (vacío si no aplica) |
| `estado` | string | `pendiente`, `en_revision`, `resuelto` o `descartado` |
| `fecha` | timestamp | Cuándo se envió |

Quien reporta solo ve el estado ("Pendiente", "En revisión" o "Revisado"). El reportado no lo ve nunca.

### `admins/{uid}` — administradores

Documento vacío (o con `nombre`) creado a mano en la consola de Firebase. Nadie puede crearlo desde la app.

Al resolver un reporte se añaden a `reportes/{id}`: `decision` (`descartado`, `aviso`, `juego_retirado`,
`suspension_7`, `suspension_30` o `expulsion`), `notaAdmin` (interna), `adminId` y `fechaResolucion`.

### Sanciones en `usuarios/{uid}`

| Campo | Tipo | Descripción |
|---|---|---|
| `aviso` | string | (Antiguo) mensaje del administrador en ventana emergente; ahora los avisos van al chat de moderación |
| `suspendidoHasta` | timestamp | Suspensión: hasta esa fecha no puede publicar, chatear, pedir juegos ni reportar |
| `baneado` | boolean | Expulsión permanente; sus juegos pasan a `disponible = false` |
| `motivoSancion` | string | Motivo que se le muestra al usuario |

Los avisos, juegos retirados, suspensiones y expulsiones se notifican en el chat de moderación
`chats/soporte_{uid}` (`tipo = "soporte"`, remitente `rulajuego`, nombre "Equipo de RulaJuego"):
aparece en los chats del usuario y solo el administrador puede escribir en él.

Solo un administrador puede escribir estos campos (salvo borrar `aviso`). Las reglas de Firestore
impiden escribir a una cuenta sancionada, y la app le muestra el motivo y cierra la sesión.

## Sesión en el móvil (SharedPreferences)

Archivo **`RulaJuegoPrefs`**. Lo rellena `LoginActivity` al registrarse o iniciar sesión:

| Clave | Tipo |
|---|---|
| `isLoggedIn` | boolean |
| `NOMBRE_USUARIO` | string (la usa la pantalla de inicio para el avatar) |
| `username`, `email`, `city`, `address` | string |

Para saber quién es el usuario actual en cualquier pantalla: `FirebaseAuth.getInstance().currentUser?.uid` (es `null` si es invitado).

## Ejemplo de uso en Kotlin

```kotlin
val db = FirebaseFirestore.getInstance()

// leer los juegos de alquiler de Xbox
db.collection("juegos")
    .whereEqualTo("modalidad", "alquiler")
    .whereEqualTo("plataforma", "Xbox")
    .get()
    .addOnSuccessListener { resultado ->
        for (doc in resultado) {
            val titulo = doc.getString("titulo")
        }
    }
```

> Si una consulta con dos `whereEqualTo` + `orderBy` da error, el Logcat trae un enlace para crear el índice en la consola: se pulsa y listo.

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

### `usuarios/{uid}/privado/perfil` — datos privados
Solo los ve y edita el propio usuario.

| Campo | Tipo | Ejemplo |
|---|---|---|
| `email` | string | `"mario@gmail.com"` |
| `direccion` | string | `"C/ Feria 12, Sevilla"` |
| `notificaciones` | boolean | `true` (pantalla de Ajustes) |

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
Solo la ven el dueño y el solicitante. La crea el solicitante (botón "Confirmar envío" de la ficha técnica).

| Campo | Tipo | Valores / ejemplo |
|---|---|---|
| `juegoId` | string | |
| `juegoTitulo` | string | |
| `tipo` | string | `"alquiler"` · `"prestamo"` · `"intercambio"` |
| `duenoId` | string | uid |
| `solicitanteId` | string | uid |
| `estado` | string | `"pendiente"` → `"aceptada"` → `"enviada"` → `"devuelta"` · o `"cancelada"` |
| `dias` | number | `5` |
| `seguro` | boolean | seguro antirrotura |
| `precioTotal` | number | |
| `empresaEnvio` | string | `"Correos Express"`, `"SEUR"`… |
| `fechaRecogida` | timestamp | |
| `direccionEntrega` | string | |
| `fechaCreacion` | timestamp | |

### `chats/{chatId}` y `chats/{chatId}/mensajes/{mensajeId}`
Solo los ven los dos participantes.

**Chat**

| Campo | Tipo | |
|---|---|---|
| `juegoId` | string | |
| `juegoTitulo` | string | |
| `participantes` | array de string | `[uidDueno, uidInteresado]` |
| `ultimoMensaje` | string | para la lista de chats |
| `fechaUltimoMensaje` | timestamp | para ordenar la lista |

**Mensaje**

| Campo | Tipo | |
|---|---|---|
| `remitenteId` | string | uid de quien lo envía |
| `texto` | string | |
| `fecha` | timestamp | |
| `tipo` | string | `"usuario"` · `"sistema"` (ej. "Has cancelado la reserva") |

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

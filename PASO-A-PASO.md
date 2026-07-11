# PASO A PASO — MALALA TV 6.0

## PARTE 1 — Subir todo a GitHub

1. Descomprime el ZIP.
2. Entra en la carpeta `MalalaTV-6.0-One-Zip`.
3. Selecciona TODO lo que está dentro:
   - `.github`
   - `android`
   - `server`
   - `README.md`
   - `PASO-A-PASO.md`
4. Súbelo a la raíz de tu repositorio.

La raíz del repositorio debe verse así:

```text
.github/
android/
server/
README.md
PASO-A-PASO.md
```

No subas una carpeta exterior que contenga todo dentro.

## PARTE 2 — Configurar la IP en Android

Abre:

```text
android/app/build.gradle.kts
```

Busca:

```kotlin
"http://TU_IP_VPS:3000"
```

Reemplázalo por tu IP real, por ejemplo:

```kotlin
"http://87.121.52.23:3000"
```

Guarda el archivo.

## PARTE 3 — Compilar APK

1. Abre tu repositorio en GitHub.
2. Entra en `Actions`.
3. Debe aparecer `Build Malala TV APK`.
4. Pulsa `Run workflow`.
5. Espera a que termine.
6. Abre la ejecución completada.
7. Descarga el artefacto `Malala-TV-6.0-debug`.

Dentro estará `app-debug.apk`.

## PARTE 4 — Instalar servidor en VPS

Sube la carpeta `server` al VPS.

Luego entra por SSH y ejecuta:

```bash
cd server
chmod +x install.sh
./install.sh
```

La primera vez creará `.env`.

Después:

```bash
nano .env
```

Cambia:

```env
PUBLIC_BASE_URL=http://TU_IP_VPS:3000
JWT_SECRET=UNA_CLAVE_MUY_LARGA
PLAYBACK_SECRET=OTRA_CLAVE_MUY_LARGA
MASTER_PASSWORD=TU_CLAVE_MASTER
```

Guarda y ejecuta otra vez:

```bash
./install.sh
```

## PARTE 5 — Abrir panel

Abre:

```text
http://TU_IP_VPS:3000
```

Entra con:

```text
Usuario: admin
Contraseña: la que pusiste en MASTER_PASSWORD
```

Después:

1. Guarda el servidor Xtream.
2. Guarda el usuario Xtream.
3. Guarda la contraseña Xtream.
4. Pulsa `Sincronizar catálogo`.
5. Crea un usuario.
6. Instala el APK.
7. Inicia sesión con ese usuario.

## Comprobación rápida

Abre:

```text
http://TU_IP_VPS:3000/api/health
```

Debe responder:

```json
{"ok":true,"version":"6.0.0","mode":"direct-ip"}
```

## Importante

Esta versión usa HTTP por IP directa. Funciona bien para pruebas y uso privado, pero HTTPS es recomendable para producción.

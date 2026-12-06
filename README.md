# Android Camera Lab

Laboratorio visible y consentido para probar CameraX y transferir manualmente una foto desde un Android propio a un PC dentro de la misma red local.

## 1. Compilar con GitHub

1. Crea un repositorio GitHub llamado `Android-Camera-Lab`.
2. Sube el contenido completo de esta carpeta a la raíz del repositorio.
3. Abre **Actions** y espera a que termine **Build Android APK**.
4. En la ejecución completada, descarga el artefacto `CameraLab-debug-apk`.
5. Extrae `app-debug.apk` e instálalo en tu teléfono de pruebas.

El workflow compila una versión debug. No es una publicación firmada para Play Store.

## 2. Iniciar el receptor en Windows

Instala Python 3 si aún no lo tienes. Abre PowerShell en la carpeta `server`.

Crea un token privado para esta prueba y ejecútalo:

```powershell
$env:CAMERA_LAB_TOKEN = "pon-aqui-un-token-largo-y-privado"
python server.py
```

Permite Python en el firewall de Windows para redes privadas si Windows lo pregunta. Mantén el PC y el teléfono en la misma Wi-Fi.

Para encontrar la IP local del PC:

```powershell
ipconfig
```

Busca la dirección IPv4 de tu adaptador Wi-Fi, por ejemplo `192.168.1.100`.

## 3. Configurar la app

En la app introduce:

- URL: `http://IP-DEL-PC:8000/upload`
- Token: el mismo valor de `CAMERA_LAB_TOKEN`

Acepta el permiso de cámara. Pulsa **Tomar fotografía** y luego **Enviar fotografía al PC**. El envío es manual y visible.

Las imágenes recibidas se guardan en `server/received/`.

## Seguridad y límites

- Diseñado para un teléfono propio y una red local de confianza.
- No funciona en segundo plano ni captura automáticamente.
- No oculta su actividad ni evita los permisos de Android.
- El servidor solo acepta JPEG, requiere token y limita el tamaño a 12 MB.
- HTTP se usa únicamente para el laboratorio LAN. No expongas el puerto 8000 a Internet ni configures port forwarding.
- Cambia el token de ejemplo antes de iniciar el servidor.

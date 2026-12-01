# AlertaVial — Plataforma Ciudadana de Monitoreo Urbano

Aplicación móvil nativa para Android desarrollada en Java que permite a los vecinos georreferenciar, documentar y reportar problemas de infraestructura vial (baches, aceras hundidas, luminarias apagadas o señalética dañada), conectando los avisos en tiempo real con la gestión municipal y operando con respaldo offline.

## Arquitectura y Tecnologías Utilizadas
* **Lenguaje y SDK:** Java 11, Android SDK 36 (mínimo API 24).
* **Interfaz de Usuario:** Material Design Components, `ConstraintLayout`, `CardView`, `RecyclerView`, `TableLayout` y vectores personalizados.
* **Autenticación y Nube:** Firebase Authentication (Email/Password) y Cloud Firestore (`alertas_viales`) con sincronización en tiempo real mediante `addSnapshotListener`.
* **Persistencia Local (Offline):** SQLite nativo (`AdminSQLiteOpenHelper`) para almacenar, editar, eliminar y sincronizar borradores sin conexión a Internet.
* **Geolocalización y Mapas:** Google Play Services (`FusedLocationProviderClient` de alta precisión), `Geocoder` inverso para detección automática de comuna y librería `osmdroid` conectada a ArcGIS World Street Map.
* **Sensores y Multimedia:** Acelerómetro (`Sensor.TYPE_ACCELEROMETER`) para apertura rápida por agitación, captura desde Cámara/Galería con compresión Base64 y reproducción de alerta sonora preventiva con `MediaPlayer`.

## Estructura de Pantallas (5 Activities)
1. **`LoginActivity`:** Registro e inicio de sesión de usuarios vecinales con validación de credenciales.
2. **`MainActivity`:** Mapa interactivo en vivo, botón de centrado GPS, contadores de estado municipal, listado de alertas y detector de agitación.
3. **`CrearReporteActivity`:** Formulario con categoría, urgencia (`RatingBar`), captura fotográfica o modo solo texto, notificación municipal y guardado local SQLite.
4. **`DetalleAlertaActivity`:** Visualización completa del reporte, alerta sonora preventiva, envío de oficio por correo, llamada a emergencias, apertura en Maps, compartir y edición/eliminación protegida por autor.
5. **`BorradoresSQLiteActivity`:** Gestión CRUD completa de reportes almacenados localmente y publicación diferida en Firestore.

## Capturas de la Aplicación en Ejecución

|        Inicio de Sesión         |    Mapa GPS en Tiempo Real    |
|:-------------------------------:|:-----------------------------:|
| ![Login](capturas/1_login.jpeg) | ![Mapa](capturas/2_mapa.jpeg) |

|         Creación de Reporte         |             Detalle y Gestión              |
|:-----------------------------------:|:------------------------------------------:|
| ![Reporte](capturas/3_reporte.jpeg) | ![Detalle](capturas/4_detalle_sqlite.jpeg) |
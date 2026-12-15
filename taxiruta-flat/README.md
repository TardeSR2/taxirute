# TaxiRuta 0.1.0
Cotizador sin conexión con el tabulador de Xalapa. Sin mapa, GPS ni rutas todavía.

## Obtener el APK
1. Suba el contenido de esta carpeta (incluida `.github`) a un repositorio de GitHub.
2. Pestaña Actions, flujo APK: al terminar, descargue `taxiruta-apk`.
3. Copie el APK al teléfono y permita instalar desde esa fuente.

Requiere Android 8 o superior. También puede abrirse en Android Studio. No usa variables de entorno.
El APK de depuración puede requerir desinstalar la versión anterior antes de actualizar.

## Cambiar tarifas o destinos
Edite `app/src/main/assets/tarifas.txt`. Ponga `si` en un destino solo tras verificarlo con el mapa oficial.
El historial de versiones del repositorio sirve de respaldo y permite restaurar un tarifario anterior.

# TaxiRuta 0.1.0

App para taxistas de Xalapa, Veracruz: cotizador con el tabulador oficial, mapa OpenStreetMap (osmdroid), ubicación GPS del taxista, marcadores de origen/destino, polilínea de ruta, estimación de distancia/tiempo y rentabilidad.

Inspirada en la navegación de Waze pero original (sin copiar código, identidad gráfica, marcas ni interfaces de Waze).

## Funcionalidades
- Cotizador offline con tarifario de Xalapa (P1=47, P2=53, P3=60, P4=90 pesos)
- Búsqueda de destinos con autocompletado y coincidencia sin acentos
- Mapa de Xalapa centrado en 19.5438, -96.9102 con capa OpenStreetMap
- Ubicación actual del taxista (GPS + MyLocationNewOverlay)
- Marcador de origen (tu ubicación) y marcador de destino
- Polilínea de ruta entre origen y destino
- Resumen: distancia (Haversine), tiempo estimado, tiempo por tráfico, costo de combustible, ingreso por hora, ganancia operativa
- Tarifa oficial (perímetro) vs precio sugerido; aviso si se excede el tabulador
- Tres rutas alternativas estimadas (Más rápida, Más corta, Más económica)

## Obtener el APK
1. Suba el contenido de esta carpeta (incluida `.github`) a un repositorio de GitHub.
2. Pestaña Actions, flujo APK: al terminar, descargue `taxiruta-apk`.
3. Copie el APK al teléfono y permita instalar desde esa fuente.

Requiere Android 8 o superior. También puede abrirse en Android Studio. No usa variables de entorno.
El APK de depuración puede requerir desinstalar la versión anterior antes de actualizar.

## Cambiar tarifas o destinos
Edite `app/src/main/assets/tarifas.txt`. Ponga `si` en un destino solo tras verificarlo con el mapa oficial.
El historial de versiones del repositorio sirve de respaldo y permite restaurar un tarifario anterior.

## Estructura
- `app/src/main/java/mx/taxiruta/MainActivity.kt` — UI cotizador + mapa (Jetpack Compose)
- `app/src/main/java/mx/taxiruta/Mapa.kt` — mapa OSM, GPS, marcadores, polilínea de ruta
- `tarifa/src/main/kotlin/Tarifa.kt` — motor de tarifas (distancia Haversine, tiempo, rentabilidad)
- `app/src/main/assets/tarifas.txt` — tarifario y destinos de Xalapa
- `.github/workflows/apk.yml` — CI que genera el APK

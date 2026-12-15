# TaxiRuta 0.2.0

App para taxistas de Xalapa, Veracruz con interfaz tipo Uber: mapa full-screen, estados del conductor (Disponible / Aceptado / En curso / Finalizado), marcador del taxista, pasajero y destino, polilínea de ruta, y cotizador con el tabulador oficial.

Inspirada en apps de ride-hailing pero original (sin copiar código, identidad gráfica, marcas ni interfaces de terceros).

## Funcionalidades
- Mapa MapLibre + OpenFreeMap centrado en Xalapa (19.5438, -96.9102)
- Ubicación actual del taxista (GPS + LocationComponent)
- Marcadores: taxista (azul), pasajero/recogida (verde), destino (rojo)
- Polilínea de ruta entre origen y destino
- Flujo de conductor:
  - Disponible → buscar pasajeros / establecer destino personal
  - Aceptado → camino a recoger al pasajero
  - En curso → pasajero a bordo, camino al destino
  - Finalizado → ganancia del viaje
- Cotizador offline con tarifario de Xalapa (P1=47, P2=53, P3=60, P4=90 pesos)
- Tarifa oficial (perímetro) vs precio sugerido (+15% margen); distancia y tiempo estimados
- 24 destinos con coordenadas verificadas

## Obtener el APK
1. Suba el contenido de esta carpeta (incluida `.github`) a un repositorio de GitHub.
2. Pestaña Actions, flujo APK: al terminar, descargue `taxiruta-apk`.
3. Copie el APK al teléfono y permita instalar desde esa fuente.

Requiere Android 8 o superior. También puede abrirse en Android Studio. No usa variables de entorno.
El APK de depuración puede requerir desinstalar la versión anterior antes de actualizar.

## Cambiar tarifas o destinos
Edite `app/src/main/assets/tarifas.txt`. Formato:
```
V;2025-07-22;Gaceta Oficial de Veracruz
P;1;47
P;2;53
P;3;60
P;4;90
D;Nombre;perímetro;si;lat;lon
```
Ponga `si` en un destino solo tras verificarlo con el mapa oficial.

## Estructura
- `app/src/main/java/mx/taxiruta/MainActivity.kt` — UI tipo Uber + 4 estados del conductor + mapa MapLibre
- `app/src/main/java/mx/taxiruta/Viaje.kt` — modelo de estados del conductor y viaje
- `tarifa/src/main/kotlin/Tarifa.kt` — motor de tarifas (distancia Haversine, tiempo, rentabilidad)
- `tarifa/src/main/kotlin/Indicaciones.kt` — instrucciones de navegación en español
- `app/src/main/assets/tarifas.txt` — tarifario y destinos de Xalapa con coordenadas
- `.github/workflows/apk.yml` — CI que genera el APK con Gradle 8.10.2
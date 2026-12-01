# CLAUDE_MEMORY
_Última actualización: 2026-07-13_

## Proyecto
- **Nombre**: SynapseAR
- **Stack**: Android / Kotlin + ViewBinding + Navigation Component
- **Ruta local**: `C:\Users\rodolfo.diaz\AndroidStudioProjects\SynapseAR`
- **applicationId**: `com.quantixlabs.synapsear`
- **Objetivo**: App orientación de antenas con guía AR, base de datos global de satélites, modo offline

## Estado actual (2026-07-13)
- **Última tarea**: Implementado TODO en `data_extraction_rules.xml` — reglas de backup para `synapse_prefs`
- **versionCode en Play**: 9 / versionName 1.0.7
- **PR abierto**: backup rules → rama `claude/todo-implementation-kmsTV` → master

## Pendiente para publicar
1. Fotografiar app real en dispositivo (sin cable USB) para screenshots Play Store
2. Setear `TESTING_MODE = false` en ProManager.kt antes de release público
3. Crear producto in-app `synapse_ar_pro` (PAGO ÚNICO $9.99) en Play Console si no existe
4. Build release AAB (versionCode=10): `$env:JAVA_HOME="C:\jdk17\jdk-17.0.14+7"; .\gradlew bundleRelease`
5. Política de privacidad: https://marti200811.github.io/SynapseAR/privacy.html ✓ (ya hosteada)
6. Mergear PR de backup rules cuando esté aprobado

## v23 (1.5.1), 2026-11-27
- Nombre en pantalla: "Orientar Antena" (es/pt) y "Antenna Aim" (en), igual que la ficha de Play y la compra Pro.
- Satélites gratis nuevos: "Intelsat 31 (DirecTV Sur)" en 95°O y "SKY México 1" en 78,8°O. Amazonas 3 y 5 dicen "Claro TV".
- JDK que anda: `C:\Program Files\Android\Android Studio\jbr` (la ruta "Android Studio1" ya no existe).

## v24 (1.6.0), 2026-12-01
- Calculadora de enlace (zona de Fresnel) en el panel del Mapa, botón "📶 Zona de Fresnel del enlace", visible con objetivo. Código en `link/LinkCalc.kt` (cálculo puro, con tests) y `link/LinkCalcDialog.kt`.
- Calcula F1, curvatura con factor k, despeje en el peor punto, cuánto subir las antenas para el 60%, pérdida en espacio libre y tilt. Sin perfil de terreno (no hay DEM offline): suelo recto entre cotas + altura de árboles + obstáculo puntual opcional.
- Pedido de Jeremías Palazzesi (consultor MikroTik, Rosario), que respondió al mailing.

## Decisiones arquitecturales clave
- OrientationManager: NO modificar (alpha=0.20, dual-matrix, 30Hz) — cualquier cambio rompe la brújula
- CompassView: diseño "aro rotante + aguja fija" (aro rota con azimut, aguja siempre apunta arriba)
- Material3 BottomNav: `itemIconTintList = null` en código + `setIcon()` por tab (XML `@null` solo no funciona)
- Brújula: siempre probar sin cable USB (el cable interfiere con el magnetómetro)
- MapFragment/ArFragment: usan `sharedVm.target` como fuente de verdad para líneas/overlays
- `synapse_prefs` (SharedPreferences): único archivo de datos del usuario — preferencias, tema, historial, favoritos, caché Pro

## Convenciones
- Idioma del proyecto: español; respuestas de Claude: español, concisas
- JDK para compilar CLI: `$env:JAVA_HOME="C:\jdk17\jdk-17.0.14+7"` (o Android Studio JBR en `C:\Program Files\Android\Android Studio1\jbr`)
- ADB dispositivo: ZY32LK2337 (Motorola G15)
- Plan Claude: Pro — límite de tokens compartido entre Code y claude.ai

<p align="center">
  <img src="app/src/main/res/drawable/title_banner.png" alt="BB+ ModLoader" width="480">
</p>

<p align="center">
  Un launcher y cargador de mods externo y de código abierto para el port no oficial de <strong>Baldi's Basics Plus</strong> en Android (<code>bbp.android.port</code>), inspirado en proyectos como <em>Starlight</em> y <em>Geode</em>.
</p>

> ⚠️ **Aviso importante:** Este proyecto **no incluye** archivos, recursos ni código del juego original. Para utilizar **BB+ ModLoader**, debes tener instalado previamente el juego base por tu cuenta.

---

## ✨ Características principales (Planificadas y en desarrollo)
* **Sin modificar el APK original:** Ejecuta el juego base desde un entorno independiente sin alterar ni dañar la instalación original.
* **Perfiles de mods independientes:** Crea y administra múltiples perfiles con sus propias configuraciones de mods activados o desactivados.
* **Importación única de progreso (*One-Time Save Import*):** Importa tu partida guardada limpia la primera vez que inicias un perfil y congela la sincronización para evitar que los mods corrompan tu progreso original.
* **Index de mods integrado:** Explora, descarga e instala mods creados por la comunidad directamente desde la aplicación.
* **Compatibilidad universal:** Soporte pensado para dispositivos `arm64-v8a` y `armeabi-v7a`.

---

## 📋 Requisitos
1. Dispositivo con **Android 8.0 (API 26)** o superior.
2. Tener instalado el port de **Baldi's Basics Plus** para Android con el nombre de paquete exacto:
   ```text
   bbp.android.port
   ```
   *(Puedes encontrarlo en la [página oficial del port en itch.io](https://chenqingmua.itch.io/0147)).*

---

## ⚠️ Compatibilidad de Mods
Debido a que la versión de Android está compilada bajo **IL2CPP** en lugar de Mono:

* **❌ No compatible:** Mods de PC descargados de GameBanana compilados para **BepInEx 5** (`.dll`) o AssetBundles exclusivos de Windows.
* **✅ Compatible:** Mods creados o porteados específicamente para el formato nativo de **BB+ ModLoader**.

---

## 🚀 Estado del Proyecto
* **Fase 1:** Estructura base del launcher, detección del paquete `bbp.android.port`, alerta de juego faltante y sistema inicial de perfiles.
* **Fase 2:** Importación de partidas guardadas mediante *Storage Access Framework (SAF)* y gestor visual de mods locales.
* **Fase 3:** Motor de virtualización e inyección nativa (`libbaldiloader.so`) para ejecutar mods en tiempo real.
* **Fase 4:** Conexión con el **Index** oficial de mods en GitHub y página web en Netlify.

---

## 🤝 Contribuciones y Código Abierto
Este repositorio es de código abierto. Si deseas reportar un error, sugerir una mejora o compartir mods compatibles cuando el cargador esté listo, puedes abrir un **Issue** o enviar un **Pull Request**.

---

## ⚖️ Créditos y Descargo de Responsabilidad
* **Baldi's Basics Plus** es propiedad intelectual de **Basically, Games! (mystman12)**.
* **BB+ ModLoader** es un proyecto independiente hecho por fans sin fines de lucro y no está afiliado ni respaldado por Basically, Games!.

<p align="center">
  <img src="app/src/main/res/drawable/title_banner.png" alt="BB+ ModLoader" width="480">
</p>

<p align="center">
  An external, open-source launcher and mod loader for the unofficial <strong>Baldi's Basics Plus</strong> Android port (<code>bbp.android.port</code>), inspired by projects like <em>Starlight</em> and <em>Geode</em>.
</p>

> ⚠️ **Important Notice:** This project **does not include** any original game files, assets, or source code. To use **BB+ ModLoader**, you must already have the base game installed on your device.

---

## ✨ Key Features (Planned & In Development)
* **No APK Modification:** Launches the base game inside an isolated environment without altering or corrupting the original installation.
* **Independent Mod Profiles:** Create and manage multiple profiles, each with its own enabled or disabled `.bbpaml` mod list.
* **One-Time Save Import:** Imports your clean save progress the first time you launch a profile and freezes synchronization afterward so mods never corrupt your original save data.
* **Built-in Mod Index:** Browse, download, and install community-made `.bbpaml` mods directly inside the app.
* **Universal Compatibility:** Built for both `arm64-v8a` and `armeabi-v7a` Android devices.

---

## 📋 Requirements
1. A device running **Android 8.0 (API 26)** or higher.
2. The unofficial **Baldi's Basics Plus** Android port installed with the exact package name:
   ```text
   bbp.android.port
   ```
   *(Available on the [official port page on itch.io](https://chenqingmua.itch.io/0147)).*

---

## ⚠️ Mod Compatibility
Because the Android port is compiled with **IL2CPP** instead of Mono:

* **❌ Not Compatible:** PC mods downloaded from GameBanana compiled for **BepInEx 5** (`.dll`) or Windows-exclusive AssetBundles.
* **✅ Compatible:** Mods built or ported specifically for **BB+ ModLoader** (`.bbpaml` format).

---

## 🚀 Project Roadmap
* **Phase 1:** Core launcher structure, `bbp.android.port` package detection, missing-game alert, and basic profile system.
* **Phase 2:** One-time save import via *Storage Access Framework (SAF)*, visual `.bbpaml` mod manager, and live GitHub Index & News tabs.
* **Phase 3:** Sandboxed execution and native C++ injection engine (`libbbpaml.so`) to run mods in real time.
* **Phase 4:** Official web portal hosted on Netlify and expanded modding API.

---

## 🤝 Contributing & Open Source
This repository is open source. If you want to report a bug, suggest a feature, or submit compatible `.bbpaml` mods to the Index, feel free to open an **Issue** or reach out via our official community channels.

---

## ⚖️ Credits & Disclaimer
* **Baldi's Basics Plus** is the intellectual property of **Basically, Games! (mystman12)**.
* **BB+ ModLoader** is an independent, non-profit fan project and is not affiliated with or endorsed by Basically, Games!.

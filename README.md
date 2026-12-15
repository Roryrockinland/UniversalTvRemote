<p align="center">
  <img alt="Universal TV Remote Banner" width="100%" src="https://github.com/user-attachments/assets/aa56e8df-7c50-4326-9b28-317d77a5fa2e" />
</p>

<h1 align="center">📺 Universal TV Remote</h1>
<p align="center">
  <strong>Zero-Bloat • 100% Ad-Free • Multi-Protocol Control • Ultra-Lightweight Android Remote</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-5.0%20--%2015%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android Support">
  <img src="https://img.shields.io/badge/Size-%3C%20250%20KB-7C3AED?style=for-the-badge&logo=android" alt="APK Size">
  <img src="https://img.shields.io/badge/Ads-100%25%20Free-10B981?style=for-the-badge" alt="Ads Free">
  <img src="https://img.shields.io/badge/Built%20By-RORYROCKINLAND-C084FC?style=for-the-badge&logo=instagram&logoColor=white" alt="Author">
</p>

---

## ✨ Overview

Tired of third-party TV remote apps on the Play Store that are bloated with intrusive ads, video pop-ups, and slow response times?

**Universal TV Remote** is a native, ultra-lightweight Android remote application built with a single goal: **blazing-fast, uncompromised, ad-free control** for every TV in your household. Encased in a deep, high-contrast **Obsidian Purple** aesthetic featuring a neon-glowing circular D-Pad, a real-time typing keyboard, and zero third-party dependencies, this application weighs **less than 250 KB** while executing instantaneous network and infrared commands.

---

## 🚀 Key Features

- 🔋 **Zero Ads, Zero Bloat:** No analytics, no ad SDKs, no tracking. Starts up instantly in milliseconds.
- ⚡ **Multi-Protocol & Universal Support:**
  - **Samsung TV (Tizen):** Direct WebSocket command pipeline on port `8001`/`8002`.
  - **LG TV (webOS):** Full SSAP WebSocket integration with on-screen pairing prompts.
  - **Android TV / Google TV:** Fast local network control (Sony, TCL, Xiaomi, Coocaa, Polytron, Sharp).
  - **Roku TV:** Native HTTP External Control Protocol (ECP).
  - **Infrared (IR Blaster):** Universal fallback for older or non-smart TVs using 38kHz NEC pulse transmission.
- 🔍 **Wi-Fi Auto-Discovery:** Instant SSDP scanning to detect and bind to your Smart TV automatically.
- ⌨ **Real-Time Virtual Keyboard:** Type directly from your Android phone's keyboard (Gboard, SwiftKey, etc.) to search movies, browse YouTube, or input Wi-Fi passwords on your TV.
- 🎛 **Stationary Neon D-Pad:** Tactile, luminous navigation with immediate haptic response.
- 📱 **Universal Compatibility:** Optimized for Android 5.0 (Lollipop) all the way up to Android 15+.

---

## 🎨 Interface Preview

- **Theme:** Ultra-dark **Obsidian Purple** (`#030207` background) optimized for AMOLED power savings.
- **D-Pad:** Circular neon navigation with stationary touch highlights.
- **Brand Signature:** Sleek glowing [RORYROCKINLAND](https://www.instagram.com/roryrockinland/) neon badge linking directly to creator profile.

---

## 🛠 Project Architecture
```text
Built using native Android APIs without heavy third-party networking libraries:
UniversalTvRemote/
├── .github/workflows/
│   └── build-apk.yml          # GitHub Actions cloud build script
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml # Network & IR hardware permissions
│   │   ├── java/com/example/tvremote/
│   │   │   └── MainActivity.kt # Multi-protocol TV control & UI logic
│   │   └── res/
│   │       ├── drawable/       # Vector SVG remote icons & ripple backgrounds
│   │       ├── layout/
│   │       │   └── activity_main.xml # Responsive Obsidian Purple UI layout
│   │       └── values/
│   │           ├── colors.xml  # Neon purple color scheme palette
│   │           └── themes.xml  # Material borderless immersion theme
├── build.gradle.kts
└── settings.gradle.kts
```
## 🤝 Support & Contribution

Created with passion by **Arfebta Rory Prayana** (**RORYROCKINLAND**).

Feel free to open an issue or pull request if you want to add new TV models, custom macros, or UI widgets!

- 📸 Instagram: [@roryrockinland](https://www.instagram.com/roryrockinland/)
- 📧 Contact: roryrockinland@gmail.com

---
<p align="center">
  <sub>Licensed under the MIT License. Built for privacy, speed, and clean open-source utility.</sub>
</p>

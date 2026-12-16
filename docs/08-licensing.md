# 08 - Licensing, Distribution, and Legal Notes

> This is an engineering summary, not legal advice. Get a lawyer to review before a public release.

## 1. License matrix

| Component | License | How we use it | Obligations / notes |
|---|---|---|---|
| AstraDeck Android app | GPL-3.0 | Original code | Source offer; GPL notices |
| AstraDeck desktop companion | GPL-3.0 | Original code; communicates over ADB/HTTP | May be relicensed later with contributor agreement; otherwise GPL applies |
| PRoot | GPL-2.0-or-later | Bundled executable | Provide source, license, build scripts; GPL compatibility review |
| Wine | LGPL-2.1-or-later | Bundled runtime | Dynamic linking, source offer, relink rights, notices |
| Proton | LGPL-2.1-or-later (plus component licenses) | Optional v2 runtime | Verify the exact Proton release's `LICENSE` and component notices |
| Box64 | MIT | Bundled executable | Preserve copyright/license |
| FEX-Emu | MIT | Optional v2 | Preserve copyright/license |
| DXVK | zlib | Bundled DLLs | Preserve notice; no warranty |
| VKD3D-Proton | LGPL-2.1 | Bundled DLLs | Source offer, relink rights |
| Mesa / Turnip / Zink | MIT | Bundled driver packs | Preserve copyright/license; source URL |
| Vulkan Loader | Apache-2.0 | Bundled | NOTICE file |
| Termux:X11 | GPL-3.0 | Optional spike; not shipped in v1 if replaced | Source offer if shipped |
| WireGuard Android tunnel | Apache-2.0 | Embedded library | NOTICE, patent grant |
| hev-socks5-tunnel | MIT | Embedded native library | Preserve notice |
| AndroidX / Compose | Apache-2.0 | App | NOTICE |
| Tauri | MIT/Apache-2.0 | Desktop | NOTICE |
| Debian rootfs packages | Various DFSG licenses | Bundled rootfs | Include package copyright files; avoid non-free |
| Game art / metadata | User or provider terms | Library display | Do not redistribute art without permission |

### 1.1 GPL-3.0 for the Android app

Why GPL-3.0:

- PRoot is GPL-2.0-or-later; shipping it in the APK and integrating it tightly is simplest under GPL.
- Termux:X11 (if used) is GPL-3.0.
- The Android homebrew ecosystem is comfortable with GPL; DroidDeck is GPL-3.0.
- F-Droid distribution requires a free license.

Consequences:

- Publish complete corresponding source for the app and the bundled GPL components.
- Provide build scripts and patches.
- Do not add proprietary libraries that are incompatible with GPL.
- The desktop companion can be a separate work if it communicates at arm's length over ADB/HTTP; confirm with counsel.

If the product must be closed-source, the alternative is a permissive app that downloads PRoot/Termux:X11 as separate components and integrates only through process boundaries, with legal review. This is riskier and may still trigger GPL obligations.

### 1.2 LGPL obligations for Wine/VKD3D

- Dynamically link where possible.
- Provide the source for the LGPL components and any modifications.
- Allow the user to replace/relink the LGPL library (document how, or provide object files if static linking).
- Include license texts and notices in the app and in the runtime pack.

### 1.3 MIT/Apache/zlib

- Preserve copyright and license notices.
- Include a NOTICE file for Apache-2.0 components.
- No copyleft obligation, but attribution is required.

## 2. Distribution

### 2.1 Recommended channels

| Channel | Use | Notes |
|---|---|---|
| GitHub Releases | Primary APK, runtime packs, desktop installers | Signed artifacts, release notes, source tags |
| F-Droid | Android app | Requires fully free build, no proprietary blobs; good fit for GPL |
| Project website | Downloads and docs | Mirror GitHub; verify hashes |
| Google Play | **Not planned for v1** | Policy risk: downloading executable code, emulation, all-files access, VPN |

### 2.2 Why not Play Store

- Google Play's policies restrict apps that download executable code (Wine, drivers, runtime) outside the store.
- `MANAGE_EXTERNAL_STORAGE` is restricted.
- `VpnService` apps face additional review.
- Emulation/game compatibility apps are scrutinized.
- Sideloading is normal for this audience; F-Droid provides a trusted alternative.

If Play distribution is required later, ship a limited "library/remote" app without the runtime, or use Play Asset Delivery for static assets and a separate runtime app; legal/policy review is mandatory.

### 2.3 Updates

- Sign update manifests with an offline Ed25519 key.
- Publish SHA-256 hashes and signatures.
- Support stable and beta channels.
- Keep a rollback path.
- Never auto-install an unsigned runtime or driver pack.

## 3. Trademarks

- "Steam", "SteamOS", "Steam Deck", "Valve", and the Steam logo are trademarks of Valve Corporation. Do not use them in the product name, icon, or marketing in a way that implies endorsement.
- "SteamOS-inspired" is a descriptive phrase; use it carefully in documentation, not as a brand.
- Do not use Valve fonts, icons, sounds, UI artwork, or store art.
- "Qualcomm", "Snapdragon", and "Adreno" are trademarks of Qualcomm. Use nominative references only ("optimized for Adreno 740").
- "Android" is a trademark of Google. Follow the Android brand guidelines.
- "DroidDeck" and "Winlator" are project names; do not imply affiliation.

## 4. Game content and DRM

- Do not bundle games, ROMs, BIOS files, keys, or store accounts.
- Users must supply their own legally acquired content.
- Do not include DRM circumvention tools or instructions.
- Steam/Epic/GOG integration, if added, must use official APIs and respect their terms.
- Anti-cheat: kernel-level anti-cheat will not work; online games may ban users. State this clearly.
- Emulator BIOS files: require the user to provide them; do not download.

## 5. Privacy

- No account required.
- No telemetry by default.
- Optional crash reports: show exactly what is collected, allow review, redact secrets and paths.
- Tunnel keys and credentials stay on-device or on the user's desktop.
- The desktop sync API binds to localhost and requires a token.
- Provide a privacy policy even for a local-first app; app stores and F-Droid may require one.

## 6. Security disclosures

- Publish a security contact and a disclosure policy.
- Do not ship debug builds with `run-as` enabled to production.
- Sign release builds; protect keys offline.
- Warn that PRoot/Wine is not a security sandbox.
- Treat game executables as untrusted; offer an isolated storage mode.

## 7. Export and encryption

WireGuard and TLS use cryptography. Open-source cryptographic software is generally exportable under license exceptions, but notify users and comply with local law. This is not legal advice.

## 8. Release checklist

- [ ] All third-party licenses included in the app's Licenses screen.
- [ ] Source offer and build scripts published for GPL/LGPL components.
- [ ] No Valve/Qualcomm/Google assets used without permission.
- [ ] No games, ROMs, or BIOS files bundled.
- [ ] Signed manifests and artifacts.
- [ ] Privacy policy and security contact.
- [ ] F-Droid metadata and reproducible build notes.
- [ ] Legal review completed.

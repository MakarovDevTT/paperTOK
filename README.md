# paperTOK (paper tiktok)

Module embedded into TikTok (LSPatch embed mode) that adds a PaperTOK settings screen. The repo holds module
code only, no TikTok code: the patch script takes an APK you supply and writes the patched one to `out\`.

## State

| Part | State |
|---|---|
| Region hooks, layer 1 (`TelephonyManager` country getters) | written, **not compiled, not tested on device** |
| Region hooks, layer 2 (TikTok-internal fields) | **gated**: class/method unknown |
| Server side (IP, account region) | not solvable by hooks, VPN/proxy needed |
| PaperTOK screen: styles Paper (classic) / Liquid glass / Material 3, accent color (presets + hex) | written, **not compiled, not seen on device**. Glass blur needs Android 12+, unverified |
| Anti burn-in (content shifts up to 2 dp each minute) | written, **not tested**. Applies to all TikTok screens |
| Entry: three-finger tap on any TikTok screen | written, **not tested** |
| Entry: chip on TikTok's settings screen | **gated**: `Config.SETTINGS_ACTIVITY_CLASS` unset |
| Native row in TikTok's settings list | not started: needs the settings screen's row classes |
| Top / bottom / side panel customization | **not started**: needs TikTok's navigation view classes |
| Styles and accent applied to TikTok's own UI (not only the PaperTOK screen) | **not started**: same reason |

Unconfirmed: TikTok package names, Xposed API repo availability, LSPatch CLI flags, Gradle plugin versions.

## Build (Windows, first time)

1. Install **Android Studio**, `File > Open` this folder, wait for Gradle sync.
2. Terminal tab inside Android Studio: `gradlew.bat assembleDebug`
   (no wrapper in the repo; Android Studio creates it on sync, or use `Build > Make Project`).
3. Module APK: `app\build\outputs\apk\debug\app-debug.apk`.

## Embed into TikTok

1. Download `lspatch.jar` from the LSPatch releases page.
2. PowerShell in this folder:
   `.\tools\patch.ps1 -Tiktok C:\path\tiktok.apk -LsPatch C:\path\lspatch.jar`
3. Install the APK from `out\` (uninstall the original first: the signature changes, so no in-place update).
4. Open TikTok, three-finger tap on any screen: the PaperTOK screen opens.

## Finding the settings screen (`SETTINGS_ACTIVITY_CLASS`)

1. Open the TikTok APK in **jadx-gui**.
2. Text search the visible title of the settings page as it appears in the app language (strings.xml in the
   resources tab), follow its resource id to the Activity/Fragment that uses it.
3. Put the Activity class name in `Config.SETTINGS_ACTIVITY_CLASS`, with the TikTok version noted next to it.
4. Note how its rows are drawn (RecyclerView adapter or plain views).

## Finding the navigation panels (for panel customization and theming TikTok's UI)

1. jadx: find the bottom tab bar (search the tab labels: Home, Friends, Inbox, Profile, as in strings.xml), note
   the view class that draws the tabs and the layout xml that holds it.
2. Same for the top tab row (Following / For You) and the side action column (like/comment/share buttons).
3. Record class names and layout ids per TikTok version.

## Finding layer 2 (TikTok internal region)

1. jadx text search: `region`, `sys_region`, `carrier_region`, `op_region`.
2. Follow each hit to the method that returns the string; confirm in the LSPosed/Xposed log that it returns your
   real region.
3. Put class and method in `TikTokHooks.REGION_PROVIDER_CLASS` / `REGION_PROVIDER_METHOD`.

## Logo

The launcher icon PNG is not in the repo yet: add the logo as `docs/logo.png` (and, if wanted, as
`app/src/main/res/mipmap-xxxhdpi/ic_launcher.png` plus `android:icon="@mipmap/ic_launcher"` in the manifest).

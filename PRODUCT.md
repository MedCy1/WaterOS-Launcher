# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Two audiences, one design. First, the owner and their household: a Fire TV Stick 4K Max in the living room, used mostly in the evening under low light, driven only by the remote (D-pad, select, back, home, menu, play/pause). Second, the public that installs it through WaterStick: strangers with mixed technical skill, on a variety of Fire TV and Android TV devices. The interface must be understandable by anyone at couch distance without explanation.

## Product Purpose

WaterOS Launcher is the home screen that replaces Amazon's stock launcher once WaterStick has debloated the device. Its job is to get the viewer into the app they want (SmartTube, Stremio, Kodi, VLC, Netflix…) as fast as possible, with no ads, sponsored rows, autoplaying trailers or telemetry. Success is a home screen that feels calmer and better made than the stock one and never gets in the way.

## Positioning

It is the visual half of WaterStick: WaterStick cleans the device over ADB, WaterOS is what the viewer sees afterwards. Because WaterStick installs it, WaterStick can also grant it permissions a normal sideloaded launcher never gets (for example usage stats via `appops`), so the launcher can show truthful device state and recent apps.

## Operating Context

- Ten-foot UI, 1080p and 4K TVs, viewed from a sofa.
- Input is a remote only: spatial focus, no pointer, no touch. Long press / Menu / Play-Pause toggle favourites.
- Target hardware: Fire TV Stick 4K Max 2nd gen (`karat`, Fire OS 8 / Android 11, Cortex-A55 SoC, modest GPU). Must hold smooth focus motion there. Min SDK 28.
- Fire OS may try to reclaim Home; an accessibility service intercepts the Home key.
- UI language: French.

## Capabilities and Constraints

- Lists leanback and standard launcher apps, with TV banners where the app provides one.
- Categories (all, favourites, media, tools) via keyword heuristics; favourites persisted.
- Settings: theme, grid columns, clock seconds, labels.
- Planned in this redesign: a Recents row (UsageStats, permission granted by WaterStick, with an in-launcher history fallback), real device state (network, private DNS, RAM, storage, optionally SoC temperature), an ambient background and a lightweight screensaver replacing Amazon's ad screensaver, app reordering and hiding.
- Theming: one strong identity with two or three coherent variants (e.g. dark, OLED, accent tint). The four legacy themes (Water Neon, OLED Pure Black, Nordic Frost, Cyber Amber) are retired.
- Stack: Kotlin 2.0, Jetpack Compose + androidx.tv. ~45 MB RAM footprint is a stated goal.

## Brand Commitments

- Name: WaterOS (launcher), companion to WaterStick.
- Zero ads, zero telemetry, ever.
- Only truthful information on screen: no hardcoded status claims (the old "BOUCLIER OTA ACTIF", "Wi-Fi 6 • DoT AdGuard", "4K MAX" strings must become real readings or disappear).

## Evidence on Hand

- Installed apps' own icons and banners at runtime (the only imagery guaranteed to exist).
- The [WaterStick repo](https://github.com/MedCy1/WaterStick) documents Fire OS 8 internals and the sideload catalog.
- No screenshots, logos, wallpapers or photography exist yet.

## Product Principles

1. The apps are the content; the launcher is the frame.
2. Truth over decoration: every piece of status shown is read from the device.
3. One press to anything that matters; nothing needs instructions.
4. Fast on modest hardware beats impressive on a dev machine.
5. Calm at rest, alive on focus.

## Accessibility & Inclusion

Legible at 3 m: generous type sizes, strong focus indication that never relies on colour alone, contrast AA minimum on TV gamma, motion that respects the system animation scale (WaterStick can set it to 0).

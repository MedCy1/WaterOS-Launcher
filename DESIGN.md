---
name: WaterOS Launcher
description: An art-house cinema hall for the Fire TV home screen; velvet, brass and projected light, lights down when the film starts.
colors:
  salle: "#0B0708"
  velours: "#3A0F14"
  velvet-panel: "#170A0C"
  velvet-raised: "#2A1215"
  ivoire: "#F4EFE6"
  dim: "#A89A8C"
  faint: "#9A8C80"
  laiton: "#C9A25B"
  negative: "#E5675A"
  ambre-salle: "#0A0806"
  ambre-light: "#3A2410"
  ambre-panel: "#15100A"
  ambre-raised: "#281D11"
  noir-salle: "#000000"
  noir-panel: "#0E0C0C"
  noir-raised: "#1E1A1A"
typography:
  title:
    fontFamily: "Bodoni Moda (opsz 18 instance), serif"
    fontSize: "30sp"
    fontWeight: 600
  panel-title:
    fontFamily: "Bodoni Moda (opsz 18 instance), serif"
    fontSize: "28sp"
    fontWeight: 600
  clock:
    fontFamily: "Archivo, sans-serif"
    fontSize: "22sp"
    fontWeight: 600
    fontFeature: "tnum"
  subtitle:
    fontFamily: "Archivo, sans-serif"
    fontSize: "19sp"
    fontWeight: 500
    fontFeature: "tnum"
  body:
    fontFamily: "Archivo, sans-serif"
    fontSize: "17sp"
    fontWeight: 500
    fontFeature: "tnum"
  section:
    fontFamily: "Archivo, sans-serif"
    fontSize: "16sp"
    fontWeight: 600
  meta:
    fontFamily: "Archivo, sans-serif"
    fontSize: "16sp"
    fontWeight: 500
    fontFeature: "tnum"
  status:
    fontFamily: "Archivo, sans-serif"
    fontSize: "14sp"
    fontWeight: 500
    fontFeature: "tnum"
  label:
    fontFamily: "Archivo, sans-serif"
    fontSize: "13sp"
    fontWeight: 500
rounded:
  screen: "3dp"
  subtitle: "4dp"
  seat: "5dp"
  row: "6dp"
  seat-outline: "9dp"
spacing:
  row-gap: "8dp"
  title-gap: "12dp"
  seat-gap: "16dp"
  inset: "16dp"
  status-gap: "22dp"
  panel-lead: "24dp"
  gutter: "48dp"
components:
  scope-screen:
    backgroundColor: "{colors.velvet-raised}"
    rounded: "{rounded.screen}"
    width: "456dp"
    height: "190dp"
  seat:
    backgroundColor: "{colors.velvet-raised}"
    rounded: "{rounded.seat}"
    width: "150dp"
  seat-focused:
    backgroundColor: "{colors.velvet-raised}"
    rounded: "{rounded.seat-outline}"
  seat-label:
    textColor: "{colors.faint}"
    typography: "{typography.label}"
  seat-label-focused:
    textColor: "{colors.ivoire}"
    typography: "{typography.label}"
  side-panel:
    backgroundColor: "{colors.velvet-panel}"
    textColor: "{colors.ivoire}"
    width: "440dp"
    padding: "48dp 48dp 48dp 24dp"
  panel-row:
    backgroundColor: "transparent"
    textColor: "{colors.ivoire}"
    typography: "{typography.body}"
    rounded: "{rounded.row}"
  panel-row-focused:
    backgroundColor: "{colors.velvet-raised}"
    textColor: "{colors.ivoire}"
    rounded: "{rounded.row}"
  settings-door:
    backgroundColor: "transparent"
    textColor: "{colors.dim}"
    size: "36dp"
  settings-door-focused:
    backgroundColor: "{colors.velvet-raised}"
    textColor: "{colors.ivoire}"
    size: "36dp"
  subtitle-notice:
    backgroundColor: "#000000D1"
    textColor: "{colors.ivoire}"
    typography: "{typography.subtitle}"
    rounded: "{rounded.subtitle}"
    padding: "10dp 18dp"
---

# Design System: WaterOS Launcher

## Overview

**Creative North Star: "The Salle Obscure"**

The home screen is an art-house cinema hall seen from the seats. The hall is near-black; a bordeaux house light lands on it from the screen at the front; the focused app is projected onto a 2.4:1 scope screen and its name is read under it like a title card. When the viewer presses OK the house lights go down from the edges toward the screen, the screen grows, and the app starts; on return the lights rise again. The craft is in velvet, brass and light, not in the layout, which stays a plain stack: top line, screen, title card, rows of seats.

Density is couch density: 960x540 dp at 1080p, a 48 dp safe gutter on every edge, generous Archivo readings, and a single strong focus language (lift plus a brass outline set off from the edge). Surfaces are opaque; depth comes from three tonal steps of the same velvet and from the house light, never from shadows, glow or blur. Three variants share every rule: Velours (bordeaux), Ambre (amber), Noir (OLED, house light off, every pixel outside the screen true black).

The apps are the content: the only imagery is each app's own banner or icon, and the launcher frames it without competing.

**Key Characteristics:**
- Near-black hall lit by a velvet house-light falloff centred on the screen (35.5% down the hall, 1.8x wider than tall).
- One scope screen (456x190 dp) projecting the focused app's banner, its edge colours extended to the masking.
- Bodoni Moda for names only; Archivo with tabular figures for every reading.
- Brass on the clock, focus outlines and the move mark; nowhere else.
- Opaque velvet panels, tonal elevation, no shadow, no glow, no blur.
- Motion on one clock: expo.out entrances, power3.out feedback, one slow dimmer curve for the house lights.

## Colors

A warm near-black hall, one velvet hue per variant, ivory light, and a single brass accent used sparingly.

### Primary
- **Laiton Brossé** (brushed brass): the clock, every focus outline (seats, panel rows, settings door) and the move mark on a seat being repositioned. It is the theme's `primary` and `border`.

### Neutral
- **Salle** (hall black): the ground of the hall in Velours; Ambre and Noir carry their own (`ambre-salle`, `noir-salle`). Also the veil that dims unfocused seats (22% alpha) and the base the house lights dim toward.
- **Velours** (bordeaux velvet): the house light, a radial falloff from the screen's centre to salle. Ambre uses `ambre-light`; Noir has none.
- **Velvet Panel**: opaque side panels, the bottom of their vertical gradient.
- **Velvet Raised**: one step up. Top of the panel gradient, focused panel row, focused settings door, a seat's ground behind its banner, the empty screen.
- **Ivoire Écran** (screen ivory): all primary ink; titles, values, row text, subtitles.
- **Dim** (warm taupe): secondary ink; date, status labels, section headers, the meta line under the title card, the idle settings door.
- **Faint**: tertiary ink; unfocused seat labels, the app count after "Toutes les apps", "Aucune".
- **Negative** (signal red): the network reading when the device is offline. Nothing else.

### Named Rules
**The Brass Ration Rule.** Brass marks only what is focused, being moved, or timed. It is a line, never a slab: a focused row is lifted velvet with a 2 dp brass border, not a brass fill.

**The House Light Rule.** The light lands from the screen. With "Lumière selon l'app" on, it follows the focused app in brightness only (0.85 to 1.6x by the app tint's luminance); the velvet's hue never changes. Noir turns it off entirely.

**The Only Red Rule.** Red means offline. No other state, warning or decoration uses it.

## Typography

**Display Font:** Bodoni Moda, instanced at optical size 18 (SemiBold), bundled in `res/font`, OFL.
**Body Font:** Archivo (Regular, Medium, SemiBold), bundled, OFL.

**Character:** A high-contrast didone, set at a small optical size so its hairlines survive three metres, plays the title card; a sturdy grotesque with tabular figures does every reading. Font padding is trimmed on every style so text sits on its measured box.

### Hierarchy
- **Title** (Bodoni SemiBold 600, 30sp): the focused app's name under the screen; the Fire TV settings page title. Also the screensaver clock, scaled to 96sp with lining figures.
- **Panel Title** (Bodoni SemiBold 600, 28sp): the head of a side panel ("Réglages", the app's name in the action sheet).
- **Clock** (Archivo SemiBold 600, 22sp, tnum): the top-line clock, in brass.
- **Subtitle** (Archivo Medium 500, 19sp, tnum): transient notices.
- **Body** (Archivo Medium 500, 17sp, tnum): panel rows and their values.
- **Section** (Archivo SemiBold 600, 16sp): row headers on the home ("Favoris", "Récents", "Toutes les apps") and panel sections.
- **Meta** (Archivo Medium 500, 16sp, tnum): the date, the "Ouverte il y a…" line.
- **Status** (Archivo Medium 500, 14sp, tnum): the device status line.
- **Label** (Archivo Medium 500, 13sp): seat labels and row supporting text.

### Named Rules
**The Title Card Rule.** Bodoni sets names and the time on the screensaver, nothing else. Every reading, value and control is Archivo.

**The Tabular Rule.** Every style that carries changing numbers turns on `tnum`, so the clock and readings never jitter.

**The Whole Word Rule.** A one-line name that overflows drops whole words and ends in an ellipsis; it never cuts mid-word.

## Layout

A single vertical stage inside a 48 dp gutter on all edges. From the top: the top line (clock and date left; network, DNS, memory, storage and optional SoC temperature right, 22 dp apart; settings door far right), 8 dp, the scope screen centred, 12 dp, the title card centred (title, 4 dp, meta), then the rows.

The rows follow a fixed importance ramp: the screen, then row seats (Favoris, Récents; 150 dp wide, 16:9, 16 dp apart, 8 dp inside the row so the lift and outline are never clipped), then grid seats ("Toutes les apps", a fixed-column grid, 3 to 7 columns from settings, 16 dp horizontal and 8 dp vertical gaps, 64 dp bottom padding). The grid repacks in whole cells; moving a seat reorders cells with a spring placement, never a partial cell.

Scrolling: a row fully on screen stays put, so the screen and the first row share the first viewport; otherwise focus lands on a pivot 16% from the top. Side panels scroll only enough to keep the focused row 10% clear of each edge, fading rows at an edge only when more lies beyond.

Side panels are 440 dp (460 dp for settings), full height, anchored right, padded 24 dp leading and 48 dp on the other edges, row text inset 16 dp. The Fire TV settings page is a 560 dp centred column on the lit hall.

## Elevation & Depth

Flat and opaque. Depth is tonal (salle, panel, raised) and luminous (the house light), not cast. There are no drop shadows, no glow and no blur anywhere. Two translucent layers exist, both native to a cinema: the subtitle band (black at 82%) and the house lights going down (the hall dimmed toward black at 96%). The scope screen carries a projector hotspot, a radial darkening to 32% black at its corners. Unfocused seats sit under a 22% veil of the hall's own black that lifts on focus.

### Named Rules
**The Opaque Hall Rule.** Panels, seats and rows are opaque. If something needs to read as nearer, it moves up one velvet step or scales; it never gets a shadow or a glow.

**The Dimmer Rule.** Only the house lights move slowly: they rise over 1100 ms on every resume and fall over 520 ms before a launch. Everything else answers in under half a second.

## Shapes

Small, tight corners, smallest on the largest object: the scope screen 3 dp, seats 5 dp, panel rows and the focused row border 6 dp, the subtitle band 4 dp. The seat focus outline sits 4 dp outside the seat, 2.5 dp thick, with a 9 dp radius so it stays concentric with the seat's corner. The move mark is the one round form, a 26 dp brass disc.

## Components

### Seats (AppTile)
The app's own banner, or its icon centred on its tint darkened 45%, on a raised-velvet ground.
- **Shape:** 16:9, 5 dp corners.
- **Rest:** under a 22% salle veil; label in faint below (10 dp gap), if labels are on. The first row's seats are unlabelled when that row sits under the title card, which already names the focused seat.
- **Focus:** scales to 1.07 on a spring (damping 0.78, stiffness 520), the veil lifts and the brass outline fades in over 200 ms power3.out; the label turns ivory. Pressed: 0.97.
- **Moving:** focus treatment held, plus a brass move mark top-right; the D-pad reorders and a subtitle tells how to place it.

### Scope Screen
The focused app projected: the banner drawn at its height, never past 2x its pixels, its own edge columns and rows stretched to the masking so the screen reads as one picture. Apps without a banner get their icon (96 dp) on their tint darkened 50%. Changes cross-fade (240 ms in, 180 ms out). On launch it grows 6%.

### Side Panels (SidePanel)
- **Background:** opaque velvet, a vertical gradient from raised to panel by 45% height, lit from the top like a curtain under a sconce.
- **Entry:** slides 80 dp in from the right with a fade, 420 ms expo.out, over the dimmed hall; focus and Back are trapped.
- **Content:** panel title, section headers in dim, rows.

### Panel Rows (PanelRow)
- **Rest:** transparent, ivory body text; values on the right in words ("Oui", "Non", "Accordées") so state never rests on colour.
- **Focus:** raised velvet with a 2 dp brass border, 6 dp corners, scale 1.02.
- **Selected:** a check mark in the row's ink, never colour alone.
- **Dense:** the same treatment, tighter, for the Fire TV settings list.

### Top Line
Brass clock, dim date, then the status line: dim labels, ivory values, red only for offline. The settings door is a 36 dp icon button, dim at rest, raised velvet with ivory icon and a 2 dp brass border on focus.

### Subtitles
Notices read as film subtitles, never toasts: ivory 19sp on a black band at 82%, 4 dp corners, bottom centre at the gutter. Fade in 220 ms with a 380 ms expo.out rise; stays 3.2 s.

### House Lights (signature)
On launch the dark closes in from the hall's corners toward the screen (or the launched seat when the screen is scrolled away) as an ellipse shaped like it, then everything outside the lit rectangle goes fully dark, the status line included, and the app starts. Read in draw only. With system animations set to 0 it becomes a cut.

### Screensaver
The hall with its lights out: pure black, the time alone in Bodoni at 96sp and the date in dim, at 85% opacity, fading in over 1.6 s on the dimmer curve and moved each minute against burn-in.

## Do's and Don'ts

### Do:
- **Do** keep everything inside the 48 dp gutter on every edge.
- **Do** mark focus with lift plus a brass line set off from the element (seats: 4 dp off, 2.5 dp; rows and buttons: 2 dp border).
- **Do** say state in words or marks (Oui/Non, a check, a move mark), never in colour alone.
- **Do** use the app's own banner or icon as the only imagery.
- **Do** run every entrance on one intro clock: bands 75 ms apart, expo.out, transform and alpha only.
- **Do** read status from the device; drop a reading that cannot be read rather than show a placeholder.
- **Do** honour the system animation scale: at 0, lights and intro become cuts.

### Don't:
- **Don't** fill anything with brass except the move mark; brass is a line.
- **Don't** add shadows, glow or blur to any surface.
- **Don't** change the velvet's hue with the focused app; the house light follows in brightness only.
- **Don't** set readings, values or controls in Bodoni.
- **Don't** show transient feedback as a toast or snackbar; it is a subtitle.
- **Don't** write anything twice: no category badges on seats, no help text beside self-evident controls.
- **Don't** use red for anything but offline.

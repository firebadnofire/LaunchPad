# AGENTS.md

## Project: Launch Pad (Standalone Android App)

**App ID:** org.archuser.launchpad

### Objective

Build a standalone Android app that behaves like a fullscreen app drawer in app form. When launched, it replaces the visible launcher UI with a clean view of the user’s wallpaper and a fast, alphabetized list of all installed apps.

This is NOT a launcher. It must not take over home screen responsibilities.

---

## Core UX Principle

The app should feel like the launcher disappeared and a system-level app list appeared instantly.

If it feels like a typical app opening, it is wrong.

---

## Entry Point

* User taps the app icon from any launcher
* No special permissions required

---

## Launch Behavior

On launch:

* No splash screen
* No loading screen
* No visible delay
* Minimal or no animation (fast fade allowed, nothing more)

Resulting state:

* Launcher UI is no longer visible
* Screen shows wallpaper + app list

---

## Visual Structure

### Background

* Display the user’s wallpaper
* Apply a subtle dark overlay for readability
* No panels, cards, or boxed UI elements

Goal:

> Clean, uninterrupted background with readable foreground content

---

### Foreground

Single component only:

* Vertical scrollable list of apps

No tabs
No categories
No multiple panes

---

## App List

### Data Source

* Query all launchable apps via PackageManager
* Include apps with ACTION_MAIN + CATEGORY_LAUNCHER

---

### Layout

Each row contains:

* App icon (left)
* App name (right)

Constraints:

* Consistent spacing
* No subtitles
* No badges
* No extra metadata

---

### Sorting

* Strict alphabetical order (locale-aware)
* Stable ordering
* No dynamic or smart sorting

---

### Scrolling

* Smooth, continuous vertical scroll
* Must handle large app counts (200+)

Optional:

* A–Z fast scroll index on right edge

---

## Interaction

### Tap

* Immediately launch selected app via intent
* Close Start Menu instantly
* No transition required

---

### Back / Gesture

* Exit immediately to launcher
* No saved state required

---

## Optional Enhancements (Strictly Minimal)

### Search

* Positioned at top
* Filters app list in real time
* Case-insensitive
* Must not introduce lag

---

### Recents

* Small section at top (3–5 apps)
* Based on usage stats (if permission granted)
* Must not affect alphabetical ordering of main list

---

## Performance Requirements

* Cold start must feel instant
* App list loading must not block UI
* Cache app list after first load
* Avoid heavy rendering or layout nesting

---

## Technical Guidelines

### Platform

* Kotlin
* Modern Android SDK (API 26+)

---

### Architecture

* Single Activity (LaunchPadActivity)
* Keep architecture minimal (no over-engineering)

---

### UI Implementation

* RecyclerView or Jetpack Compose LazyColumn
* Efficient view reuse required

---

### Rendering Rules

* No heavy animations
* No layout over-complexity
* Prioritize responsiveness over visual effects

---

## Accessibility

* All items must be focusable
* Content descriptions = app names
* Maintain sufficient contrast over wallpaper

---

## Failure Conditions

The implementation is incorrect if:

* It feels slower than swipe → scroll → tap
* UI includes cards, panels, or visual clutter
* Apps are not strictly alphabetical
* There are multiple modes, tabs, or views
* It behaves like a launcher

---

## Summary

This app is a minimal, launcher-independent app drawer.

It must be:

* Immediate
* Predictable
* Visually minimal

If it becomes feature-heavy or visually complex, it has failed its purpose.


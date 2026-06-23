# Project W — PRD
## Add Smartwatch Sensor Option to Natatometer2

**Version:** 2.0 — June 22, 2026 (End of Session 1)
**Status:** Phase 1 in progress — two dependency blockers remaining
**Repo:** https://github.com/alexboutov/W (branch: `matt_merge_test`)
**Tag:** `W-not-working-yet` — snapshot of current state

---

## System Overview

**Natatometer2 (Nat2)** is an Android-based swimming motion-capture system consisting of two units:

| Unit | Role | Current device |
|------|------|----------------|
| **Video Unit** | Camera recording | Android phone |
| **Sensor Unit** | Accelerometer / gyro / magnetometer motion capture | Android phone |

**Project W adds:** a Wear OS smartwatch as an alternative sensor unit.

---

## Target Watch Hardware

**Casio ProTrek WSD-F30**

| Spec | Value |
|------|-------|
| OS | Wear OS 2.x (NOT upgradable to Wear OS 3) |
| CPU | Qualcomm Snapdragon Wear 2100 |
| Sensors | Accelerometer, Gyroscope, Magnetometer, GPS, Pressure, Compass |
| Water resistance | 50m (5 bar) — exceeds IP68 |
| Connectivity | Bluetooth 4.1 LE, Wi-Fi 802.11 b/g/n |
| Android API | API 28 max — target minSdk ≤ 28 for watch flavor |

**Key constraint:** Wear OS 2.x only → use `androidx.wear` legacy APIs, NOT Compose for Wear OS.

---

## Confirmed Codebase

**Canonical:** `C:\Users\alexb\StudioProjects\natatometryapp\`

Chosen over `C:\Users\alexb\AndroidStudioProjects\natatometry2app\` because it has newer build tools (29.0.2 vs 28.0.3), newer AWS SDK (2.16.12 vs 2.7.7), newer Wearable library (2.7.0 vs 2.4.0), more device IDs, auth bypass for dev, sorted file lists, remote sensor settings, and a more complete watch flavor.

Structure:
```
natatometryapp/
  app/
    src/
      main/    → shared code (MainActivity.java)
      video/   → video unit flavor
      sensor/  → phone sensor flavor
      watch/   → smartwatch flavor (prior incomplete attempt)
    libs/
      videosensorplayback-release.aar  → custom ExoPlayer playback library
      AGIKSwipeButton-1.0.1.aar        → swipe button UI component
```

---

## Phases & Status

### Phase 0 — Confirm the Right Codebase ✅ COMPLETE

| # | Step | Status |
|---|------|--------|
| 0.1 | Compare natatometry2app vs natatometryapp | ✅ Done — natatometryapp is newer |
| 0.2 | Inspect existing watch/ flavor | ✅ Done — has BT comm, sensor collection, file transfer |
| 0.3 | Inspect build.gradle | ✅ Done — all three flavors present |
| 0.4 | Decision gate | ✅ natatometryapp selected |

---

### Phase 1 — Rebuild & Validate Phone-Based Nat2 🔧 IN PROGRESS

**Fixes already applied:**

| Fix | Details |
|-----|---------|
| Repositories | Replaced `jcenter()` with `mavenCentral()` + `jitpack.io` + `jcenter.bintray.com` (archive) |
| compileSdkVersion | Bumped from 28 → 33 (required by ExoPlayer 2.17.1+) |
| targetSdkVersion | Bumped from 26 → 33 |
| androidplot | Upgraded from 1.5.6 → 1.5.10 (fixes figlib dependency) |
| AndroidManifest | Added `android:exported="true"` to launcher activity (required for targetSdk 33) |
| ExoMediaButton.Shuffle | Created `exo_styles_fix.xml` shim (style removed in ExoPlayer 2.12+) |
| Gradle offline mode | Enabled to use cached dependencies |

**Remaining blockers:**

| Blocker | Problem | Solution |
|---------|---------|----------|
| **AGIKSwipeButton** | AAR in libs/ but flatDir doesn't expose classes to compiler | Extract `classes.jar` from the AAR and reference it as `implementation files('libs/AGIKSwipeButton-1.0.1.jar')` |
| **ExoPlayer 2.9.2** | Removed from all online repos (Google Maven, JCenter, Maven Central). `videosensorplayback-release.aar` was built against 2.9.2 and uses `Player.EventListener` which was removed in ExoPlayer 2.12+ | **Option A:** Find ExoPlayer 2.9.2 AARs from a backup/other machine and put in libs/. **Option B:** Rebuild `videosensorplayback-release.aar` from source against ExoPlayer 2.17.1. **Option C:** Create a `Player.EventListener` compatibility shim class. |

**Immediate next steps (start of next session):**

1. Extract JAR from AGIKSwipeButton AAR:
   ```
   cd C:\Users\alexb\StudioProjects\natatometryapp\app\libs
   tar -xf AGIKSwipeButton-1.0.1.aar classes.jar
   rename classes.jar AGIKSwipeButton-1.0.1.jar
   ```
   Then change dependency to: `implementation files('libs/AGIKSwipeButton-1.0.1.jar')`

2. Solve ExoPlayer — locate source for `videosensorplayback` library or find cached 2.9.2 AARs

3. Build sensorDebug APK and deploy to Samsung SM-G930V

| # | Step | Status |
|---|------|--------|
| 1.1 | Resolve build issues | 🔧 Two blockers remain (see above) |
| 1.2 | Build Video Unit APK | ☐ Pending |
| 1.3 | Build Sensor Unit APK | ☐ Pending |
| 1.4 | Deploy both APKs | ☐ Pending |
| 1.5 | End-to-end test | ☐ Pending |
| 1.6 | Document issues | ☐ Pending |

---

### Phase 2 — Design the Watch Sensor App ☐ NOT STARTED

| # | Step | Status |
|---|------|--------|
| 2.1 | Communication model decision (Wi-Fi direct vs BT relay) | ☐ |
| 2.2 | Review phone Sensor Unit protocol | ☐ |
| 2.3 | Sensor selection and sampling rate | ☐ |
| 2.4 | Wear OS module setup | ☐ |
| 2.5 | Create/update GitHub repo | ✅ github.com/alexboutov/W |

---

### Phase 3 — Build the Watch Sensor APK ☐ NOT STARTED

| # | Step | Status |
|---|------|--------|
| 3.1 | Sensor registration (accel, gyro, magnetometer) | ☐ |
| 3.2 | Data packaging (match phone sensor format) | ☐ |
| 3.3 | Data transmission | ☐ |
| 3.4 | Watch UI (start/stop, status) | ☐ |
| 3.5 | Watch-specific handling (wake lock, ambient mode) | ☐ |
| 3.6 | Build APK | ☐ |

---

### Phase 4 — Deploy & Test Watch Sensor ☐ NOT STARTED

| # | Step | Status |
|---|------|--------|
| 4.1 | Deploy to WSD-F30 | ☐ |
| 4.2 | Connect watch to system | ☐ |
| 4.3 | Functional test | ☐ |
| 4.4 | Data quality comparison (watch vs phone) | ☐ |
| 4.5 | Bug fixes | ☐ |
| 4.6 | Final validation | ☐ |

---

### Phase 5 (Optional) — Polish & Unify ☐ NOT STARTED

| # | Step | Status |
|---|------|--------|
| 5.1 | Sensor source selector (phone vs watch) | ☐ |
| 5.2 | Code cleanup | ☐ |
| 5.3 | Documentation | ☐ |

---

## Key Question for Next Session

**Do you have the source code for `videosensorplayback`?** This library is the bridge between ExoPlayer and the Nat2 playback UI. If we have its source, we can rebuild it against ExoPlayer 2.17.1 and eliminate the main blocker. Check for an Android Studio project or module named `videosensorplayback` on your machine:
```
dir /s /b C:\Users\alexb\*videosensorplayback* 2>nul
```

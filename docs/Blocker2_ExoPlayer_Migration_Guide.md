# Blocker 2: Rebuild videosensorplayback-release.aar against ExoPlayer 2.17.1

## Overview

The `videosensorplayback-release.aar` in the Nat2 app was built against ExoPlayer 2.9.2.
ExoPlayer 2.17.1 removed `Player.EventListener` (replaced by `Player.Listener`), removed
`ExoPlayerFactory`, removed `ExtractorMediaSource`, and removed several deprecated callback
signatures. The library also uses `android.support.*` which must become `androidx.*` because
ExoPlayer 2.12+ requires AndroidX.

**Project location:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\`

**Files to edit (7 total):**

1. `build.gradle` (root)
2. `videosensorplayback/build.gradle`
3. `gradle.properties`
4. `videosensorplayback/src/main/java/com/sporttech/videosensorplayback/CustomPlayerEventListener.java`
5. `videosensorplayback/src/main/java/com/sporttech/videosensorplayback/CustomPlayerControlView.java`
6. `videosensorplayback/src/main/java/com/sporttech/videosensorplayback/VideoPlaybackActivity.java`
7. Any XML layouts referencing `android.support` widgets

After editing, build the AAR, copy it to the Nat2 app, and rebuild.

---

## Step 1: Root build.gradle

**File:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\build.gradle`

Replace the entire file with:

```groovy
// Top-level build file
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath 'com.android.tools.build:gradle:4.2.1'
    }
}
allprojects {
    repositories {
        google()
        mavenCentral()
    }
}
task clean(type: Delete) {
    delete rootProject.buildDir
}
```

**What changed:** AGP 3.4.1 → 4.2.1 (matches Nat2 app), jcenter → google + mavenCentral.

---

## Step 2: gradle.properties

**File:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\gradle.properties`

Add these two lines (if not already present):

```
android.useAndroidX=true
android.enableJetifier=true
```

**What this does:** Enables AndroidX and auto-converts old support library references.

---

## Step 3: Module build.gradle

**File:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\build.gradle`

Replace the entire file with:

```groovy
apply plugin: 'com.android.library'
android {
    compileSdkVersion 33
    defaultConfig {
        minSdkVersion 21
        targetSdkVersion 33
        versionCode 1
        versionName "1.0"
    }
    buildTypes {
        release {
            minifyEnabled false
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
        }
    }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_1_8
        targetCompatibility JavaVersion.VERSION_1_8
    }
}
dependencies {
    implementation fileTree(include: ['*.jar'], dir: 'libs')
    implementation 'androidx.appcompat:appcompat:1.4.1'
    implementation 'com.google.android.material:material:1.5.0'
    implementation 'com.androidplot:androidplot-core:1.5.10'
    implementation 'com.google.android.exoplayer:exoplayer-core:2.17.1'
    implementation 'com.google.android.exoplayer:exoplayer-ui:2.17.1'
}
```

**What changed:**
- compileSdkVersion 28 → 33, targetSdkVersion 26 → 33
- Removed buildToolsVersion (AGP picks its own)
- `android.support:appcompat-v7` → `androidx.appcompat:appcompat`
- `android.support:design` → `com.google.android.material:material`
- `android.support:support-compat` and `support-media-compat` → covered by appcompat
- ExoPlayer 2.9.2 → 2.17.1
- androidplot 1.5.6 → 1.5.10

---

## Step 4: Update Gradle wrapper

The project uses Gradle 5.1.1 which is too old for AGP 4.2.1.

**File:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\gradle\wrapper\gradle-wrapper.properties`

Change the `distributionUrl` line to:

```
distributionUrl=https\://services.gradle.org/distributions/gradle-6.7.1-all.zip
```

---

## Step 5: CustomPlayerEventListener.java

**File:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\java\com\sporttech\videosensorplayback\CustomPlayerEventListener.java`

Replace the entire file with:

```java
package com.sporttech.videosensorplayback;

import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.ui.TimeBar;

/**
 * Created by Keller on 11/17/2018.
 */
public interface CustomPlayerEventListener extends Player.Listener, TimeBar.OnScrubListener {
    void onFastForward();
    void onRewind();
    void onPlaybackRateChanged(float playbackRate);
}
```

**What changed:** `Player.EventListener` → `Player.Listener`

---

## Step 6: CustomPlayerControlView.java

**File:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\java\com\sporttech\videosensorplayback\CustomPlayerControlView.java`

### 6a: Fix imports

Replace ALL `android.support.*` imports:

```
OLD: import android.support.annotation.Nullable;
NEW: import androidx.annotation.Nullable;
```

### 6b: Remove deleted ExoPlayer classes

Remove these imports (they no longer exist in 2.17.1):

```
import com.google.android.exoplayer2.PlaybackPreparer;
```

### 6c: Fix ControlDispatcher references

`ControlDispatcher` and `DefaultControlDispatcher` were removed in ExoPlayer 2.17.1.
We need to replace all dispatched calls with direct Player method calls.

**Remove** this field:
```java
private com.google.android.exoplayer2.ControlDispatcher controlDispatcher;
```

**Remove** this field:
```java
private @Nullable PlaybackPreparer playbackPreparer;
```

**In the constructor**, remove this line:
```java
controlDispatcher = new com.google.android.exoplayer2.DefaultControlDispatcher();
```

**Remove the entire `setPlaybackPreparer` method.**

**Remove the entire `setControlDispatcher` method.**

**In `setRepeatToggleModes`**, replace all `controlDispatcher.dispatchSetRepeatMode(player, ...)` with `player.setRepeatMode(...)`:

```java
// OLD:
controlDispatcher.dispatchSetRepeatMode(player, Player.REPEAT_MODE_OFF);
// NEW:
player.setRepeatMode(Player.REPEAT_MODE_OFF);
```

(Do the same for REPEAT_MODE_ONE and REPEAT_MODE_ALL in that method.)

### 6d: Fix ComponentListener inner class

Change the class declaration:

```
OLD: implements Player.EventListener, TimeBar.OnScrubListener, OnClickListener
NEW: implements Player.Listener, TimeBar.OnScrubListener, OnClickListener
```

**In `onPlayerStateChanged`** — this callback still works in Player.Listener, so keep it as-is.

**In `onTimelineChanged`** — change the signature:

```
OLD: public void onTimelineChanged(Timeline timeline, @Nullable Object manifest, @Player.TimelineChangeReason int reason)
NEW: public void onTimelineChanged(Timeline timeline, @Player.TimelineChangeReason int reason)
```

**In `onClick`** — replace all `controlDispatcher.dispatch*` calls:

```java
// OLD:
controlDispatcher.dispatchSeekTo(player, player.getCurrentWindowIndex(), C.TIME_UNSET);
// NEW:
player.seekTo(player.getCurrentWindowIndex(), C.TIME_UNSET);

// OLD:
controlDispatcher.dispatchSetPlayWhenReady(player, true);
// NEW:
player.setPlayWhenReady(true);

// OLD:
controlDispatcher.dispatchSetPlayWhenReady(player, false);
// NEW:
player.setPlayWhenReady(false);

// OLD:
controlDispatcher.dispatchSetRepeatMode(player, RepeatModeUtil.getNextRepeatMode(...));
// NEW:
player.setRepeatMode(RepeatModeUtil.getNextRepeatMode(...));

// OLD:
controlDispatcher.dispatchSetShuffleModeEnabled(player, !player.getShuffleModeEnabled());
// NEW:
player.setShuffleModeEnabled(!player.getShuffleModeEnabled());
```

### 6e: Fix seekTo helper

In the private `seekTo(int windowIndex, long positionMs)` method:

```java
// OLD:
boolean dispatched = controlDispatcher.dispatchSeekTo(player, windowIndex, positionMs);
if (!dispatched) {
    updateProgress();
}
// NEW:
player.seekTo(windowIndex, positionMs);
```

### 6f: Fix dispatchMediaKeyEvent

Replace `controlDispatcher.dispatchSetPlayWhenReady(player, ...)` calls with `player.setPlayWhenReady(...)`.

---

## Step 7: VideoPlaybackActivity.java

**File:** `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\java\com\sporttech\videosensorplayback\VideoPlaybackActivity.java`

### 7a: Fix imports

Replace:
```java
import android.support.annotation.Nullable;
import android.support.design.widget.NavigationView;
import android.support.v7.app.AppCompatActivity;
```
With:
```java
import androidx.annotation.Nullable;
import com.google.android.material.navigation.NavigationView;
import androidx.appcompat.app.AppCompatActivity;
```

Remove these imports (classes removed in 2.17.1):
```java
import com.google.android.exoplayer2.ExoPlayerFactory;
import com.google.android.exoplayer2.source.ExtractorMediaSource;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.trackselection.TrackSelectionArray;
```

Add these imports:
```java
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.source.MediaSource;
```

### 7b: Fix createVideoPlayer()

Replace the player creation and media source setup:

```java
// OLD:
mMediaPlayer = ExoPlayerFactory.newSimpleInstance(VideoPlaybackActivity.this);
// NEW:
mMediaPlayer = new SimpleExoPlayer.Builder(VideoPlaybackActivity.this).build();
```

Replace the media source creation:

```java
// OLD:
Uri mp4VideoUri = Uri.parse(mVideoPlaybackPath);
MediaSource videoSource = new ExtractorMediaSource.Factory(dataSourceFactory)
        .createMediaSource(mp4VideoUri);
mMediaPlayer.prepare(videoSource);
// NEW:
Uri mp4VideoUri = Uri.parse(mVideoPlaybackPath);
MediaSource videoSource = new ProgressiveMediaSource.Factory(dataSourceFactory)
        .createMediaSource(MediaItem.fromUri(mp4VideoUri));
mMediaPlayer.setMediaSource(videoSource);
mMediaPlayer.prepare();
```

### 7c: Fix removed callback methods

**Remove** these method implementations entirely (they no longer exist in Player.Listener):

```java
@Override
public void onTimelineChanged(Timeline timeline, Object manifest, int reason) {}

@Override
public void onTracksChanged(TrackGroupArray trackGroups, TrackSelectionArray trackSelections) {}

@Override
public void onLoadingChanged(boolean isLoading) {}

@Override
public void onPlaybackParametersChanged(PlaybackParameters playbackParameters) {}
```

**Replace `onPlayerStateChanged`** — this still works but you can optionally keep it as-is since Player.Listener still supports it for backward compat. Leave it unchanged.

**Replace `onPositionDiscontinuity`** — the signature changed:

```java
// OLD:
@Override
public void onPositionDiscontinuity(int reason) {
// NEW:
@Override
public void onPositionDiscontinuity(Player.PositionInfo oldPosition, Player.PositionInfo newPosition, int reason) {
```

The body stays the same.

---

## Step 8: Fix XML layouts

Any layout XML files that reference `android.support.design.widget.*` need updating.
Jetifier should handle this automatically, but if it doesn't:

```
OLD: android.support.design.widget.NavigationView
NEW: com.google.android.material.navigation.NavigationView

OLD: android.support.v7.widget.*
NEW: androidx.appcompat.widget.*
```

Check the layout files in:
`C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\`

---

## Step 9: Sync and Build

1. In Android Studio, do **Ctrl+Shift+O** (Gradle sync)
2. If sync succeeds, build the library: **Build → Make Module 'videosensorplayback'**
3. Or from terminal: `gradlew :videosensorplayback:assembleRelease`
4. The output AAR will be at:
   `videosensorplayback\build\outputs\aar\videosensorplayback-release.aar`

---

## Step 10: Deploy to Nat2 app

1. Copy the new `videosensorplayback-release.aar` to:
   `C:\Users\alexb\StudioProjects\natatometryapp\app\libs\videosensorplayback-release.aar`
   (overwriting the old one)
2. Switch back to the natatometryapp project in Android Studio
3. Ctrl+Shift+O, then rebuild sensorDebug

---

## Step 11: Fix NatatometryVideoPlaybackActivity in Nat2

After deploying the new AAR, the Nat2 app file also needs updating:

**File:** `C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\java\com\natatometry\videoplayback\NatatometryVideoPlaybackActivity.java`

**Fix `onPositionDiscontinuity`** if it overrides the old signature (check if it does).

**Fix `dispStartStopTimesOnTimebar`** — `setExtraAdGroupMarkers` should still work since it's
defined on `CustomPlayerControlView`, not on ExoPlayer directly. No change needed here.

---

## Troubleshooting

- **"Cannot resolve symbol 'androidx'"** → Make sure `gradle.properties` has `android.useAndroidX=true`
- **Gradle wrapper download fails** → The library project needs internet access for the first sync
- **XML layout errors** → Jetifier should handle most, but check layout XMLs manually if needed
- **Player.Listener methods not found** → `Player.Listener` is in `exoplayer-common`, which is a transitive dependency of `exoplayer-core`. It should resolve automatically.

# Project W — Unified Build Plan
## Merge VideoSensorPlaybackLibrary into natatometryapp and resolve all build blockers

### Background

The Nat2 app (`natatometryapp`) depends on `videosensorplayback-release.aar`, which was built
from a separate project (`VideoSensorPlaybackLibrary`) against ExoPlayer 2.9.2. That ExoPlayer
version is no longer available online. Rather than maintaining two projects, we merge the
library source directly into the app and migrate everything to ExoPlayer 2.17.1 in one place.

**Blocker 1 (AGIKSwipeButton):** RESOLVED. JAR extracted, imports fixed, attrs XML added.

**Blocker 2 (ExoPlayer):** Resolved by this plan — merge library source into app, migrate to 2.17.1.

---

### Prerequisites

- `natatometryapp` is open in Android Studio at `C:\Users\alexb\StudioProjects\natatometryapp\`
- `VideoSensorPlaybackLibrary` source is at `C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\`
- Both projects are on the same machine
- You can close the VideoSensorPlaybackLibrary Android Studio window — we won't build it separately

---

## PHASE A: Copy library source files into the Nat2 app

### Step A1 — Copy Java source files

Copy the two packages from the library into the Nat2 app's main source tree.

**sporttech package (7 files):**
```
xcopy /s /i "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\java\com\sporttech" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\java\com\sporttech"
```

**kprogresshud package (9 files):**
```
xcopy /s /i "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\java\com\kprogresshud" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\java\com\kprogresshud"
```

### Step A2 — Copy layout XML files

Copy the library's layouts into the Nat2 app. These have unique names so they won't conflict.

```
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\video_playback_activity.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\playback_control_view.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\kprogresshud_hud.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\widget_button.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\widget_check.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\widget_radio_buttons.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\widget_seekbar.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\widget_switch.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\layout\widget_text_edit.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\layout\"
```

### Step A3 — Copy drawable resources

```
xcopy /s /y "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\drawable" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\drawable\"
xcopy /s /y "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\drawable-anydpi" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\drawable-anydpi\"
xcopy /s /y "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\drawable-hdpi" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\drawable-hdpi\"
xcopy /s /y "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\drawable-mdpi" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\drawable-mdpi\"
xcopy /s /y "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\drawable-xhdpi" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\drawable-xhdpi\"
xcopy /s /y "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\drawable-xxhdpi" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\drawable-xxhdpi\"
```

Note: the library has no `drawable-ldpi` files and no `drawable-xxxhdpi` files (directories exist but are empty).

### Step A4 — Copy menu XML

```
copy "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\menu\video_player_drawer_menu.xml" "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\menu\"
```

If the `menu` directory doesn't exist in the Nat2 app, create it first:
```
mkdir "C:\Users\alexb\StudioProjects\natatometryapp\app\src\main\res\menu"
```

### Step A5 — Merge values XML files (MANUAL — do not just copy)

The library has `colors.xml` and `strings.xml`. The Nat2 app already has both.
**Do not overwrite.** Instead, open each library file, and add any entries that
are missing from the Nat2 app's version.

**colors.xml** — Open the library's file:
```
type "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\values\colors.xml"
```
Then open the Nat2 app's `app\src\main\res\values\colors.xml` in the editor and add
any color entries from the library that are not already present.

**strings.xml** — Same process:
```
type "C:\Users\alexb\AndroidStudioProjects\VideoSensorPlaybackLibrary\videosensorplayback\src\main\res\values\strings.xml"
```
Merge into the Nat2 app's `app\src\main\res\values\strings.xml`.

---

## PHASE B: Remove the old AAR dependency

### Step B1 — Edit app/build.gradle

In `C:\Users\alexb\StudioProjects\natatometryapp\app\build.gradle`:

**Remove** the line:
```
implementation (name: 'videosensorplayback-release', ext:'aar')
```

**Add** these dependencies (if not already present):
```
implementation 'com.google.android.material:material:1.5.0'
```

The app already has `exoplayer-core:2.17.1`. Verify it also has `exoplayer-ui`:
```
implementation 'com.google.android.exoplayer:exoplayer-ui:2.17.1'
```

**Also add** (if not present) the AndroidX appcompat dependency:
```
implementation 'androidx.appcompat:appcompat:1.4.1'
```

### Step B2 — Enable AndroidX

Check `C:\Users\alexb\StudioProjects\natatometryapp\gradle.properties` for these lines.
Add them if missing:
```
android.useAndroidX=true
android.enableJetifier=true
```

### Step B3 — Delete the old AAR

```
del "C:\Users\alexb\StudioProjects\natatometryapp\app\libs\videosensorplayback-release.aar"
```

---

## PHASE C: Migrate the copied library code to ExoPlayer 2.17.1 + AndroidX

All files below are now in the natatometryapp project.

### Step C1 — CustomPlayerEventListener.java

**File:** `app\src\main\java\com\sporttech\videosensorplayback\CustomPlayerEventListener.java`

Replace entire contents with:
```java
package com.sporttech.videosensorplayback;

import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.ui.TimeBar;

public interface CustomPlayerEventListener extends Player.Listener, TimeBar.OnScrubListener {
    void onFastForward();
    void onRewind();
    void onPlaybackRateChanged(float playbackRate);
}
```

### Step C2 — CustomPlayerControlView.java

**File:** `app\src\main\java\com\sporttech\videosensorplayback\CustomPlayerControlView.java`

This file has the most changes. Work through them in order:

**C2a — Fix imports.** Replace:
```
import android.support.annotation.Nullable;
```
with:
```
import androidx.annotation.Nullable;
```

**C2b — Remove deleted ExoPlayer imports.** Delete these lines:
```
import com.google.android.exoplayer2.PlaybackPreparer;
```

**C2c — Remove fields.** Delete these two field declarations:
```
private com.google.android.exoplayer2.ControlDispatcher controlDispatcher;
```
```
private @Nullable PlaybackPreparer playbackPreparer;
```

**C2d — Fix constructor.** Remove this line from the constructor:
```
controlDispatcher = new com.google.android.exoplayer2.DefaultControlDispatcher();
```

**C2e — Delete methods.** Remove these two entire methods:
- `setPlaybackPreparer(...)`
- `setControlDispatcher(...)`

**C2f — Fix setRepeatToggleModes().** Replace every occurrence of:
```
controlDispatcher.dispatchSetRepeatMode(player, <mode>);
```
with:
```
player.setRepeatMode(<mode>);
```

**C2g — Fix ComponentListener class declaration.** Replace:
```
implements Player.EventListener, TimeBar.OnScrubListener, OnClickListener
```
with:
```
implements Player.Listener, TimeBar.OnScrubListener, OnClickListener
```

**C2h — Fix onTimelineChanged in ComponentListener.** Replace:
```
public void onTimelineChanged(
        Timeline timeline, @Nullable Object manifest, @Player.TimelineChangeReason int reason)
```
with:
```
public void onTimelineChanged(
        Timeline timeline, @Player.TimelineChangeReason int reason)
```

**C2i — Fix onClick in ComponentListener.** Replace every occurrence of:
- `controlDispatcher.dispatchSeekTo(player, ...)` → `player.seekTo(...)`
- `controlDispatcher.dispatchSetPlayWhenReady(player, true)` → `player.setPlayWhenReady(true)`
- `controlDispatcher.dispatchSetPlayWhenReady(player, false)` → `player.setPlayWhenReady(false)`
- `controlDispatcher.dispatchSetRepeatMode(player, ...)` → `player.setRepeatMode(...)`
- `controlDispatcher.dispatchSetShuffleModeEnabled(player, ...)` → `player.setShuffleModeEnabled(...)`

Also in onClick, replace the playbackPreparer block:
```java
// OLD:
if (playbackPreparer != null) {
    playbackPreparer.preparePlayback();
}
// NEW:
player.prepare();
```

**C2j — Fix seekTo helper.** In the private `seekTo(int windowIndex, long positionMs)` method, replace:
```java
boolean dispatched = controlDispatcher.dispatchSeekTo(player, windowIndex, positionMs);
if (!dispatched) {
    updateProgress();
}
```
with:
```java
player.seekTo(windowIndex, positionMs);
```

**C2k — Fix dispatchMediaKeyEvent.** Replace all `controlDispatcher.dispatchSetPlayWhenReady(player, ...)` with `player.setPlayWhenReady(...)`.

### Step C3 — VideoPlaybackActivity.java

**File:** `app\src\main\java\com\sporttech\videosensorplayback\VideoPlaybackActivity.java`

**C3a — Fix imports.** Replace:
```java
import android.support.annotation.Nullable;
import android.support.design.widget.NavigationView;
import android.support.v7.app.AppCompatActivity;
```
with:
```java
import androidx.annotation.Nullable;
import com.google.android.material.navigation.NavigationView;
import androidx.appcompat.app.AppCompatActivity;
```

**C3b — Remove old ExoPlayer imports.** Delete:
```java
import com.google.android.exoplayer2.ExoPlayerFactory;
import com.google.android.exoplayer2.source.ExtractorMediaSource;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.trackselection.TrackSelectionArray;
```

**C3c — Add new ExoPlayer imports.** Add:
```java
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
```

**C3d — Fix createVideoPlayer().** Replace:
```java
mMediaPlayer = ExoPlayerFactory.newSimpleInstance(VideoPlaybackActivity.this);
```
with:
```java
mMediaPlayer = new SimpleExoPlayer.Builder(VideoPlaybackActivity.this).build();
```

Replace the media source block:
```java
// OLD:
Uri mp4VideoUri = Uri.parse(mVideoPlaybackPath);
MediaSource videoSource = new ExtractorMediaSource.Factory(dataSourceFactory)
        .createMediaSource(mp4VideoUri);
mMediaPlayer.prepare(videoSource);
```
```java
// NEW:
Uri mp4VideoUri = Uri.parse(mVideoPlaybackPath);
MediaSource videoSource = new ProgressiveMediaSource.Factory(dataSourceFactory)
        .createMediaSource(MediaItem.fromUri(mp4VideoUri));
mMediaPlayer.setMediaSource(videoSource);
mMediaPlayer.prepare();
```

**C3e — Remove deleted callback methods.** Delete these entire method implementations:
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

**C3f — Fix onPositionDiscontinuity.** Replace the signature:
```java
// OLD:
public void onPositionDiscontinuity(int reason) {
// NEW:
public void onPositionDiscontinuity(Player.PositionInfo oldPosition, Player.PositionInfo newPosition, int reason) {
```
Keep the method body unchanged.

### Step C4 — Fix layout XML (AndroidX migration)

**File:** `app\src\main\res\layout\video_playback_activity.xml`

Replace:
```xml
<android.support.v4.widget.DrawerLayout
```
with:
```xml
<androidx.drawerlayout.widget.DrawerLayout
```

Replace:
```xml
</android.support.v4.widget.DrawerLayout>
```
with:
```xml
</androidx.drawerlayout.widget.DrawerLayout>
```

Replace:
```xml
<android.support.design.widget.NavigationView
```
with:
```xml
<com.google.android.material.navigation.NavigationView
```

### Step C5 — Fix NatatometryVideoPlaybackActivity.java (already in the Nat2 app)

**File:** `app\src\main\java\com\natatometry\videoplayback\NatatometryVideoPlaybackActivity.java`

This file extends `VideoPlaybackActivity` and should still compile after the parent class
changes. No changes expected here unless the compiler complains about override signatures.

---

## PHASE D: Verify the Nat2 app is AndroidX-ready

The Nat2 app may still use `android.support` in its own code. If AndroidX is newly enabled,
Jetifier will handle library dependencies, but the app's own source must use `androidx` imports.

### Step D1 — Check for android.support in Nat2 source

Run from the natatometryapp root:
```
findstr /s /r "android.support" app\src\main\java\*.java
```

If any hits come back, those imports need to change too:
- `android.support.v7.app.AppCompatActivity` → `androidx.appcompat.app.AppCompatActivity`
- `android.support.v4.*` → `androidx.core.*` or `androidx.fragment.*`
- etc.

### Step D2 — Check for android.support in Nat2 XML layouts

```
findstr /s /r "android.support" app\src\main\res\layout\*.xml
```

Same idea — replace with AndroidX equivalents.

---

## PHASE E: Build and test

### Step E1 — Gradle sync
Ctrl+Shift+O in Android Studio.

### Step E2 — Build sensorDebug
Shift+F10 or Build → assembleSensorDebug.

### Step E3 — Fix any remaining errors
Paste errors here and we'll work through them one at a time.

### Step E4 — Deploy to phone
Connect Samsung SM-G930V via USB, run sensorDebug on device.

---

## PHASE F: Commit and push

### Step F1 — Commit all changes
```
cd C:\Users\alexb\StudioProjects\natatometryapp
git add -A
git commit -m "Merge VideoSensorPlaybackLibrary into app, migrate to ExoPlayer 2.17.1 + AndroidX"
git push origin matt_merge_test
```

---

## Summary of what this plan does

1. **Copies** the VideoSensorPlaybackLibrary source (Java, layouts, drawables, menus) into natatometryapp
2. **Removes** the old videosensorplayback-release.aar dependency
3. **Migrates** the copied code from ExoPlayer 2.9.2 → 2.17.1 API
4. **Migrates** android.support → AndroidX
5. **Verifies** the rest of the Nat2 app is AndroidX-compatible
6. **Builds** and tests the unified project

After this, VideoSensorPlaybackLibrary is no longer needed as a separate project.
The Nat2 app is self-contained and ready for Phase 2 (watch app design).

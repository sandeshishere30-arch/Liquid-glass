# LiteWallpaper for Android

Native Android live-wallpaper prototype intended for Android 11 / ARM64 devices such as the Xiaomi Mi A3.

## Included
- Native live wallpaper service and launcher activity.
- Still-image rendering, animated GIF playback and local looping video playback.
- Optional video sound, crop/fill or fit scaling.
- Android document picker with persisted read permission.
- Wallpaper library: add, activate and remove.
- Optional 30-second automatic rotation while visible.
- Playlist order stored as JSON for deterministic rotation.

## Build
The repository-level workflow at `.github/workflows/litewallpaper-android.yml` builds this project when files under this folder change, or when manually triggered from GitHub Actions. After a successful run, download the `LiteWallpaper-debug-apk` artifact and install `app-debug.apk` on Android.

## Limitations
- Not yet compiled or tested on a physical Mi A3.
- GIF playback uses Android's legacy `Movie` decoder and may not support all encodings or very large files.
- Video codec support depends on the device; some launchers restrict live-wallpaper audio/video.
- Rendering uses Android Canvas and MediaPlayer, not the original Windows Direct3D engine.
- Rotation is implemented in source but still needs device verification.

## Build status
The GitHub Actions workflow is configured to build a debug APK. Device compatibility still requires testing on the target handset.

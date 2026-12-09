# Sift

Sift is an Android app for clearing out your photo library one swipe at a time.

Each photo appears as a card: **swipe right to keep it** or **swipe left to trash it**. You can also file it into a folder.
Nothing changes on your phone until you tap **Apply**, so you can undo any decision before then.

<p align="center">
  <img src="docs/screenshot.jpg" alt="Sift sorting the Facebook folder: a photo card with Trash, Folder and Keep buttons below it" width="320">
</p>

## Features

- **Swipe to sort.** Keep, trash or file each photo. Buttons do the same thing if you'd rather tap.
- **Folders.** Move photos into existing folders, or create new ones under `Pictures/`.
- **Review by folder.** The Folders tab lists every folder with photos, so you can sort one at a time (`DCIM/Camera/`, WhatsApp, screenshots…).
- **Undo.** Step back through your decisions in order.
- **Nothing is final until Apply.** A footer counts what's pending ("12 to trash · 3 to folders"), and nothing runs until you confirm.
- **Trash, not delete.** Photos go to Android's trash and can be restored from your gallery app.
- **Partial access.** On Android 14+, you can share only some photos with the app.

## Requirements

- Android 11 (API 30) or newer. Sift relies on `MediaStore.createTrashRequest`, which was added in Android 11.
- To build it: Android Studio, or the Android SDK with JDK 17.

## Build and run

```sh
./gradlew installDebug
```

Or open the project in Android Studio and run the `app` configuration.

## Permissions

| Permission | Why |
| --- | --- |
| `READ_MEDIA_IMAGES` (Android 13+) / `READ_EXTERNAL_STORAGE` (Android 11–12) | Read your photos |
| `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+) | Let you share only some photos |
| `MANAGE_MEDIA` (optional, Android 12+) | Skip Android's confirmation dialog on each Apply. You turn it on in Settings; the app works without it. |

Sift has no internet permission: your photos never leave the phone.

## Tech

Kotlin and Jetpack Compose (Material 3), with [Coil](https://coil-kt.github.io/coil/) for image loading. Photos are read, trashed and moved through `MediaStore`.

## License

The bundled Inter font is licensed under the [SIL Open Font License](licenses/Inter-OFL.txt).

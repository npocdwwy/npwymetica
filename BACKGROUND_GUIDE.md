# Custom menu backgrounds

Npwymetica renders a custom background on the Minecraft Title Screen, Cosmetics screen, Emotes screen, and the Background settings screen.

## Folders

The mod creates these folders inside the active Minecraft game directory:

```text
npwymetica/
└── backgrounds/
    ├── images/
    │   ├── 01-landscape.jpg
    │   └── 02-space.png
    ├── videos/
    │   └── menu-loop.mp4
    └── backgrounds.json
```

Add media to the matching folder. The file list is refreshed automatically. Open **Background** from the Cosmetics or Emotes menu to choose media and manage playlists.

## Supported media

- Images: PNG, JPG, JPEG, WEBP.
- Video: MP4 containing H.264/AVC video.
- Video playback is silent. Audio tracks are ignored.
- WebM and other video codecs are not supported by the current decoder.

## In-game controls

- **Source** chooses AUTO, IMAGES, or VIDEOS.
- **Images** and **Videos** cycle through RANDOM, SEQUENTIAL, REPEAT_ONE, and PLAYLIST.
- **Select** makes that file the specific background and switches its playback strategy to SPECIFIC.
- **+ List** adds a file to its playlist. **In list** removes it.
- RANDOM avoids choosing the immediately previous file when more than one eligible file exists.
- SEQUENTIAL loops back to the first eligible file after reaching the end.
- REPEAT_ONE keeps the current file.
- PLAYLIST rotates through the files added to that media type's playlist. If its playlist is empty, it falls back to all available files.
- Images change after the configured interval. Videos advance when the current video reaches its end.

The playlist is split by media type. Image and video playback strategies are independent.

## Settings file

The mod creates `backgrounds.json` with defaults similar to:

```json
{
  "mode": "AUTO",
  "imageIntervalSeconds": 15,
  "darken": 0.38,
  "imagePlayback": "RANDOM",
  "videoPlayback": "RANDOM",
  "selectedImage": "",
  "selectedVideo": "",
  "imagePlaylist": [],
  "videoPlaylist": []
}
```

- `AUTO`: use videos when at least one supported MP4 exists; otherwise use images.
- `IMAGES`: use the image slideshow.
- `VIDEOS`: use the video rotation.
- `imageIntervalSeconds`: image duration, from 5 to 600 seconds.
- `darken`: dark overlay from 0.0 (none) to 0.85 (very dark), to keep menu text readable.
- Playback values: `RANDOM`, `SEQUENTIAL`, `REPEAT_ONE`, `SPECIFIC`, or `PLAYLIST`.

## Limits

Images are limited to 32 MiB and 8192x8192 pixels; videos are limited to 512 MiB and decoded frames to 4K. At most 128 images and 32 MP4 files are scanned. H.264 decoding is handled by the bundled pure-Java JCodec library.

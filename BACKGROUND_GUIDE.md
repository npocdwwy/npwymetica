# Custom menu backgrounds

Npwymetica can render a shared custom background on the Minecraft Title Screen, Cosmetics screen, and Emotes screen.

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

Drop image or video files into the matching folder, then return to a supported menu. The file list is rescanned periodically.

## Supported media

- Images: PNG, JPG, JPEG, WEBP.
- Video: MP4 containing H.264/AVC video.
- Video playback is silent. MP4 audio tracks are ignored.
- WebM and other video codecs are not supported by the current decoder.

## Settings

The mod creates `backgrounds.json` with these defaults:

```json
{
  "mode": "AUTO",
  "imageIntervalSeconds": 15,
  "darken": 0.38
}
```

- `AUTO`: use the first MP4 in the videos folder when one exists; otherwise rotate images.
- `IMAGES`: use the image slideshow.
- `VIDEOS`: use the first MP4 in the videos folder.
- `imageIntervalSeconds`: image duration, from 5 to 600 seconds.
- `darken`: dark overlay from 0.0 (none) to 0.85 (very dark), to keep menu text readable.

Files are sorted by filename. Rename files with numeric prefixes if you want a specific order.

## Limits

For stability, images are limited to 32 MiB and 8192x8192 pixels; videos are limited to 512 MiB and decoded frames to 4K. At most 128 images and 32 MP4 files are scanned. H.264 decoding is handled by the bundled pure-Java JCodec library.

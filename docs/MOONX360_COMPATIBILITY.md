# MoonX360 compatibility notes

Sources:
- Releases: https://github.com/fransley2/MoonX360/releases
- v0.2.7 tag: https://github.com/fransley2/MoonX360/releases/tag/v0.2.7
- Source repository: https://github.com/fransley2/MoonX360

Observed from MoonX360 v0.2.7 release notes and source:
- Xbox 360 controller-first streaming client; current release v0.2.7.
- H.264 is fully supported. MPEG-2 support is optional and requires Sunshine MPEG-2 advertising/extension.
- Release recommends starting at 720p / 60 FPS / 10 Mbps, preferably wired Ethernet.
- Client supports custom resolutions and desktop mode; source profiles include 1280x720@60 H.264, 960x540@60 performance, 1280x720@30 standard, and experimental 1080p/MPEG-2 profiles.
- MoonX360 explicitly retries H.264 if MPEG-2 negotiation fails.
- The Android Sunshine fork should keep H.264 as the safe compatibility path, avoid assuming HEVC/MPEG-2, preserve exact requested dimensions, and keep low-latency/controller behavior.

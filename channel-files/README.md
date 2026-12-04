# channel-files

The channel-file list the app's «ملفات القنوات» / "channel files" button reads.

- `manifest.json` — the list the app fetches: a `base` URL plus one entry per file (`asset`, `name`, `size`, `sha256`). The app builds each download link as `base + asset`.
- `starters/`, `smarttv/` — the files themselves, byte for byte as published, every sha256 checked after download.

## Where these came from

Mirrored on 2026-12-04 from the public repository `Abdelrahman1144/channel-editor`, folder `channel-files/` (https://github.com/Abdelrahman1144/channel-editor/tree/main/channel-files). The file list and file bytes are unchanged.

The source carries **no explicit licence**. These files are hosted here only so the app does not depend on another account staying public. If the source states a licence later, or asks for the files to be taken down, this folder should be updated or removed to match.

The original manifest also carried that app's own control fields (licensing switch, device bans, forced-update pointer, contact and donation details, a firmware catalogue). They are not part of this mirror: this app reads only `base` and `files`, and those fields belong to the other app.

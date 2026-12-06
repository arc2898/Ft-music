# Spotify integration (phase 9)

The browser extension owns the Spotify session; the page receives results only.

## Spotify

`extension/lib/spotify.ts`, with the app side in `app/src/data/spotify/`.

### Tokens

The user's own open.spotify.com session. `sp_dc` stays in the browser's jar; the tokens minted from it stay in the extension.

- `/api/token` is signed with the web player's TOTP, as `DesktopSpotifyToken` does it (SHA-1, 30 s steps, the secret's character codes XORed with `index % 33 + 9`).
- The secret is read from the web player's bundle, `{secret:'…',version:N}`, newest first. The desktop's table had fallen behind (v12; the live one was **v61** on 2026-10-16). The table stays as the fallback. A `totpVerExpired` answer rereads the bundle once.
- `sp_dc` is sent as a `Cookie` header from a session rule (id 303) that only matches the extension's own `/api/token` request, and only for as long as that request takes.
  - Measured: `credentials: 'include'` from the worker didn't carry it under any SameSite setting (Chromium headless). A bogus `sp_dc` sent this way is answered 401, so the header route provably reaches Spotify.
  - The same route works in Firefox.
- Every use checks that the cookie is still the one the token was minted from. `cookies.onChanged` didn't fire in testing, so this check, not the event, is what keeps an account switch safe.
- The client token is `SpotifyToken.clientToken`. It's best-effort; requests go without it if minting fails.
- Android mints in a WebView because a self-signed token was refused downstream there. From a real browser the self-minted token reads the library, liked songs and canvases (checked in the user's Chrome: 32 playlists, 94 liked songs, a canvas for "Espresso").

### Queries

All go through Pathfinder (`api-partner.spotify.com/pathfinder/v2/query`). Hashes are read live from the bundle; the Kotlin constants are the fallbacks.

| Operation | Use | Where its hash lives |
|---|---|---|
| `libraryV3` | the library's playlists (Liked Songs is added first, as on the phone) | main bundle |
| `fetchPlaylist` | a playlist's tracks and cover | main bundle |
| `fetchLibraryTracks` | Liked Songs | main bundle |
| `profileAttributes` | the account's name and avatar | main bundle |
| `canvas` | a track's Canvas (`SpotifyCanvasQuery`) | main bundle |
| `searchTracks` | finding a YouTube track's Spotify counterpart, for its canvas | the `xpui-routes-search` chunk, found through the bundle's chunk table |

- On 2026-10-16 the bundle declared new hashes for `libraryV3` and `fetchPlaylist`; the old library hash still answered.
- "PersistedQueryNotFound" rereads the bundle once.
- `api.spotify.com/v1/search`, which `DesktopSpotifyCanvas` used, answers the web player's token with 429, signed in or not. It isn't used.

### In the app

- **Sidebar.** A Spotify section, once signed in: All Spotify Playlists (`/spotify`), then each playlist.
- **A playlist** (`/spotify/playlist/:id`) is an ordinary playlist page, as `MainViewModel.openSpotifyPage` makes it.
  - Spotify's rows go up at once, marked as still matching.
  - Six at a time, each is matched to YouTube Music (`SpotifyImporter.matchTrack`): the `TrackMatcher` best of a Songs search for "title artist", else the first hit.
  - A row that finds nothing stays listed, dimmed, and can't be played; the queue skips it.
  - Rows are kept per account and playlist for the session. Matching pauses while the page is closed.
- **Import to YouTube Music** makes a private playlist of the matched songs (InnerTube `playlist/create`, as `YtMusicRepository.createPlaylist`). It asks once before writing to the account, and only appears when signed in to YouTube Music.
- **Canvas** plays behind the Lyrics panel, dimmed, muted and looping, and pauses with the music. It isn't looked up at all with reduced motion, on Save-Data or cellular connections, or with the Canvas setting off (Extension page → Spotify).
- **`app/src/data/match/trackMatcher.ts`** is a port of `TrackMatcher.kt`, tested with the cases from `SourcesTest.kt`. The addons phase will use it too.

## Verified

- **Spotify, in the user's Chrome** (page context, before the extension had it): a self-minted token is non-anonymous and reads the library and a canvas.
- **Spotify, in Chromium and Firefox with the extension:**
  - the bridge reports both capabilities;
  - signed out reads as signed out;
  - a bogus `sp_dc` reaches Spotify (401) and is reported as an expired session;
  - the per-request cookie rule is gone afterwards.
- **Spotify pages, with the bridge stubbed from the captured "This Is Kanye West" playlist** (`fixtures/spotify/fetch-playlist.json`) and real YouTube Music search:
  - all 25 rows matched;
  - a double-click plays that row with the playlist as the queue;
  - the sidebar and the grid render.

## Not done or not verified

- **The real Spotify account through the extension** (playlists, matching, Canvas) waits for the user to reload the extension at 0.4.0.
- **Import to YouTube Music** writes to the account and wasn't run.
- **Canvas** only shows in the Lyrics side panel; the full-screen player stands on the artwork's mesh instead.
- **Importing a public playlist by link** (`SpotifyImporter.extractPlaylistId` and the embed page) isn't built; the library covers the signed-in case.

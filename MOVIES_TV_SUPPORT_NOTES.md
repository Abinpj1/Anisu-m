# Movies and TV catalogue changes

This fork adds a TMDB-backed movie and TV catalogue while keeping the existing anime catalogue and visual components.

## What changed

- Added TMDB trending movie and TV rows to Home. They appear after a TMDB API key is saved in Settings > Metadata > TMDB API key.
- Added TMDB multi-search results to the existing unfiltered Search flow, alongside AniList results.
- TMDB entries carry their own title, poster, backdrop, overview, genres, release year and rating.
- TMDB entries open the existing Details screen. The existing cross-source title matcher then searches all installed extension sources; it does not restrict playback to CloudStream or Aniyomi.
- CloudStream loading now includes Movie, TvSeries, AsianDrama and Cartoon providers in addition to the existing anime types. Its existing MovieLoadResponse and TvSeriesLoadResponse adapters supply movie and series episodes/streams.
- Aniyomi sources remain loaded through the existing AnimeCatalogueSource adapter. The existing cross-source matcher already has a single-item fallback for movie-style sources that return no episode list.

## Setup

1. Build/install the fork.
2. Open Settings > Metadata > TMDB API key.
3. Paste either a TMDB v3 API key or v4 Read Access Token and save.
4. Return to Home; Trending Movies and Trending TV Shows should load. Search can also return TMDB movie/TV results.
5. Install compatible movie/TV extensions from either supported extension system. A TMDB title is matched against installed sources by title when its Details page opens.

The key is stored in the app's local preferences and is not embedded in this source archive.

## Verification note

The source changes were reviewed for integration points and Kotlin syntax, but a full Android/Gradle compile was not possible in the editing environment because the Gradle 8.9 wrapper distribution could not be downloaded. Run the repository's existing GitHub Actions build before treating the APK as verified. If compilation fails, use the Actions log to identify the first Kotlin/Gradle error before installing the APK.

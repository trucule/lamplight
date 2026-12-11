# Lamplight

A small Android TV client for Emby, Jellyfin and Plex servers. One Kotlin app runs on Google TV and on Fire OS.

This is an independent project. It is not affiliated with or endorsed by Emby, Jellyfin or Plex.


## Screenshots

| Home | Discover |
| --- | --- |
| ![Home screen](docs/screenshots/home.png) | ![Discover screen](docs/screenshots/discover.png) |

| Sign in | Profiles and playback defaults |
| --- | --- |
| ![Sign-in screen](docs/screenshots/sign-in.png) | ![Profiles screen](docs/screenshots/profiles.png) |

| A title's page |
| --- |
| ![Detail screen](docs/screenshots/detail.png) |

The account and server names in these pictures are placeholders.

## What it does

- Choose Emby, Jellyfin or Plex on the sign-in screen. Emby and Jellyfin sign in with a server address, username and password. Plex signs in with a code you enter at plex.tv/link, then lists every server the account can use, its own and those friends share with it.
- Add as many servers as you like from Profiles. Each sign-in is saved with its server, so switching profile is also how you switch server.
- The buttons along the top of Home can be rearranged. Hold Select on one to pick it up, move it with Left and Right, and press Select to put it down.
- An address with no port, or with port 443, is treated as https.
- Profiles: every sign-in is saved with its server, and you switch between them without signing in again. Profiles can be on different servers and different kinds of server. Tokens are saved and passwords are not.
- Home screen with Continue watching, Next up, Recently added and Libraries.
- Poster cards show a check mark when watched and a bar for partly watched items.
- One browse screen for every library and for server-wide search, with a search box and a row of filter chips: type, unwatched, favorites, genre, decade and sort.
- Voice search through a microphone button beside each search box. Devices with the Android speech recognizer (Google TV, phones, tablets) listen directly. Fire OS does not offer voice input to apps, so there the button shows a QR code and address for a page to open on a phone on the same Wi-Fi. What is typed or spoken on the phone becomes the search. The page is served only while that panel is open, takes search text only, and its address carries a fresh random code each time.
- Picture options during playback: resolution, frame rate and version. Press Menu, or press Up while the player's controls are hidden. The server converts the stream to fit.
- Default audio and subtitle languages, set on the Profiles screen, replace the track a file or server marks as default. The audio track can also be changed during playback from the same options panel.
- Tablets and phones: the same screens work by touch, in landscape. Screens shorter than a television picture are drawn smaller so whole layouts fit. This part is new and less tested than the television side.
- Live TV is one menu entry, whether the channels come from the media server, from playlists or both.
- Live TV playlists (builds from this repository only, not the app store versions): add the address of an M3U playlist, and of an XMLTV guide if there is one. Channels can be filtered by the playlist's groups. Playlists work with no media server at all, or beside any of them. Lamplight supplies no channels.
- Back closes the player's controls or options first, and leaves the video only from a bare picture.
- Grids load more as you scroll and keep their place when you come back from a detail page.
- Detail pages with resume, start over, watched, favorite, and audio and subtitle pickers. The picks apply to direct streams and to server transcodes.
- Series pages with seasons and episodes. When an episode ends, the next one starts after a 10 second countdown.
- A version picker when the server holds a title more than once, for example in 4K and in 1080p.
- Suggestions drawn only from your library: rows on Home based on what you watched, and "More like this" on each title's page.
- Discover: connect a Seerr requests server to see what is popular, watch what is already on your server, and request the rest. Filter chips narrow it to movies or series, to what is on your server, to a genre, or to a streaming service. Requested titles appear in the rest of the app only once they have arrived.
- Skip intro button while the intro plays, on servers that have intro markers.
- Live TV: recordings, and a guide with one row per channel covering the next three hours.
- Music: album grids with the same search and filters, album pages, and album playback that carries on while you browse, with a mini player along the bottom.
- Playback of the original file when the device can decode it, and server HLS transcoding when it cannot.
- Audio passthrough for Dolby and DTS when the TV or receiver reports support.
- Progress reporting, so resume and watched state stay in sync with other Emby clients.

Not included: scheduling recordings, scrolling the guide past three hours, browsing music by artist or playlist, music that keeps playing after you leave the app, photos, Plex live TV, Plex Home user switching, and Emby Connect sign-in.

## Connecting a requests server

Discover needs a Seerr server (the successor to Overseerr and Jellyseerr). Open Discover from Home and fill in:

- **Requests address**: where you open Seerr in a browser, for example `requests.example.com`. An address with no port is treated as https.
- **Email or username, and password**: the account you sign in to Seerr with in a browser. Lamplight asks the server which kinds of account it accepts. An email address signs in as a local Seerr account. A username signs in as an Emby or Jellyfin account, when the server allows that. Lamplight sends the credentials once and keeps only the session it gets back, which lasts about 30 days.

With a Plex profile there is no name or password. Lamplight signs in to Seerr with your Plex account.

API keys are not supported. Disconnect, on the Discover screen, forgets the session. When the server accepts 4K requests, a title's page offers "Request in 4K" as well.

## What differs by server

| | Emby | Jellyfin | Plex |
|---|---|---|---|
| Sign-in | Username and password | Username and password | Link code |
| Favorites | Yes | Yes | No |
| Live TV and guide | Yes | Yes | No |
| Skip intro | Chapter markers | Media segments (10.10 and later) | Intro markers |
| Direct play decision | Made by the server | Made by the server | Made by the app from the file's codecs |
| Filter chips | All | All | One item type at a time |

Jellyfin support targets 10.9 and later. Requests use the `Authorization: MediaBrowser` header and no `/emby` prefix, which is what Jellyfin 12 requires.

## Look and feel

- The artwork carries the color. The interface uses five tones: ink, slate, mist, paper and one lamp yellow for progress and the main action on a screen.
- Type is Barlow, with Barlow Condensed for titles. Both are bundled under the SIL Open Font License (see `FONT-LICENSE.txt`).
- Home and detail pages put the focused item's backdrop behind the screen, with its title, facts and summary at the top left.
- Libraries are buttons along the top of Home, next to Search and the profile.
- Coming Back to a screen puts focus on the card you left. Screens redraw from their last content at once and refresh underneath.
- A show opens on the season you are in, with a button for the next episode. In the episode row, select plays and holding select opens the episode's page.
- Errors say what happened and offer Try again.

## Build

1. Install Android Studio and open this folder.
2. Let Gradle sync. Accept any SDK downloads it asks for.
3. Run `./gradlew assembleRelease`.

The APK is written to `app/build/outputs/apk/release/app-release.apk`. It is signed with the test key in this repository, which is public. Store releases need a private key.

## Install on a TV

1. Turn on developer options.
   - Fire TV: Settings > My Fire TV > About, then press select on the device name 7 times.
   - Google TV: Settings > System > About, then press select on the build number 7 times.
2. Turn on ADB debugging in developer options. Note the device IP address from the network settings.
3. From the computer:

```
adb connect <tv-ip>:5555
adb install -r app/build/outputs/apk/release/app-release.apk
```

A build from this repository is named "Lamplight With IPTV" and has the package name `com.etducky.lamplight.full`, so it installs beside the app store version and cannot be submitted to a store in its place.

Repeat step 3 for each device. Run `adb disconnect` between devices, or pass `-s <tv-ip>:5555` to `adb install`.

## Checks

```
./gradlew test      # unit tests for stream selection, filters and JSON mapping
./gradlew detekt    # fails on any function with cyclomatic complexity of 10 or more
./gradlew check     # both of the above plus Android lint
./gradlew mutationTest   # changes the logic one piece at a time and checks that a test notices
```

The complexity limit is set in `config/detekt.yml`.

Mutation tests run on every push and the build fails below a score of 95 percent. They cover the
logic in the `data` package. Three kinds of code are left out. Classes that only hold values are
marked `@DoNotMutate`. Classes that talk to a network or to Android storage (the server clients,
the session, the phone search link and the playlist loader) are excluded in `app/build.gradle.kts`.
Null checks the compiler adds for Kotlin callers are compiled out of the mutation run. The mutants
that still survive are checks the compiler generates inside coroutines and around JDK string calls,
which no test can make fail.

## Layout

```
app/src/main/kotlin/com/etducky/lamplight/
  LamplightApp.kt          app-wide session and API objects
  MainActivity.kt       hosts the Compose UI
  data/
    Models.kt           Emby JSON shapes
    Session.kt          saved server address and token
    MediaServer.kt      what every kind of server must provide
    EmbyServer.kt       Emby and Jellyfin
    PlexServer.kt       Plex
    PlexModels.kt       the shape of Plex's answers
    PlexMapping.kt      translation between Plex's shapes and the app's
    Seerr.kt            the requests server behind the Discover section
    DeviceProfile.kt    what the device tells the server it can play
    Browse.kt           filter chips and their translation into query parameters
    Guide.kt            lays programs out across the guide window
    Playback.kt         picks direct stream or transcode from the server's answer
  player/
    DeviceCodecs.kt     reads decoder and passthrough support from the device
    Players.kt          shared player setup and progress reports
    PlayerScreen.kt     video, recordings and live channels, skip intro, next episode
    MusicPlayer.kt      the app-wide music player
    NowPlayingScreen.kt full-screen music view
  ui/
    Nav.kt              routes
    Theme.kt            colors, type, and the one button and one card style
    Focus.kt            remembers where the remote was on each screen
    Loading.kt          loading, cached redraw, errors with retry
    Components.kt       artwork, backdrop, poster and landscape cards, rows, grids
    Paging.kt           page-at-a-time loading and the grid cache
    Filters.kt          the chip row and its pickers
    BrowseScreen.kt     search box, voice button, chips and grid
    MiniPlayer.kt       music bar shown while browsing
    DiscoverScreen.kt   popular titles, search, and the request page
    LoginScreen.kt  ProfilesScreen.kt  HomeScreen.kt  DetailScreen.kt  LiveTvScreen.kt  AlbumScreen.kt
```

## Known limits

- An audio or subtitle pick is made on the detail page before playback. During a transcode it cannot be changed from inside the player.
- Plain http is still accepted for servers addressed by another port, such as 8096.

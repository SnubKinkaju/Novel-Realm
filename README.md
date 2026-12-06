# Novel Realm

Novel Realm is a reading app for web novels, with a community around the books. Readers build their library, read in a reader they tune to their taste, and talk about what they read with other readers, down to a single paragraph.

> [!NOTE]
> Novel Realm ships with no content and is affiliated with no source. Whoever runs it chooses the source they connect and is responsible for what it caches: personal use only, respect the rights of authors and publishers, and support official releases.

## What it does

- **A library.** Every novel you follow, sorted by reading status and by your own categories, with new chapters flagged as they come out.
- **A reader.** Themes, fonts, sizes and margins to your taste; it remembers exactly where you stopped in each chapter, keeps your history, and downloads chapters for offline reading.
- **A community.** Comment at the end of a chapter or on a single paragraph, react, review and rate novels, save quotes and share them as cards, follow other readers, post in a feed about what you read, and message each other.

The Android app has every feature; the web site covers reading, the library, reviews, the notification bell and the account.

## How it works

```mermaid
flowchart LR
  app["Android app"] --> api["API"]
  web["Web site"] --> api
  api --> db[("Database")]
  api --> source["Novel source"]
```

One server runs the API and its database. The API keeps a copy of the novels from the source it is connected to, so reading never depends on the source being up, and stores everything readers create: libraries, progress, comments, messages. The Android app and the web site are two clients of the same API. The app reaches the server over HTTPS from anywhere, and offers its own updates when a new release is out.

## Usage

To use the app, install the APK of the [latest release](https://github.com/SnubKinkaju/Novel-Realm/releases/latest) on an Android phone and create an account.

To run it yourself, install [mise](https://mise.jdx.dev) and Docker, then:

```bash
mise trust && mise install   # the pinned tools
mise dev:setup               # settings, Android SDK and emulator; asks before each step
mise stack:up                # the database, the API and the web site
mise app:run                 # the app on an emulator or a plugged-in phone
```

The web site opens at http://localhost:5173. `mise tasks` lists every command.

## Documentation

[Read the documentation](docs/) for the architecture, the configuration and the deployment.

## License

[Apache License 2.0](LICENSE). Parts of the Android app are adapted from [Mihon](https://github.com/mihonapp/mihon), under the same license.

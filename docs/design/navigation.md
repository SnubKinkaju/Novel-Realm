# Navigation

This page maps the screens of the Android app: the five tabs of its shell, the screens that open above the shell, and the links and notifications that lead into them. The routes are the serialisable `NavKey` types of Navigation 3, held in back stacks the app owns, `core/ui/backstack/`; the root back stack lives in `app/root/AppNavHost.kt` and `app/navigation/`, and the tabs in `app/shell/`, under `apps/mobile/app/src/main/java/com/novelrealm/mobile/`. [The Android app](../architecture/mobile.md) explains the layers these screens belong to, and the [Glossary](../architecture/glossary.md) maps each label of the interface to its name in the code.

The following diagram shows the tabs and the first-level screens they open:

```mermaid
flowchart TB
  accTitle: The tabs and the first-level screens of the app
  accDescr: The shell holds five tabs, Library, Recents, Explore, Feed and Profile. Library and Recents open a novel or the reader, Explore opens a novel or a public profile, the Feed opens a post, the composer or the messages, and the Profile opens the settings. A novel opens the reader and its reviews, and the bell of every tab opens the inbox.
  subgraph shell["Shell: the five tabs"]
    library["Library"]
    recents["Recents"]
    explore["Explore"]
    feed["Feed"]
    profile["Profile"]
  end
  novel["Novel"]
  reader["Reader"]
  reviews["Reviews"]
  member["Public profile"]
  post["Post"]
  composer["Composer"]
  messages["Messages"]
  inbox["Inbox"]
  settings["Settings"]
  library --> novel
  library --> reader
  recents --> reader
  explore --> novel
  explore --> member
  feed --> post
  feed --> composer
  feed --> messages
  profile --> settings
  novel --> reader
  novel --> reviews
  shell -- "Bell" --> inbox
```

## The tabs

The app opens on the shell, `ShellRoute`, whose bottom bar holds five tabs in a back stack of their own: the library stays at its bottom, the current tab sits over it, and a tab left for another keeps its screens until it is chosen again; on a wide screen the bar becomes a rail beside the content. The following table describes each tab, with the label the bar shows:

| Tab | Label | Route | What it holds |
|---|---|---|---|
| Library | **Bibliothèque** | `LibraryRoute` | The shelves of the library and their selection, with the library tasks (manage, file, filters, display, destination) that open inside the shell through `LibraryTaskRoute`. |
| Recents | **Récents** | `RecentsRoute` | Two pages, Updates (**Nouveautés**) and History (**Historique**); the tab opens on Updates. |
| Explore | **Explorer** | `ExploreRoute` | The catalogue of novels with its search and filters, and the way to other readers' profiles. |
| Feed | **Fil** | `FeedRoute` | The feed of posts; its bar opens the composer and the messages, and a dot on the tab marks unread messages. |
| Profile | **Profil** | `ProfileRoute` | The member's own profile and the way to the settings; the tab shows the member's avatar in place of an icon, ringed while it is selected. |

Switching tabs keeps the state of each tab, and tapping the selected tab again scrolls it back to the top. Every tab's bar shows the bell, whose badge counts the unread notifications and which opens the inbox above the shell. `TopLevelDestination` declares the five tabs, in this order, and their labels and icons.

System back, the predictive gesture included, closes the topmost transient element first, as in Mihon: the keyboard, then a menu, a sheet or a dialog, then a search or a selection, and only then the screen. Back on a tab other than the library goes back to the library, and back on the library leaves the app. The shell and the page of a novel stay composed under the screens opened over them (`RetainedDisplay` in `core/ui/navigation/`); while covered they only keep their composition, so their back handlers, and the one of the tabs' back stack (`StartedNavDisplay`), give back up to the screen shown.

## Screens above the shell

Every other screen opens full screen above the shell, so it has no bottom bar and the shell comes back as it was when the screen closes. The following table lists the first-level screens and where they open from:

| Screen | Route | Opened from |
|---|---|---|
| Novel | `NovelDetailRoute` | A cover in the library, Recents, Explore, a post or a profile |
| Reader | `ReaderRoute` | A novel, the continue action of the library, Recents, or a notification about a chapter or a comment |
| Reviews | `ReviewsRoute` | A novel |
| Search by term or genre | `NovelLookupRoute` | A term or a genre on the page of a novel |
| Public profile | `PublicProfileRoute` | A member's name or avatar anywhere, and the reader search |
| Post | `PostRoute` | The feed, a profile or a link |
| Composer | `ComposerRoute` | The feed, or a quote card made in La Forge |
| Forge | `ForgeRoute` | A passage selected in the reader, to make a quote card |
| Messages | `MailboxRoute`, `ConversationRoute`, `NewMessageRoute` | The feed, a profile, a shared post or a message notification |
| Inbox | `InboxRoute` | The bell of any tab, or a notification without a target |
| Settings | `SettingsRoute` and its sub-screens | The profile |

The settings open their own sub-screens: appearance, reader settings, account and profile editing, library, downloads and storage, notifications, privacy and blocked members, advanced settings, about and licences, and a search across all of them. Their routes are declared in `app/navigation/settings/` and `app/root/AppNavHost.kt`. Forward and back navigation between these screens slide along one axis, and a switch of tab fades through in place, as [Design system](design-system.md#movement-and-touch) describes.

## Deep links

The app declares the `novelrealm` scheme in `apps/mobile/app/src/main/AndroidManifest.xml`, for the hosts `members` and `posts`. The following table gives what each link opens:

| Link | Opens | Route |
|---|---|---|
| `novelrealm://members/<id>` | The public profile of a member | `PublicProfileRoute` |
| `novelrealm://posts/<id>` | A post of the feed | `PostRoute` |

The identifier is a positive integer, and a link with any other host, a port or user information is ignored (`socialDestination` in `app/root/AppRootScreen.kt`). A link reaches the app when it starts and while it runs, since the activity is `singleTop` and listens for new intents.

A tap on a push notification enters the back stack the same way, through `routeOf` in `app/navigation/inbox/NotificationDestinations.kt`: a direct message opens its conversation, a notification about a chapter opens the reader at that chapter, at the commented block or with its comments open, a notification about a novel opens the novel, and any other notification opens the inbox. [Notifications](../features/notifications.md) explains where these notifications come from.

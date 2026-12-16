# Design system

A Novel Realm page starts with its content. A book jacket gives a shelf its colour, a chapter title and its first lines identify a reading session, and the canvas, cards and navigation around them use neutral surfaces. The reader chooses an accent for actions and selection, and a separate paper and type setting for the chapter itself. This page explains the tokens behind that look, the Nr kit that carries them in the Android app, and how the web site follows them; [Navigation](navigation.md) maps the screens.

The tokens of the app are the Kotlin objects of `core/designsystem/theme/NrSharedTokens.kt` and `core/designsystem/elevation/NrElevation.kt`, under `apps/mobile/app/src/main/java/com/novelrealm/mobile/`. The web site keeps its own in `apps/web/src/styles/index.css`, with the accents in `apps/web/src/modules/preferences/constants/accent.constants.ts` and the colours of the reading statuses in `apps/web/src/modules/shelving/constants/reading-status.constants.ts`. Much of the kit is adapted from Mihon, which [Build the Android app on Mihon](../decisions/0012-build-the-android-app-on-mihon.md) records along with the principles of simplicity the app follows.

## Colour and depth

A flat list sits directly on the canvas, a group of controls has a subtle background, a collapsed bar casts a small shadow over the content moving beneath it, and menus and sheets use the raised surface. Android maps these roles onto Material 3, including its surface container scale, and `NrElevation` gives the five physical elevations: 0, 1, 3, 6 and 8 dp for a flat surface, a raised one, a bar, a menu and a modal. The following table gives the neutral roles of `NrSharedTokens.Light` and `NrSharedTokens.Dark`:

| Role | Light | Dark |
|---|---|---|
| Canvas | `#FAFAFA` | `#0A0A0C` |
| Surface | `#FFFFFF` | `#17171B` |
| Subtle surface | `#F4F4F5` | `#232329` |
| Raised surface | `#FFFFFF` | `#232329` |
| Main ink | `#0A0A0C` | `#F4F4F5` |
| Secondary ink on canvas or surface | `#71717A` | `#A1A1AA` |
| Secondary ink on subtle surfaces | `#63636D` | `#A1A1AA` |
| Divider | `#E4E4E7` | `#3F3F46` |
| Functional outline | `#63636D` | `#85858F` |

The same objects hold the pairs of ink and surface for success, warning and danger, and the foreground on a filled accent, `#0A0A0C` in both modes. Links, focused controls and the active navigation label use the action ink of the accent, and each accent also has a soft surface for selections. A selected tab combines an indicator, a heavier label and a filled icon, and a tab badge shows up to 99 before it reads 99+. `NrAppearanceTest` checks that the labels on fills and on neutral surfaces, the status pairs and the button labels under hover and press keep a readable contrast.

The account chooses one of six accents. The following table gives the fills and action inks of `NrSharedTokens.Accents`, with the French label the settings show:

| Accent | Label | Light fill | Light action ink | Dark fill and action ink |
|---|---|---|---|---|
| crimson | **Cramoisi** | `#F43F5E` | `#BE123C` | `#FB7185` |
| ember | **Braise** | `#F97316` | `#9A3412` | `#FB923C` |
| amber | **Ambre** | `#F59E0B` | `#92400E` | `#FBBF24` |
| emerald | **Émeraude** | `#10B981` | `#065F46` | `#34D399` |
| azure | **Azur** | `#3B82F6` | `#1D4ED8` | `#60A5FA` |
| violet | **Violet** | `#8B5CF6` | `#6D28D9` | `#A78BFA` |

Crimson is the default. The accent colours the Novel Realm palette, the one the app opens with, and the **Apparence** screen of the settings offers other palettes beside it, taken from Mihon: **Dynamique**, the Material You colours of the wallpaper from Android 12; **À partir de la bannière**, a scheme drawn from the colour of the member's banner; and thirteen fixed schemes, from Catppuccin to Monochrome, in `core/designsystem/colorscheme/`. A **Noir pur** switch turns the dark canvas black. The theme mode, the accent, the palette and the black switch are synced preferences, which `UiPreferences` keeps under the keys the server knows them by, so that the sync of a profile carries them from one device to another, as [The Android app](../architecture/mobile.md#the-shared-core) explains.

The web site uses the same six accents and the same French labels in `accent.constants.ts`, where the accent setting of the profile overrides `--primary` and `--primary-active` at run time. Its values match the fills of the app, except amber, which the site draws as `#F5B301`, and its light theme serves the sign-in pages while the rest of the site is dark. A reading status carries one colour on the web, the dot of its pill: the accent for **En cours**, blue for **À lire**, green for **Terminé** and gold for **En pause**.

## Type, space and shape

Android uses the system font family, through Material's default typography, and the web site uses Sora for headings and Figtree for interface text. The following table gives the roles of `NrSharedTokens.Type`, in size and line height in sp, and where each one appears:

| Role | Size and line | Weight | Where it appears |
|---|---|---|---|
| display | 32/40 | 700 | The display title that opens a page |
| headline | 28/36 | 700 | The title of a tab |
| title | 22/28 | 600 | A compact page title |
| section | 18/24 | 600 | A section title |
| item | 16/22 | 600 | The title of a card or a row |
| body | 16/24 | 400 | Body copy |
| secondary | 14/20 | 400 | Secondary text |
| label | 14/20 | 600 | The label of an action |
| meta | 12/16 | 500 | Chapter numbers, reading times and counts |

The posts of the feed read in one size, 15/20, and the post a page is about in 17/24 (`core/designsystem/theme/Typography.kt`): their hierarchy comes from weight and colour rather than size.

Space follows the steps of `NrSharedTokens.Space`, from 2 to 48 dp. A page has 16 dp side gutters on a phone, 24 dp from 600 dp of available width and 32 dp from 840 dp (`NrSpace.pageGutter`). Grid covers use a 2:3 crop. The radii run from 4 dp to the 16 dp of a card, the 24 dp of a large editorial image and the 28 dp of a sheet along its top edge, and a touch target is at least 48 dp, the `touch` size of the tokens.

## Android foundations

`NovelRealmTheme` resolves the account's mode, palette, accent and motion into an `NrAppearance`, which its content receives and which the components of the kit take as their owner. The check `mobile-feature-design` inventories the calls of feature code that bypass the kit, and in a feature already migrated to it, its rule `feature-design-drift` asks for the kit families and the dimensions and colours of the resolved appearance.

The kit lives in the subpackages of `core/designsystem/`, one family per package. Most of its components carry the `Nr` prefix, while those adapted from Mihon, such as the preference screens and the app bars, keep Mihon's names. The frame family is the centre: `NrScreen` draws a tab, a detail page, an immersive reader or a sheet body (`NrFrame.Tab`, `Detail`, `Immersive` and `Sheet`). A tab title collapses from 96 to 64 dp, a detail page can use a compact back bar or supply the visible height of its hero, the immersive frame overlays its controls so that revealing them keeps the chapter in place, and the sheet frame fits its contents, opens partially or expands. The tab shell reserves the measured bottom bar and hands the remaining space to its destination, and content receives `PaddingValues` for the measured chrome, which a lazy list uses as `contentPadding`.

The frame also carries the state of a screen. Loading, empty, error and offline phases (`NrPhase`) share it, and a refresh with retained data leaves the list visible. A notice of `NrNoticeQueue` lasts four seconds, or six when it offers an action, which Android's accessibility timeout may lengthen; a reversible operation supplies its own notice ID and receives the result when the reader taps **Annuler**, closes the notice or lets it expire.

Around the frame, the other families group by purpose. Actions are `NrButton` (primary, secondary, tonal, text and destructive), `NrIconButton` with its checked state, pills, choice rows and segments, menus and the long-press lift; buttons keep their accessible name while busy. Content is drawn by `NrText`, `NrIcon`, `NrSurface`, avatars, badges, rows, grids, charts, skeletons and the spoiler veil. Fields, editors and the preference screens adapted from Mihon serve the settings and the composers, and bars, tabs, pagers and sheets build the chrome. Book identity, account identity and discussion belong to the shared components of `core/ui`, which [The Android app](../architecture/mobile.md#the-shared-core) describes.

The brand family, `core/designsystem/brand`, draws the logo inside the app. `NrQuill` is the quill of the launcher icon, framed alone in `res/drawable/ic_quill.xml` and tinted with the accent of the theme, so that it follows every palette where the launcher keeps its own blue. `NrBrandLockup` sets it above the wordmark, in the heaviest weight of the system font drawn tight, and above a tagline in spaced capitals, as the banner of the project does. The sign-in and the sign-up open on it, over a halo of the accent behind the brand (`feature/auth/stage/AuthStage.kt`).

## Movement and touch

`NrMotion` follows Android's animation scale, which the app observes while it is open: at full scale the app animates, an intermediate scale gives brief fades, and zero shows each destination at once. The following table gives the durations of `NrSharedTokens.Duration`:

| Token | Duration | Use |
|---|---|---|
| `fast` | 100 ms | The colour of a press, and every effect in reduced motion |
| `normal` | 180 ms | The default effect |
| `enter` | 240 ms | A screen that comes in |
| `exit` | 160 ms | A screen that leaves |
| `fadeThrough` | 200 ms | A switch of tab |

Spatial movement uses springs: a firm one for controls, a softer one for selections and a critically damped one for sheets, all replaced by a snap outside full motion. Forward and back navigation move along the same horizontal axis in opposite directions, while a switch of tab fades through in place, as in Mihon. Progress indicators and skeletons animate only at full motion and stay still otherwise.

Discrete interactions have distinct tactile feedback in `NrHaptics`: a long press, a text handle crossing a word, a tick, the step of a stepped control, a refusal at the end of a gesture and a confirmation each map to a native feedback type, with a fallback on older versions of Android. The caller emits it at the transition, and ordinary tab navigation uses visual feedback only.

## The reader's ambience

The reader has its own ambience, independent of the theme of the app, and it is a setting of the account like the others. The following table gives the four reader themes of `ReaderTheme` (`core/preference/reader/ReaderSettings.kt`) and their colours (`feature/reader/style/ReaderStyle.kt`):

| Reader theme | Identifier | Background | Text |
|---|---|---|---|
| **Clair** (the default) | `clair` | `#FDFDFD` | `#1A1A1E` |
| **Sépia** | `sepia` | `#F4ECD8` | `#433422` |
| **Sombre** | `sombre` | `#17171B` | `#D6D6DB` |
| **Noir profond** (OLED) | `oled` | `#000000` | `#BFBFC6` |

The identifiers are those of the web site, since both clients store the reader settings in the same field of the account. [Reading](../features/reading.md#reader-settings) lists the other settings of the reader.

## Debug catalogue

The debug application holds a catalogue of the kit, `com.novelrealm.mobile.app.catalog.CatalogActivity`, in the debug source set. Its settings control light or dark mode, the six accents, movement and a compact width. The overview pairs a book grid with a day of reading history, and the family list opens interactive examples of the tokens, the controls, the frames and their states, the galleries adapted from Mihon and a discussion over sepia paper. The examples use local data and jackets of `res/drawable-nodpi`, two of which reproduce public-domain prints by Katsushika Hokusai: [The Great Wave off Kanagawa](https://commons.wikimedia.org/wiki/File:The_Great_Wave_off_Kanagawa.jpg) and [Fine Wind, Clear Morning](https://commons.wikimedia.org/wiki/File:%E3%80%8C%E5%AF%8C%E5%B6%BD%E4%B8%89%E5%8D%81%E5%85%AD%E6%99%AF_%E5%87%B1%E9%A2%A8%E5%BF%AB%E6%99%B4%E3%80%8D-South_Wind%2C_Clear_Sky_%28Gaif%C5%AB_kaisei%29%2C_also_known_as_Red_Fuji%2C_from_the_series_Thirty-six_Views_of_Mount_Fuji_%28Fugaku_sanj%C5%ABrokkei%29_MET_DP141062.jpg).

Each family is one `CatalogFamily` entry, declared in its own file of the `catalog*` packages of the debug source set, so a family owner can extend its example independently. The activity accepts the extras `dark` (boolean), `accent` (an accent identifier), `theme` and `pureBlack` (a palette and its black switch) and `page` (`overview`, `families`, `shell` or the title of a family). The shell page opens the real navigation of the app with the chosen preview palette, while the account keeps its saved appearance. For example, the following command opens the shell in dark mode with the azure accent:

```bash
adb shell am start -n com.novelrealm.mobile/.app.catalog.CatalogActivity --ez dark true --es accent azure --es page shell
```

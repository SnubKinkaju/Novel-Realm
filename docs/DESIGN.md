# Novel Realm design

A Novel Realm page starts with its content. A book jacket gives a shelf its colour. A chapter title and its first lines identify a reading session. The surrounding canvas, cards and navigation use neutral surfaces. The reader chooses one of six accents for actions and selection, and a separate paper and type setting for the chapter itself.

## Colour and depth

A flat list sits directly on the canvas. A group of controls has a subtle background. A collapsed bar casts a small shadow over the content moving beneath it. Menus and sheets use the raised surface. Android maps these roles into Material 3, including its surface container scale. The five physical elevations are 0, 1, 3, 6 and 8 dp.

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

The foreground for a filled accent is `#0A0A0C` in both modes. Links, focused controls and the active navigation label use action ink. Each accent also has a soft surface for selections. A selected tab combines an indicator, a heavier label and a filled icon. A tab badge shows up to 99+ and exposes the full unread count to accessibility services.

| Account accent | Light fill | Light action ink | Dark fill and action ink |
|---|---|---|---|
| crimson | `#F43F5E` | `#BE123C` | `#FB7185` |
| ember | `#F97316` | `#9A3412` | `#FB923C` |
| amber | `#F59E0B` | `#92400E` | `#FBBF24` |
| emerald | `#10B981` | `#065F46` | `#34D399` |
| azure | `#3B82F6` | `#1D4ED8` | `#60A5FA` |
| violet | `#8B5CF6` | `#6D28D9` | `#A78BFA` |

## Type, space and shape

Android uses the system family. The web uses Sora for headings and Figtree for interface text. A 32/40 display and a 28/36 tab title introduce the page. A compact page title is 22/28, a section title 18/24 and a card title 16/22. Body copy uses 16/24 or 14/20. Actions use a semibold 14/20 label. A 12/16 role carries the chapter number, reading time and count.

A compact page has 16 dp side gutters and a 12 dp gap between covers or rows. At 600 dp the gutter opens to 24, and at 840 dp to 32. Grid covers use a 2:3 crop with 12 dp corners. The compact history thumbnail is a 52 dp square. A card has 16 dp corners, a large editorial image 24 and a sheet 28 along its top edge. A pill button has a minimum touch target of 48 dp and grows with its label.

## Android foundations

`NovelRealmTheme` resolves the account's theme and accent. Its `LocalNrAppearance` carries the resulting colours and motion policy. The native Kotlin and CSS tables express the shared dimensions, type metrics, colours, durations and curves. Elevation, springs, system insets and haptics use the rendering platform's own units. [Kotlin tokens](../apps/mobile/app/src/main/java/com/novelrealm/mobile/core/designsystem/theme/NrSharedTokens.kt)

`NrScreen` draws a tab, detail page, immersive reader or sheet body. A tab title collapses from 96 to 64 dp. Detail pages can use a compact back bar or supply the visible height of their hero. The immersive frame overlays its controls, so revealing them keeps the chapter in place. The sheet frame fits its contents, opens partially or expands. The enclosing modal supplies the scrim, manages focus and handles dismissal. The tab shell reserves the measured bottom bar and hands the remaining space to its destination. Content receives `PaddingValues` for the measured chrome. A lazy list uses them as `contentPadding`.

Loading, empty, error and established offline conditions share the frame. A refresh with retained data leaves the list visible. A reversible operation supplies its own notice ID and receives the result when the reader taps Annuler, closes the message or lets it expire. An action-bearing notice allows six seconds before Android's accessibility time adjustment.

`NrButton` presents primary, secondary, tonal, text and destructive actions. `NrIconButton` also supports a checked state. Both retain their accessible name while busy. Keyboard focus has a distinct ring. `NrText`, `NrIcon`, `NrSurface` and `NrDivider` supply the smaller building blocks. Book identity, account identity and discussion belong to their respective content components.

## Movement and touch

A press changes the colour in 100 ms and compresses the control to 98 percent on a short spring. A selection travels with a slightly softer spring. Forward and back navigation move along the same horizontal axis in opposite directions. Android's animation scale is observed while the app is open. An intermediate scale uses a brief fade, and zero shows the destination immediately. Loading indicators have a static rendering in reduced motion.

Discrete interactions have distinct tactile feedback. An app-initiated long press, a handle crossing a word, a selection step and a successful explicit confirmation each have a native feedback type. The caller emits it at the transition. Ordinary tab navigation uses visual feedback.

## Debug catalogue

`com.novelrealm.mobile.app.catalog.CatalogActivity` runs in the debug application. Its settings control light or dark mode, the six accents, movement and the available width. The overview pairs a two-book grid with a day of reading history. The family list opens interactive buttons, typography, surfaces, selectors, frame states, navigation badges, motion, haptics and a discussion over sepia paper. The examples use local data. The two jackets reproduce public-domain prints by Katsushika Hokusai. [The Great Wave off Kanagawa](https://commons.wikimedia.org/wiki/File:The_Great_Wave_off_Kanagawa.jpg) and [Fine Wind, Clear Morning](https://commons.wikimedia.org/wiki/File:%E3%80%8C%E5%AF%8C%E5%B6%BD%E4%B8%89%E5%8D%81%E5%85%AD%E6%99%AF_%E5%87%B1%E9%A2%A8%E5%BF%AB%E6%99%B4%E3%80%8D-South_Wind%2C_Clear_Sky_%28Gaif%C5%AB_kaisei%29%2C_also_known_as_Red_Fuji%2C_from_the_series_Thirty-six_Views_of_Mount_Fuji_%28Fugaku_sanj%C5%ABrokkei%29_MET_DP141062.jpg)

Each family has one entry of type `CatalogFamily` in the debug source set. The choices, field, list, overlay and feedback examples each live in their own file. A family owner can extend its example independently. The activity accepts the extras `dark` (boolean), `accent` (account identifier) and `page` (`overview`, `families`, `shell` or the displayed family name). The shell entry opens the actual application navigation with the selected preview palette. The account keeps its saved appearance.

## Navigation

The five tabs are Bibliothèque, Récents, Explorer, Fil and Profil; Récents holds Nouveautés and Historique and opens on Nouveautés. The icon of Profil is the signed-in member's avatar, ringed while the tab is selected, and the profile leads to the settings. A novel, a review, the reader, a public profile and settings open above the tab shell. Reading statuses each pair a label with an icon for À lire, En cours, En pause and Terminé.

## Reader

The reader has its own ambience, independent of the theme of the app:

| Reader theme | Identifier | Background | Text |
|---|---|---|---|
| Clair (the default) | `clair` | `#FDFDFD` | `#1A1A1E` |
| Sépia | `sepia` | `#F4ECD8` | `#433422` |
| Sombre | `sombre` | `#17171B` | `#D6D6DB` |
| Noir profond (OLED) | `oled` | `#000000` | `#BFBFC6` |

Its settings, from a sheet in the reader and from the reader settings screen of the profile:

| Setting | Range | Default |
|---|---|---|
| Font | sans serif, serif, monospace (the system families) | sans serif |
| Font size | 14 to 30 sp | 17 sp |
| Line height | 1.3 to 2.4 times the font size | 1.6 |
| Space between paragraphs | 0.4 to 2.4 em | 1.0 em |
| Side margin (app only) | 0 to 40 dp | 20 dp |
| Justified text | on or off | off |
| Keep the screen on (app only) | on or off | on |
| Full screen, the bars come back on a tap (app only) | on or off | on |
| Comments in the text: marks in the margin of commented paragraphs and their threads | on or off | on |
| Reactions under paragraphs: emoji chips and the quick reaction bar of a double tap | on or off | on |

The comments and the reactions are two separate settings: a reader may want one without the other. Like the others, they are settings of the account, so turning one off on the phone turns it off everywhere.

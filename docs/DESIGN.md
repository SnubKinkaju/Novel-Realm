# Design of the Android app

This guide describes the visual identity of the Android app as it is built today, in the theme layer of `apps/mobile` and in the reader. It is a reference for changing a screen without breaking the identity; the code stays the source of truth for exact values.

## Principles

- **Content first.** Covers and text carry the colour; the interface around them stays neutral, near-black in dark mode and near-white in light mode.
- **One accent.** A single accent colour marks what is active or actionable: the primary button, the selected tab, the brand half of the wordmark. The user chooses it.
- **The identity of Novel Realm, not of the phone.** Material 3 dynamic colour (the wallpaper colours of Android 12 and later) is deliberately left out.
- **The same language as the web client.** The accents, the reader themes and the reader settings use the identifiers of the web client, because they are stored in the `preferences` field of the account: a change on one client shows on the other.
- **French interface.** Every label of the app is in French.

## Theme

The app uses Material 3 (`MaterialTheme`) with a colour scheme built from the brand neutrals and the accent the user picked. The theme mode is a setting of the Appearance screen: follow the system (the default), light, or dark.

### Neutrals

| Role | Dark | Light |
|---|---|---|
| Background | `#0A0A0C` | `#FAFAFA` |
| Surface | `#17171B` | `#FFFFFF` |
| Surface variant | `#232329` | `#F4F4F5` |
| Text and icons on background and surface | `#F4F4F5` | `#0A0A0C` |
| Secondary text (`onSurfaceVariant`) | `#A1A1AA` | `#71717A` |
| Outline variant | `#3F3F46` | `#E4E4E7` |

The comment sheet of the reader uses its own colder and deeper grey in dark mode, `#121214`, so that the discussion reads as a surface laid over the text.

> [!NOTE]
> Material 3 tints an elevated surface with `surfaceTint`, the primary colour by default: with the amber accent, sheets and menus turned a dirty yellow. The scheme sets `surfaceTint` to white in dark mode and to the surface itself in light mode, so that elevation lightens or casts a shadow without taking the accent's hue.

### Accents

Six accents, each a set of four shades taken from the Tailwind scale that the web client uses, so that both clients render the same colour.

| Accent | Identifier | 500 (base) | 600 (active) | 400 (light) | Container |
|---|---|---|---|---|---|
| Crimson, the default | `crimson` | `#F43F5E` | `#E11D48` | `#FB7185` | `#FFD9DE` |
| Ember | `ember` | `#F97316` | `#EA580C` | `#FB923C` | `#FFE0C7` |
| Amber | `amber` | `#F59E0B` | `#D97706` | `#FBBF24` | `#FCEBC4` |
| Emerald | `emerald` | `#10B981` | `#059669` | `#34D399` | `#C9F2E2` |
| Azure | `azure` | `#3B82F6` | `#2563EB` | `#60A5FA` | `#D4E3FF` |
| Violet | `violet` | `#8B5CF6` | `#7C3AED` | `#A78BFA` | `#E6DCFD` |

How the shades map onto the scheme:

- **Dark mode**: `primary` is the 400 shade, readable on a dark background, with dark text on it; `primaryContainer` is the 600 shade; `secondary` is the 500 shade.
- **Light mode**: `primary` is the 500 shade with white text on it; `primaryContainer` and `secondaryContainer` are the pastel container, with the 600 shade as their content colour.

### Typography

The app uses the system font through the Material 3 type scale; only `bodyLarge` is set explicitly (16 sp, line height 24 sp, letter spacing 0.5 sp). The wordmark writes "Novel" in the background's text colour and "Realm" in the primary colour, both bold.

### Shapes

Buttons, chips and avatars are mostly full pills or circles (50 percent corners). Cards, fields and covers use corners between 8 and 16 dp, and bottom sheets round their top corners.

## Navigation

A bottom bar holds four top-level destinations, in this order; the first is where the app opens:

| Destination | Label in the app | Content |
|---|---|---|
| Library | Bibliothèque | The novels of the user, by reading status and custom category. |
| Explore | Explorer | The catalogue, with search and genres. |
| History | Historique | The chapters read recently. |
| Profile | Profil | The account, its settings, the user's quotes and comments. |

The detail of a novel, its reviews, the reader, a public profile and the settings screens open above the bottom bar.

Reading statuses each have a label and an icon: À lire (plan to read), En cours (reading), En pause (paused), Terminé (completed).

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

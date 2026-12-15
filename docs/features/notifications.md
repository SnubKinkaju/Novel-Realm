# Notifications

A member hears about what concerns them in three ways: a line in the bell of the app or the web site, a push on their phone and a badge that counts what they have not read. This page explains what writes a line in the bell and how lines are grouped, then the social notices that share the bell. It follows a line to a push and to a live badge, and ends with how the app catches up on a missed push and the preferences that silence each kind. The `notification` module of the API owns all of it, and the app gathers its side in `app/notify`. The pushes of direct messages take the same road from the `messaging` module, as [Direct messages](messaging.md#the-messaging-stream) explains.

## The bell

The bell is the table `notification`, and each line has one of four types, `NotificationType`. A `COMMENT_REPLY` tells a member that someone answered their comment, and a `MENTION` that someone named them. A `REACTION` tells that someone put an emoji or a vote for on their message, and a `NEW_CHAPTER` that chapters arrived in a novel of their library, to a member who turned the automatic update of the library on. Nobody is told of their own gesture. When a message both answers and mentions someone, that person gets one line, the reply.

The lines are written by `NotificationListener`, inside the transaction of the fact they report: a comment and its notification are committed together or not at all. Each line takes a number from the sequence `notification_seq`, its `seq`, and before writing, the listener takes a lock on the bell of its recipient (`lockBellOf`, an advisory lock held until the commit). That lock makes the lines of one bell commit in the order of their numbers. A client that asks for what follows the last number it knows, with `GET /api/notifications?after=<seq>`, therefore never skips a line that a slower transaction committed later. When a fact concerns several members, their bells are locked in the order of their ids, so that two transactions never wait on each other.

Some lines grow instead of multiplying. A reaction on a message whose reaction line is still unread joins that line. The line counts one more reaction (`event_count`), names the latest member who reacted and takes a fresh number to rise to the top. Once the member has read the line, the next reaction opens another. New chapters work the same way at the scale of a run of the ingestion or of a sheet report: one line per member and novel, counting the chapters of the run or the report and opening the first of them.

A line keeps a frozen excerpt of the message it is about, so that it still reads after the message changes. The bell shows that excerpt only when the reader may see it. A reaction always shows it, since it quotes the reader's own message; another line shows it when the message is not marked as a spoiler and passes the spoiler gate of [Reading](reading.md#the-spoiler-gate).

The following diagram follows new chapters from the ingestion or a sheet report to the reader:

```mermaid
sequenceDiagram
  accTitle: From new chapters to the reader
  accDescr: The ingestion or a sheet report stores chapters and the catalog publishes ChaptersAddedEvent or ChaptersReportedEvent. The bell keeps the readers who turned the automatic update of the library on, writes one line per reader in the same transaction and publishes NotificationCreatedEvent; after the commit, the push goes to Firebase and the bell stream tells the open web sites.
  participant Origin as Ingestion run or sheet report
  participant Catalog as catalog module
  participant Bell as notification.bell
  participant Push as notification.push
  participant Stream as notification.stream
  participant FCM as Firebase Cloud Messaging
  actor Reader
  Origin->>Catalog: store the chapters
  Catalog-)Bell: ChaptersAddedEvent or ChaptersReportedEvent, in the transaction
  Bell->>Bell: Keep the readers with the automatic update on, lock their bells, write one NEW_CHAPTER line each
  Bell-)Push: NotificationCreatedEvent, after commit
  Bell-)Stream: NotificationCreatedEvent, after commit
  Push->>FCM: Data message on the chapters key, normal priority
  FCM-)Reader: Push on the phone
  Stream-)Reader: Event notification with the unread count
```

The readers told are those who read the novel in the edition the chapters reached, whose library entry is `READING` or `PLAN_TO_READ`, as [The library](library.md#library-entries-and-statuses) explains, and who turned the automatic update of the library on, which `UserDirectoryService.autoLibraryUpdatersAmong` reads in `users.auto_library_update`. A novel imported for the first time tells nobody, and [Novel ingestion](ingestion.md#new-chapters-reach-the-readers) explains that side of the run. The chapters a member reports concern the readers of the edition reported, the member who reported them excepted. A report announces at most one run of new chapters, past the latest one of the edition and 20 at most, and only chapters more than one member's word stands for, so that a member alone never pushes a made-up chapter to the readers, as [Sheet reports](sheets.md#news-of-a-report) explains, and `NotificationListener` logs each one with its reporter and the number of readers told.

`GET /api/notifications` pages the bell, the newest first, or the oldest first after a given number. The other endpoints count the unread lines and mark them read one at a time, by chapter, by comment or all at once. Marking a line read publishes a `NotificationReadEvent`, which the push and the stream use after the commit to clear the line elsewhere.

## Social notices

The follows have notices of their own, in the table `social_notice`: a new follower, a follow request and an accepted request. `SocialNoticeListener` writes them from the `MemberFollowEvent` that [The feed and members](social.md#follows-and-suggestions) describes, in the transaction of the follow. An accepted request removes the notice of the request, and a notice from a member hidden from the recipient is not written. The notices take their numbers from the same `notification_seq`, so that they sort among the lines of the bell.

`GET /api/social/notifications` (`SocialInboxService`) merges the two tables into one list by number, with a cursor and a count of everything unread, and marks a notice read by the id it gives it. This merged inbox is the one the app reads, in `feature/inbox`. The social notices have no push and no stream event: they show the next time the inbox loads.

## Push notifications

A phone receives pushes once it has registered its token, with `POST /api/me/devices`, at the start of the app and at each sign-in (`PushSession` in `app/notify/delivery`). The registration says which kinds the phone shows: social lines, reactions, chapters and direct messages, each following a channel of Android. A token belongs to one account at a time and moves to the account that signs in; a sign-out removes it. A member keeps at most ten phones, and `PushDeviceJob` forgets every night the phones that have not been seen for 60 days.

`PushDispatchListener` receives each `NotificationCreatedEvent` after the commit, on an executor of its own with a bounded queue: a burst of pushes never holds a thread of the requests, and when the queue is full a push is dropped with a warning in the log. It sends only to the phones that show that kind, and only if the line is still unread. The push carries the pseudo of the member who acted and the title of the novel, never the text of a message. A reply or a mention wakes the phone at once; a reaction or new chapters wait until it is awake. FCM keeps only the latest push of a key while the phone is offline, and there are two keys, one for social lines, reactions included, and one for chapters. When a line is read, every phone of the member receives a silent push that refreshes its unread count.

`FcmPushAdapter` talks to the HTTP v1 API of Firebase Cloud Messaging. It forgets a token only when Firebase answers that the token is no longer registered or invalid, never on a transient failure. Without Firebase credentials the API uses `NoopPushAdapter` and sends nothing, which [Configuration](../operations/configuration.md#environment-variables) explains.

On the phone, `NovelRealmMessagingService` receives the data message and `PushHandler` shows it from the data alone, without calling the API, and remembers its number. Each push lands in a channel of Android (`app/notify/display/PushChannel.kt`). The following table gives the channels:

| Channel | Label in the app | Importance | Receives |
|---|---|---|---|
| `direct_messages` | **Messages privés** | high | Direct messages |
| `social` | **Réponses et mentions** | high | Replies and mentions |
| `reactions` | **Réactions** | default | Reactions |
| `chapters` | **Nouveaux chapitres** | default | New chapters |

On a locked screen with a secure lock, a push shows its public version, without the excerpt. The app asks for the permission to show notifications once per session on Android 13 and later, after sign-in, and never over the prompt of an update (`app/notify/permission`).

## Live badges

The web site keeps its bell live through `GET /api/notifications/stream`, which sends an event `notification` with the latest number and the unread count each time a line is written or read, after the commit. A member holds at most five such streams. The web site opens it in `modules/notifications`, and its bell lives in `features/notification`.

The app does not hold that stream. It counts on the pushes while it runs, and reads the unread count again when it returns to the foreground, within a short cache window (`NotificationRepository`). The streams the app does hold are the one of the chapter on screen, described in [Comments, reviews and quotes](community.md#live-updates), and the messaging stream of [Direct messages](messaging.md#the-messaging-stream). [The API and its modules](../architecture/api.md#streams-of-server-sent-events) describes the rules every stream shares.

## Catch-up in the app

Some pushes never arrive: Firebase drops the pushes it held too long for a phone that stayed offline, and a phone without Google Play services receives none. The app therefore catches up on the bell by number, in `app/notify/catchup`. `NotificationCatchUp` reads the pages that follow the last number the phone knows, twenty lines at a time, and shows what it finds. The first run of a session starts from the newest line, so that a member who signs in is not flooded with the past. A line shown by a push and found again by the catch-up keeps its server id, so that it never shows twice.

`CatchUpWorker` runs that catch-up in WorkManager. It runs once when Firebase reports that it dropped pushes, and every 30 minutes while a member is signed in on a phone without Google Play services, which `PushScheduler` arranges. The same new-chapter pushes may also download the chapters they announce, when the download settings ask for it, as [Reading](reading.md#offline-chapters) explains.

## Preferences

The notification settings of the app (`feature/settings/notifications`) follow Mihon and leave to Android what Android already does. The section **Sur cet appareil** (on this device) shows whether the app may notify and the state of each channel. It opens the settings of the system to change them, rather than keeping switches of its own that could contradict the system. The registration of the phone tells the API which channels are on, and the API sends nothing to a phone whose channel is off. The section **Messages privés** (direct messages) holds **Afficher un aperçu du message** (show a preview of the message), the preview setting of [Direct messages](messaging.md#settings-and-reports), which the server applies when it builds the push.

New chapters also follow a choice of the member rather than of the phone, the automatic update of the library of [The library](library.md#the-automatic-update-of-the-library). It is off until the member turns it on, and while it is off the server writes no `NEW_CHAPTER` line for that member, so that no phone rings; the channel **Nouveaux chapitres** of a phone stays a second gate.

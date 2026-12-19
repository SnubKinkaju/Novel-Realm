# Notifications

A member hears about what concerns them in three ways: a line in the bell of the app, a push on their phone and a badge that counts what they have not read. This page explains what writes a line in the bell and how lines are grouped, then the social notices that share the bell. It follows a line to a push and to a live badge, and ends with how the app catches up on a missed push and the preferences that silence each kind. The `notification` module of the API owns all of it, and the app gathers its side in `app/notify`. The pushes of direct messages take the same road from the `messaging` module, as [Direct messages](messaging.md#the-messaging-stream) explains.

## The bell

The bell is the table `notification`, and each line has one of three types, `NotificationType`. A `COMMENT_REPLY` tells a member that someone answered their comment, and a `MENTION` that someone named them. A `REACTION` tells that someone put an emoji or a vote for on their message. Nobody is told of their own gesture. When a message both answers and mentions someone, that person gets one line, the reply.

The lines are written by `NotificationListener`, inside the transaction of the fact they report: a comment and its notification are committed together or not at all. Each line takes a number from the sequence `notification_seq`, its `seq`, and before writing, the listener takes a lock on the bell of its recipient (`lockBellOf`, an advisory lock held until the commit). That lock makes the lines of one bell commit in the order of their numbers. A client that asks for what follows the last number it knows, with `GET /api/notifications?after=<seq>`, therefore never skips a line that a slower transaction committed later. When a fact concerns several members, their bells are locked in the order of their ids, so that two transactions never wait on each other.

Some lines grow instead of multiplying. A reaction on a message whose reaction line is still unread joins that line. The line counts one more reaction (`event_count`), names the latest member who reacted and takes a fresh number to rise to the top. Once the member has read the line, the next reaction opens another. New chapters work the same way at the scale of a run of the ingestion or of a sheet report: one line per member and novel, counting the chapters of the run or the report and opening the first of them.

A line keeps a frozen excerpt of the message it is about, so that it still reads after the message changes. The bell shows that excerpt only when the reader may see it. A reaction always shows it, since it quotes the reader's own message; another line shows it when the message is not marked as a spoiler and passes the spoiler gate of [Reading](reading.md#the-spoiler-gate).

The server announces no new chapter: a sheet report rings nobody, since one member's report adds a chapter for every reader of its edition. `2026-12-16_26_local_first.sql` deleted the `NEW_CHAPTER` lines the former ingestion wrote, and the type of `notification` no longer allows them. The app learns of new chapters through the chapter lists of the editions it follows, as [Sync](sync.md#chapter-lists) explains.

`GET /api/notifications` pages the bell, the newest first, or the oldest first after a given number. An empty bell starts at zero. An explicit `after=0&unreadOnly=true` returns the oldest unread entries first so the first page cannot skip earlier entries. Omitting the cursor or asking for `after=0&unreadOnly=false` keeps the newest entry first for clients establishing their starting point. The other endpoints count the unread lines and mark them read one at a time, by chapter, by comment or all at once. Marking a line read publishes a `NotificationReadEvent`, which the push and the stream use after the commit to clear the line elsewhere.

## Social notices

The follows have notices of their own, in the table `social_notice`: a new follower, a follow request and an accepted request. `SocialNoticeListener` writes them from the `MemberFollowEvent` that [The feed and members](social.md#follows-and-suggestions) describes, in the transaction of the follow. An accepted request removes the notice of the request, and a notice from a member hidden from the recipient is not written. The notices take their numbers from the same `notification_seq`, so that they sort among the lines of the bell.

`GET /api/social/notifications` (`SocialInboxService`) merges the two tables into one list by number, with a cursor and a count of everything unread, and marks a notice read by the id it gives it. This merged inbox is the one the app reads, in `feature/inbox`. The social notices have no push and no stream event: they show the next time the inbox loads.

## Push notifications

A phone receives pushes once it has registered its token, with `POST /api/me/devices`, at the start of the app and at each sign-in (`PushSession` in `app/notify/delivery`). The registration says which kinds the phone shows: social lines, reactions, chapters and direct messages, each following a channel of Android. A token belongs to one account at a time and moves to the account that signs in; a sign-out removes it. A member keeps at most ten phones, and `PushDeviceJob` forgets every night the phones that have not been seen for 60 days.

`PushDispatchListener` receives each `NotificationCreatedEvent` after the commit, on an executor of its own with a bounded queue: a burst of pushes never holds a thread of the requests, and when the queue is full a push is dropped with a warning in the log. It sends only to the phones that show that kind, and only if the line is still unread. The push carries the pseudo of the member who acted and the title of the novel, never the text of a message, and the locators of the novel and the chapter of the line, as JSON, so that the app opens them among its own rows ([Sync](sync.md#locators)). A reply or a mention wakes the phone at once; a reaction or new chapters wait until it is awake. FCM keeps only the latest push of a key while the phone is offline, and there are two keys, one for social lines, reactions included, and one for chapters. When a line is read, every phone of the member receives a silent push that refreshes its unread count.

`SyncPushListener` tells a member's phones that their reading changed on another device: after the commit of a batch of [the sync](sync.md) that changed rows, the other phones receive a silent push, with `sync` set to `reading` and the key `reading-sync`, that starts a pull. A member who reads sends a batch every few seconds, so the phones hear at most once every 30 seconds, the batches in between told together at its end; a batch one phone alone sent does not ring that phone, which the registration names by its `syncDeviceId`. The throttle is held in the memory of the one instance of the API. Like the read push, it reaches a phone whose channels are off.

`FcmPushAdapter` talks to the HTTP v1 API of Firebase Cloud Messaging. It forgets a token only when Firebase answers that the token is no longer registered or invalid, never on a transient failure. Without Firebase credentials the API uses `NoopPushAdapter` and sends nothing, which [Configuration](../operations/configuration.md#environment-variables) explains.

On the phone, `NovelRealmMessagingService` receives the data message. `PushHandler` displays a bell alert from the data alone and remembers its number. [Direct messages](messaging.md#the-messaging-stream) require a fresh check of the conversation before display. Each push lands in a channel of Android (`app/notify/display/PushChannel.kt`). The following table gives the channels:

| Channel | Label in the app | Importance | Receives |
|---|---|---|---|
| `direct_messages` | **Messages privés** | high | Direct messages |
| `social` | **Réponses et mentions** | high | Replies and mentions |
| `reactions` | **Réactions** | default | Reactions |

On a locked screen with a secure lock, a push shows its public version, without the excerpt. The app asks for the permission to show notifications once per session on Android 13 and later, after sign-in, and never over the prompt of an update (`app/notify/permission`).

## Live badges

A browser client can keep a bell live through `GET /api/notifications/stream`, which sends an event `notification` with the latest number and the unread count each time a line is written or read, after the commit. A member holds at most five such streams.

The app does not hold that stream. It counts on the pushes while it runs, and reads the unread count again once each time it returns to the foreground, within a short cache window (`NotificationRepository`); a change of tab or of screen asks nothing. The streams the app does hold are the one of the chapter on screen, described in [Comments, reviews and quotes](community.md#live-updates), and the messaging stream of [Direct messages](messaging.md#the-messaging-stream). [The API and its modules](../architecture/api.md#streams-of-server-sent-events) describes the rules every stream shares.

## Catch-up in the app

Some pushes never arrive: Firebase drops the pushes it held too long for a phone that stayed offline, and a phone without Google Play services receives none. The app therefore catches up on the bell by number, in `app/notify/catchup`. `NotificationCatchUp` reads the pages that follow the last number the phone knows, twenty lines at a time, and shows what it finds. The first run of a session starts from the newest line, so that a member who signs in is not flooded with the past. A line shown by a push and found again by the catch-up keeps its server id, so that it never shows twice.

`CatchUpWorker` runs that catch-up in WorkManager. It runs once when Firebase reports that it dropped pushes, and every 30 minutes while a member is signed in on a phone without Google Play services, which `PushScheduler` arranges.

## Preferences

The notification settings of the app (`feature/settings/notifications`) follow Mihon and leave to Android what Android already does. The section **Sur cet appareil** (on this device) shows whether the app may notify and the state of each channel. It opens the settings of the system to change them, rather than keeping switches of its own that could contradict the system. The registration of the phone tells the API which channels are on, and the API sends nothing to a phone whose channel is off. The section **Messages privés** (direct messages) holds **Afficher un aperçu du message** (show a preview of the message), the preview setting of [Direct messages](messaging.md#settings-and-reports), which the server applies when it builds the push.

New chapters are no push: the library update of the phone announces them on its own channels, **Nouveaux chapitres**, **Mise à jour de la bibliothèque** and **Erreurs de mise à jour de la bibliothèque**, which the section **Sur cet appareil** lists with the others, as [The library](library.md#updating-the-library-on-the-phone) explains. The channel of the pushed chapters is gone from the phone; the registration tells the server it shows none, and the app drops a new-chapter push or bell line an older server still sends.

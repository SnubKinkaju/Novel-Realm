# Remove unconfirmed chapters

This guide shows you how to remove, through the API, the chapters of an edition that the report of one member alone vouches for, such as chapters a member made up. A chapter a member adds to an edition another member created stays unconfirmed until a second member lists it, as [Sheet reports](../features/sheets.md#chapters-one-member-alone-vouches-for) explains: it announces nothing and reaches no other member's news, but it shows in the chapter list of the work. No screen offers the removal: an administrator decides it and asks for it by hand.

## Before you start

The endpoint answers only to the accounts whose email `ADMIN_EMAILS` lists. Make yourself an administrator as [Run the ingestion](run-the-ingestion.md#before-you-start) shows, then sign in to get a token, as [Merge two works](merge-two-works.md#before-you-start) shows. In the development stack the API answers on http://localhost:8080; on the server, use `http://127.0.0.1:8080` from the server itself.

> [!NOTE]
> A chapter that exists at the source comes back with the next report of a member who reads it, so a removal loses nothing the site still lists. The reading progress, favourites, comments and quotes of a removed chapter go with it.

## Find the edition

Read the work, whose detail lists its editions with their ids, then the unconfirmed chapters of an edition and the member who added them. In the development stack, `docker compose exec postgres psql` reads the database; on the server, run the same commands from `~/novelrealm` with `-p novelrealm` after `docker compose`:

```bash
curl -s http://localhost:8080/api/novels/<id> -H 'Authorization: Bearer <token>'
docker compose exec postgres psql -U novelrealm -d novelrealm -c \
  "SELECT id, chapter_number, title, address, unconfirmed_by FROM chapters
   WHERE edition_id = <edition id> AND unconfirmed_by IS NOT NULL ORDER BY chapter_number"
```

## Remove

Call the endpoint with the id of the edition:

```bash
curl -i -X DELETE http://localhost:8080/api/admin/editions/<edition id>/unconfirmed-chapters \
  -H 'Authorization: Bearer <token>'
```

The answer is `200 OK` with the number of chapters removed, such as `{"editionId": 56, "removed": 3}`. The removal waits for the reports of the page under way and runs in one transaction. Asking again is safe: it removes the chapters added since, or none. The other answers are the following:

| Status | Code | Meaning |
|---|---|---|
| `403` | `ADMIN_ONLY` | The account is not in `ADMIN_EMAILS`. |
| `404` | `EDITION_NOT_FOUND` | The edition does not exist. |

## A made-up chapter two accounts confirmed

Two accounts that list the same made-up chapter confirm it, and the endpoint then leaves it. Remove such a chapter by its id in SQL, after a backup, as [Restore a backup](restore-a-backup.md) describes:

```bash
docker compose exec postgres psql -U novelrealm -d novelrealm -c \
  "DELETE FROM chapters WHERE id = <chapter id> AND edition_id = <edition id>"
```

The API keeps the chapter list of each work in memory for at most ten minutes, so the list shows the change within that time.

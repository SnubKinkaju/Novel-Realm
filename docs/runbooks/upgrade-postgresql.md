# Upgrade PostgreSQL

This guide shows you how the database moves from PostgreSQL 16 to PostgreSQL 18: by itself on the server, during the deployment of the release that brings 18, and with one command in the development stack. It also shows you how to go back. A data volume opens only with the major version that created it, and the image of 18 keeps its cluster under a new path, `/var/lib/postgresql/18/docker`, so the data cannot stay where it is: it moves by dump and restore into a new volume, `postgres18_data`, while the volume of 16, `postgres_data`, stays as it was.

## What the upgrade does

`mise db:upgrade`, the task `tools/tasks/db/upgrade`, moves the data in the following steps:

1. It does nothing when no volume holds a PostgreSQL 16 cluster, as on a new server, or when `postgres18_data` already holds it.
2. It stops the API, so that nothing writes during the dump.
3. It dumps the 16 cluster with the `pg_dumpall` of 18 into `db/backups/postgres16_<stamp>.sql`, outside both volumes: the roles with their password, and every database. The daily backup never removes this file.
4. It counts the rows of every table of the 16 database.
5. It creates `postgres18_data`, starts a scratch PostgreSQL 18 on it, restores the dump and refreshes the planner statistics.
6. It counts the rows of every table again, and stops when one count differs.
7. It stops the 16 server, then writes its last checkpoint into `postgres18_data` as the mark of a finished upgrade.

When a step fails, or when the job is cancelled, the task removes the scratch server and `postgres18_data`, starts the containers it stopped again and exits with an error. `postgres_data` is only read, never changed, so the former release starts on it as it was.

The data moves by dump and restore rather than with `pg_upgrade`, which needs the programs of both majors in one container while each official image holds one. The database is small: the development database of 47 MB, 45 tables and 26,013 rows moved in 15 seconds in the rehearsal. A restore also rebuilds every index, so a change of the C library between the two images cannot leave an index sorted by the former collation.

## Upgrade the server

> [!NOTE]
> Nothing to run by hand: the first release with PostgreSQL 18 upgrades the database during its deployment, before it starts.

`tools/server/deploy.sh` runs `db:upgrade` from the clone of the server once the clone is on the new tag, after the backup and before the migrations. When it succeeds, the deployment goes on as usual and starts PostgreSQL 18 on `postgres18_data`. When it fails, the script starts the previous release again and fails, so the former stack serves on PostgreSQL 16 as before. The log of the Deploy job shows the following lines, in this order:

```text
Moving novelrealm_postgres_data (PostgreSQL 16) into novelrealm_postgres18_data (postgres:18.7).
API stopped: nothing writes during the dump.
Dump:     /home/<user>/novelrealm/db/backups/postgres16_<stamp>.sql
Rows:     the same count in each of the 45 tables
Upgraded. novelrealm_postgres_data is kept until you remove it (docs/runbooks/upgrade-postgresql.md).
```

The API does not answer from the start of the dump until the new release answers: 26 seconds in the rehearsal, a deployment of 33 seconds in all. The server needs free disk for the dump and a second copy of the database, about three times its size.

> [!IMPORTANT]
> Deploy the first release with 18 through the Deploy workflow or `deploy.sh`, never with `docker compose up` by hand: Compose would create an empty `postgres18_data` from `db/init` and start the API on it.

## Upgrade the development stack

To move the database of the development stack, follow these steps from the root of the clone:

1. Run `mise db:upgrade`, with the stack running or stopped. It ends with `Upgraded.` and leaves the API and PostgreSQL stopped.
2. Run `mise stack:up`, which starts PostgreSQL 18 on `postgres18_data`.

> [!WARNING]
> Run `mise db:upgrade` before the first `mise stack:up` on PostgreSQL 18. Started first, the stack creates an empty `postgres18_data` from `db/init`; the upgrade then refuses that volume, since it may already hold data, and says how to remove it.

## Check the upgrade

Sign in to the app or the web site: the library, the progress and the chapters should be as they were. The following command prints the version that serves the database:

```bash
docker compose -p novelrealm exec postgres psql -U novelrealm -d novelrealm -tAc 'select version()'
```

## Go back to PostgreSQL 16

When the upgrade itself fails, nothing needs undoing: the former release runs on `postgres_data`. To go back once PostgreSQL 18 runs, deploy the previous release, as [Publish a release](publish-a-release.md#deploy-again-or-go-back) shows: its `docker-compose.yml` names `postgres_data`, so it starts on PostgreSQL 16 with the data as they were at the dump.

> [!CAUTION]
> Everything written on PostgreSQL 18 since the upgrade is missing from `postgres_data`. A dump of 18 does not restore into 16 reliably, so take a backup with `mise db:backup` before you go back, and prefer a fix that goes forward when 18 has served for long.

### After a rollback

Once PostgreSQL 16 has run on `postgres_data` again, `postgres18_data` misses what 16 wrote since, and the next deployment of a release with 18 stops with `A server ran on novelrealm_postgres_data after its upgrade`, before it touches the stack.

When PostgreSQL 18 served the site after the upgrade, keep what it holds first. From `~/novelrealm` on the server, the following commands dump it into `db/backups/`, with the date in place of `<stamp>`; skip them after a deployment that never answered, which served nothing:

```bash
docker run -d --name novelrealm-postgres18-keep -v novelrealm_postgres18_data:/var/lib/postgresql postgres:18.7
until docker exec novelrealm-postgres18-keep pg_isready -q -h 127.0.0.1; do sleep 1; done
docker exec novelrealm-postgres18-keep pg_dump -U novelrealm -d novelrealm -Fc > db/backups/postgres18_<stamp>.dump
docker stop novelrealm-postgres18-keep && docker rm novelrealm-postgres18-keep
```

To upgrade again from PostgreSQL 16, follow these steps on the server:

1. Remove the volume of 18 with `docker volume rm novelrealm_postgres18_data`.
2. Deploy the release with 18 again: the upgrade starts over from `postgres_data`.

What the kept dump holds and `postgres_data` lacks goes back by hand, table by table, since both databases changed.

## Remove the PostgreSQL 16 volume

Keep `postgres_data` until PostgreSQL 18 has served for some days and a daily backup of 18 has restored once, as [Restore a backup](restore-a-backup.md) shows. Then remove it with `docker volume rm novelrealm_postgres_data`, on the server from `~/novelrealm` and in the development stack alike, and delete the dumps `db/backups/postgres16_*.sql`, which hold every account. `mise stack:clean` does not remove `postgres_data`, since `docker-compose.yml` no longer names it.

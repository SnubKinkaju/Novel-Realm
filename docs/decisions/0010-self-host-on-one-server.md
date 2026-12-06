---
status: proposed
date: 2026-12-04
decision-makers: the owner
---

# Self-host on one server

## Context and problem statement

Novel Realm serves one community of readers, and its owner operates it. Production is the API, the web site, PostgreSQL and the uploaded files, plus the APK the members install. A release had to reach production in one action, and the data had to survive a failed deployment. The server also had to be reachable from the internet without opening a port on its router. The question was where production runs and how a release gets there.

## Considered options

- A platform as a service for the API and the web site, with a managed database.
- A cloud virtual machine or a Kubernetes cluster run by the project.
- One server of the owner's, running the Compose stack, reached through a Cloudflare tunnel and deployed by a self-hosted GitHub runner.

## Decision outcome

Chosen option: "one server running the Compose stack", because the Compose files of the development stack also describe production, and one server holds everything the project serves.

`docker-compose.release.yml` runs the images that the Release workflow pushed to GHCR at the version of the release, and restarts every service after a reboot. `cloudflared` holds an outbound connection to Cloudflare, which serves the public address, so no port opens on the router. The runner of the server, labelled `novelrealm`, runs the Deploy workflow through `tools/server/deploy.sh`. The script backs up the database and the uploads, plays the migrations and starts the new images. When the site does not answer within three minutes, it starts the previous release again. `mise server:install <host>` sets a server up over SSH: its `.env`, the runner, and a daily backup at 03:17 kept 14 days.

### Consequences

- Good, because a release goes from the button of the workflow to the server with no step by hand, and a deployment that fails rolls back on its own.
- Good, because another server is one command away, plus the restore of the latest backup.
- Bad, because the server is a single point of failure, and a dead disk takes the local backups with it until they are copied elsewhere.
- Bad, because the runner belongs to the `docker` group, close to root, on a public repository, so outside pull requests wait for the owner's approval to run.
- Bad, because the streams of server-sent events and the events in memory assume one instance of the API ([record 0009](0009-publish-events-in-memory-and-keep-outboxes-on-the-client.md)).
- Bad, because going back to a previous release starts its images but does not undo the migrations.

### Confirmation

`tools/tasks/_test/server.bats`, run by `mise tools:test`, covers the deployment, its rollback and the setup of a server. The Weaver check `workflows` holds the workflows.

## More information

The tunnel dates from 2026-08-28, and the release images, the server scripts and the runner from 2026-12-04. [Releases and deployment](../operations/deployment.md) describes the deployment, and the runbooks [Set up the deployment](../runbooks/set-up-the-deployment.md), [Restore a backup](../runbooks/restore-a-backup.md) and [Move to a new server](../runbooks/move-to-a-new-server.md) give the procedures.

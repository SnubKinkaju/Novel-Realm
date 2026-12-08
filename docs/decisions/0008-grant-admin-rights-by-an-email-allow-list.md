---
status: proposed
date: 2026-08-25
decision-makers: the owner
---

# Grant admin rights by an email allow-list

## Context and problem statement

A few actions belong to the operator alone: importing a title or starting a full run of the ingestion, taking a post down and reviewing the reports of members and of direct messages. The planning canvas of the first version sent moderation to a role model of `USER`, `MODERATOR` and `ADMIN` (issue #42), which was never built. When the admin endpoints of the ingestion arrived, the JWT carried no authority and the principal of a request was its email. The question was the smallest safe way to say who is an administrator.

## Considered options

- Roles stored on the account (`USER`, `MODERATOR`, `ADMIN`) and carried as authorities in the token.
- A separate admin application with an access of its own.
- A list of emails in the configuration of the API.

## Decision outcome

Chosen option: "a list of emails in the configuration", because it needs no table, no migration and no screen to manage roles, and it fails closed.

`app.admin-emails`, set by `ADMIN_EMAILS`, holds comma-separated emails, compared without regard to case, and an empty list makes nobody an administrator. `AdminAccessService` in `account.admin` decides, and the modules that need it (`ingestion`, `social` and `messaging`) reach it through the named interface `account :: admin`. The user the API returns carries an `admin` flag computed from the same list, which the web site reads to show its admin page.

### Consequences

- Good, because a missing or empty setting grants nothing.
- Good, because the decision sits in one service of the `account` module, outside the security library.
- Bad, because changing the administrators means editing the `.env` of the server and recreating the API.
- Bad, because there is no level between member and administrator: a trusted member cannot moderate without every other admin right.

### Confirmation

`AdminAccessServiceTest` covers the parsing of the list and its closed default, and the controller tests of the admin endpoints check the `403` of a reader. The reviewer rule `backend-modules-and-libraries` keeps the allow-list in its module rather than in `platform.security`.

## More information

The list arrived with the admin endpoints of the ingestion on 2026-08-25, and moved to `account.admin` on 2026-12-04. [Security and privacy](../architecture/security.md) describes the administrators and the moderation they do.

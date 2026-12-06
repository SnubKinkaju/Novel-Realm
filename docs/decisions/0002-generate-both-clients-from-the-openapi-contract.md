---
status: proposed
date: 2026-12-04
decision-makers: the owner
---

# Generate both clients from the OpenAPI contract

## Context and problem statement

The API serves two clients, the Android app and the web site, and both used to describe it by hand: Retrofit interfaces and data classes under `data/remote/api` in the app, a hand-written HTTP client and its types in the web site. Nothing but care kept the three in step, so a field renamed in a record of the API compiled on every side and failed only at run time. The installed apps add a constraint. An app installed from a GitHub release does not update when the server does ([record 0011](0011-distribute-the-app-outside-the-play-store.md)), so a change that breaks it has to show before it ships. The question was where the one description of the HTTP contract should live and how both clients should follow it.

## Considered options

- Keep hand-written clients and review each change on three sides.
- Write the contract by hand as an OpenAPI file and generate the server and the clients from it.
- Share a schema package between the clients.
- Describe the API from its controllers, commit that description and generate both clients from it.

## Decision outcome

Chosen option: "describe the API from its controllers and generate both clients", because the controllers and their records stay the source of truth, checked by the Java compiler. A committed file then shows every change of the contract in a diff.

springdoc builds an OpenAPI 3.0 description from the controllers and their request and response records, with `platform.web.OpenApiConfig`. `OpenApiContractGateTest` writes it to `apps/api/openapi.json`, keys sorted, when `mise api:openapi` runs, and otherwise fails when the file differs from what the controllers produce. The app generates Retrofit interfaces and kotlinx.serialization models from that file at every build, with its Gradle task `generateApiClient`, and never commits them. The web site turns it into `src/lib/api/schema.d.ts` with `mise web:api-types` and commits the types, so its type check sees each change. `mise api:breaking --base <commit>` lists, with oasdiff, what a change breaks for the installed apps.

### Consequences

- Good, because a change of a controller shows in three places: the diff of `openapi.json`, the build of the app and the type check of the web site.
- Good, because neither client keeps a copy of a request or a response by hand.
- Good, because the breaking changes reach the owner before a release, not the phones of the members.
- Bad, because a change of the API takes two more commands, `mise api:openapi` then `mise web:api-types`, and the gate test needs Docker for its PostgreSQL container.
- Bad, because the description is only as precise as the records: a component is `nullable` only when it carries jSpecify `@Nullable`.

### Confirmation

The Weaver check `api-contract` runs `OpenApiContractGateTest` (rule `api-contract-current`), `web-api-types` compares the committed types with the contract (rule `web-api-types-current`), and `api-breaking` lists the breaking changes for the owner (rule `api-breaking-changes-flagged`). The reviewer rules `web-api-from-contract` and `external-data-parsed` keep each client on the generated types.

## More information

The contract was committed and the web types generated on 2026-12-04. [The API contract](../architecture/contract.md) describes how the contract is produced and consumed, and [Add an endpoint](../contributing/add-an-endpoint.md) walks through a change from the controller to both clients.

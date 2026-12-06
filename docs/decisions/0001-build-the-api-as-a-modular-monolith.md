---
status: proposed
date: 2026-12-04
decision-makers: the owner
---

# Build the API as a modular monolith

## Context and problem statement

Until December 2026 the API kept its classes in layer packages at the root of `com.novelrealm`: `controller`, `service`, `repository`, `dto`, `model` and `config`. Each feature added a file to every layer, so a change to the discussion touched packages it shared with the catalogue, the library and the accounts. Nothing stopped a service from reaching the repository of an unrelated subject, and nothing showed which capability depended on which. The question was how to give each business capability a boundary that the build verifies, without the cost of a distributed system on a single server.

## Considered options

- Keep the layer packages and rely on review.
- Split the API into services, one per capability, each deployed on its own.
- Make one Gradle subproject per capability.
- Build one application of business modules and technical libraries, verified by Spring Modulith.

## Decision outcome

Chosen option: "one application of business modules and technical libraries", because it draws the boundaries the layers lacked while keeping one jar, one database and one deployment.

Business capabilities live under `com.novelrealm.module` (`account`, `catalog`, `discussion`, `messaging`, `social` and the others) and technical code under `com.novelrealm.platform` (`web`, `security`, `storage`, `mail` and `stream`). A package is a module or a library only when its `package-info.java` carries `@ApplicationModule`, since the application sets `spring.modulith.detection-strategy: explicitly-annotated`. The annotation lists in `allowedDependencies` what the module may reach, and a module split into sub-features exposes only the packages it marks with `@NamedInterface`. The dependencies form a graph without cycles, a library never depends on a module and a module refers to the rows of another by their ID.

### Consequences

- Good, because a module that reaches beyond its declared dependencies, or closes a cycle, fails a test instead of waiting for a review.
- Good, because a change to one capability stays inside one package tree, which a reader takes in at once.
- Good, because the API keeps the deployment of a single Spring Boot application ([record 0010](0010-self-host-on-one-server.md)).
- Bad, because the modules share one database, and only a reviewer rule keeps each table written by a single module.
- Bad, because the modules talk through events in memory, with the limits [record 0009](0009-publish-events-in-memory-and-keep-outboxes-on-the-client.md) accepts.
- Bad, because Spring Modulith and ArchUnit become dependencies whose upgrades the owner follows.

### Confirmation

`ModularityGateTest` runs Spring Modulith on the declared modules and fails on any crossed boundary or cycle. `ArchitectureGateTest` adds what Spring Modulith does not see, such as `aPlatformLibraryNeverDependsOnAModule` and `theSubFeaturesOfAModuleHaveNoCycle`. The Weaver check `api-packages` holds the packages, with its rules `api-modules-and-libraries` and `api-libraries-never-import-modules`, and the reviewer rule `backend-modules-and-libraries` judges the rest, table ownership included. `ModuleGraphGateTest` keeps the graph drawn in the guide equal to the declarations.

## More information

The sources moved into their module and platform packages on 2026-12-04, in the same series of commits that added the gate tests. [The API and its modules](../architecture/api.md) describes the modules, their dependencies, their events and their streams.

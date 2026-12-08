# Add an endpoint

This guide shows you how to add an endpoint to a module of the API, publish it in the contract and call it from the Android app and from the web site. It follows the files of the `review` module, a small module in one package, as the example: the same steps hold in a sub-feature package of a larger module. The guides it links to explain the reasons; this one keeps to the steps.

## Before you start

You need a clone where `mise dev:doctor` reports nothing missing and Docker runs, since rewriting the contract starts the API on a test database. [Get started with Novel Realm](getting-started.md) prepares such a clone. Read [The API and its modules](../architecture/api.md) for what a module may reach, and [The API contract](../architecture/contract.md) for how the contract becomes the clients.

## Write the endpoint

1. Find the module that owns the data. Each table is written by one module, and the reviewer rule `backend-modules-and-libraries` holds that ownership; an endpoint that writes reviews belongs to `review`, whose package is `apps/api/src/main/java/com/novelrealm/module/review/`.

2. When the endpoint reads what another module owns, call the service of that module's named interface and declare it in the `allowedDependencies` of the `package-info.java` of your module, as `review` declares `"module.catalog :: novel"` to reach `NovelCatalogService`. `ModularityGateTest` fails when the code reaches a module it does not declare.

3. Write the request and response records beside the controller. A response builds itself with a static factory, as `ReviewResponse.from(...)` does, and a component that may be absent carries jSpecify `@Nullable`, the only thing that makes it nullable in the contract. A request validates its fields with Jakarta Validation, as `UpsertReviewRequest` does.

4. Add the method to the service, such as `ReviewService`, with `@Transactional` on a write and `@Transactional(readOnly = true)` on a read. The service takes the email of the signed-in member, never a user id from the URL.

5. Add the mapping to the controller, such as `ReviewController`, under a path that starts with `/api/`. The controller passes `authentication.getName()` to the service and returns the record. Every path requires a session token apart from those `SecurityConfig` of `platform.security` lists as public, such as `/api/auth/**`.

6. When the service throws an exception of its own, map it to the error body of `platform.web` in the exception handler of the module, as `ReviewExceptionHandler` maps `ReviewNotFoundException` to a `404`.

7. Write the tests in the same package under `apps/api/src/test/java/`: a plain unit test of the service, a `@WebMvcTest` of the controller with `MockMvcTester` and a `@DataJpaTest` of a new repository query with `@Import(PostgresContainerConfiguration.class)`. `ReviewServiceTest`, `ReviewControllerTest` and `ReviewRepositoryTest` are the models.

8. Compile the API and its tests:

   ```bash
   mise api:build
   ```

The check `api-packages` holds the size and the shape of the packages, and the check `jvm-naming` the names of the files and of their tests. `ArchitectureGateTest` holds the rules inside a module, such as `aControllerNeverDependsOnARepository`. The reviewer rules `backend-responsibilities`, `backend-contracts-reviewed` and `backend-tests-check-behaviour` judge the rest.

## Update the contract

1. Rewrite the contract from the controllers:

   ```bash
   mise api:openapi
   ```

   The diff of `apps/api/openapi.json` shows your operation. Its tag is the name of the controller without `Controller`, such as `Review`, and its operation id joins the tag and the name of the method, such as `Review_upsert`. The app names its generated interface and methods after them.

2. Regenerate the types of the web site:

   ```bash
   mise web:api-types
   ```

   The operation appears in `apps/web/src/lib/api/schema.d.ts`.

3. List what the change breaks for the apps already installed:

   ```bash
   mise api:breaking --base HEAD
   ```

   An added endpoint breaks nothing. A path, a parameter or a response property removed or renamed does, and the check `api-breaking` flags it for the owner, who decides whether it ships.

The check `api-contract` fails while `openapi.json` is not what the controllers produce, and the check `web-api-types` while `schema.d.ts` is not what the contract describes.

## Call it from the app

1. Build the app once, with `mise app:test` or `mise app:run`. The build generates the Retrofit interface of your tag in `com.novelrealm.client.api`, such as `ReviewApi`, with one method per operation, and its models in `com.novelrealm.client.model`. They live under `app/build/generated` and are never committed.

2. Call the method from the repository of the subject in `core/data/<subject>`, inside `safeApiCall`, and return the `ApiResult` it gives, as `ReviewRepository.upsertMyReview` does.

3. When the subject is new, create its package and its repository, and create the repository in `di/AppContainer.kt` with the generated interface, as `ReviewRepository(retrofit.create(ReviewApi::class.java))` is.

4. Read the repository from a ViewModel through its companion `Factory` and `CreationExtras.appContainer()`, as `ReviewsViewModel` reads `reviewRepository`.

The Konsist test `ArchitectureGateTest` of `apps/mobile/app/src/test/` holds the layers and their imports, and the reviewer rules `mobile-data-layer` and `mobile-di` judge the repository and its creation. [The Android app](../architecture/mobile.md) explains the layers.

## Call it from the web site

1. To read, declare the query in the `*.queries.ts` of the `hooks/` folder of the feature or module that owns the subject, with `readOptions` of `src/lib/api/api.query.ts`:

   ```ts
   export const reviewSummaryQuery = (novelId: number) => readOptions('/api/novels/{novelId}/reviews/summary', { path: { novelId } })
   ```

   A query that several domains read goes in `src/lib/queries/` instead.

2. To write, send the request with `call` of `src/lib/api/api.call.ts`, such as `call('put', '/api/novels/{novelId}/reviews', { path: { novelId }, body: { rating, body } })`, from a hook of a `*.mutations.ts`, directly or through a function of a `lib/*.service.ts` as `modules/reviews` does. On success, the hook invalidates the queries the write changes, with `under(...)` of `api.query.ts`.

3. Read the query in a component through a hook and render its loading, failed and empty states with `AsyncRegion` of `src/components/async-region/`.

The rule `web-query-keys-beside-fetchers` of the check `web-lint` holds where queries are declared, and the reviewer rules `web-api-from-contract` and `web-no-server-state-copies` judge how the site reads the contract and keeps its answers. [The web site](../architecture/web.md) explains the path from the contract to a screen.

## Check the change

Run the checks of the three applications:

```bash
mise api:test
mise app:test
mise web:lint
mise web:test
```

When an agent ends its task, Weaver runs the checks that [AGENTS.md](../../AGENTS.md) lists on what the task changed, and the CI workflow runs the checks of each application on a pull request.

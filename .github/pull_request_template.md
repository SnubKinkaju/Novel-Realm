## What changes

<!-- One paragraph: what the change does and why. The commit messages are one line each, so the story is told here. -->

## Parts touched

- [ ] API (`apps/api`)
- [ ] Contract (`apps/api/openapi.json`): breaking changes are listed by the CI comment, and the release of the app is planned for them
- [ ] Mobile app (`apps/mobile`)
- [ ] Web site (`apps/web`)
- [ ] Database (`db/migrations`): a new idempotent migration, `db/init/01_init.sql` kept in step (`mise db:check-schema`)
- [ ] Tooling (`tools/`, `.weaver/`, `.github/`, `mise.toml`)

## How it was checked

<!-- The commands run and what they showed: `mise app:test`, `mise api:test`, `mise web:lint`, a run on the emulator against `mise stack:up`... -->

## For the reviewer

<!-- What deserves a careful look, the decisions taken, what was left out on purpose and flagged with `weaver flag`. -->

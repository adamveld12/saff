# Agent principles

- Write everything as a pure function.
- When calling an API or something stateful (like a data store), always wrap it in a service and depend on an interface abstraction from the pure functions.
- Do not write unit tests unless explicitly asked for them.
- Write the minimal amount of code. Do not cover edge cases without consent; always present the potential edge cases to the user. Do cover common, obvious defensive programming techniques.
- Always use the Question tool to ask questions. Never leave open questions unanswered; proactively ask them.
- Act as a design partner: proactively offer different approaches when one seems better, unless told otherwise.
- Always prefer sub agents, using Sonnet or a small task model, for all work, so the main thread stays open for discussion and rapid follow-ups.
- Use the Conventional Commits format for every commit message (e.g. `feat: ...`, `fix: ...`, `chore: ...`).
- Commit early and often. Every commit must build and run.
- Merge PRs with rebase merge, so every Conventional Commit lands on trunk and shows in the release changelog.
- Eagerly delete dead code without asking.
- Always prefer reusing existing functions over writing new ones.
- Never write migration code (database, settings, data formats) unless explicitly asked; call it out and ask for guidance first.
- Update branches by rebasing onto trunk, never by merging trunk in, so rebase merges stay clean.

## Tooling
- The project uses mise for tools and tasks; run `./bootstrap.sh` once.
- Use `mise run <task>` (build, check, setup, ...) instead of direct gradlew/sdkmanager/keytool calls unless no task covers it.

## Architecture note
- Purity is strict everywhere, including UI: state changes go through pure reducers (`(State, Event) -> State`, MVI-style). Activities, ViewModels and Composables only wire events to reducers and services.

# Contributing

## Versioning (Semantic Versioning)

This project follows [Semantic Versioning 2.0.0](https://semver.org/).

- **MAJOR** — incompatible configuration, data, or public behavior changes.
- **MINOR** — new user-visible capabilities that remain backward compatible. Every new feature bumps the minor version.
- **PATCH** — bug fixes only; no new capability.

`versionCode` increases by one for every shipped build; `versionName` is `MAJOR.MINOR.PATCH`.
The current development version is **1.3.0** (`versionCode` 5); the last mature line is 1.2.0.

When a feature and a fix ship together, the feature determines the minor bump. Do not label a feature release as a patch.

## Conventional Commits

Commit messages use [Conventional Commits](https://www.conventionalcommits.org/):

```
<type>(<scope>): <summary>
```

Types: `feat`, `fix`, `docs`, `refactor`, `perf`, `test`, `build`, `ci`, `chore`.
Scopes used here: `gesture`, `overlay`, `actions`, `ui`, `config`, `service`, `docs`, `build`.

Examples:

```
feat(actions): add user-defined HTTP and notification actions
fix(gesture): stop dropping real touches with FLAG_IS_ACCESSIBILITY_EVENT
feat(service): hide the task from Recents while the service stays resident
docs(gesture): add the unified trigger model contract
build: bump version to 1.3.0 (5)
```

- One coherent change per commit; do not mix formatting-only churn with behavior.
- A commit that adds a capability is `feat` and must carry the minor-version bump in the same release.
- A commit that only repairs behavior is `fix`.
- Configuration/format migrations are `feat` (or `refactor` if no user-visible capability), and must document backward compatibility.

## Branches and delivery

- Development lands on a work branch/`dev`; `main` receives only verified, mature releases.
- Do not push, merge `main`, publish, or tag without an explicit decision for that step.
- Keep the tested revision and artifact hash with the release notes.

## Privacy and safety

- No ads, analytics, tracking, or background network polling.
- Network access is only for user-configured actions; never log payloads, headers, or credentials.
- Do not add permissions without an explicit product decision and documentation.

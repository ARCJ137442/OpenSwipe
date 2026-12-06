# Contributing

## Versioning (Semantic Versioning)

This project follows [Semantic Versioning 2.0.0](https://semver.org/).

- **MAJOR** — incompatible configuration, data, or public behavior changes.
- **MINOR** — new user-visible capabilities that remain backward compatible. Every new feature bumps the minor version.
- **PATCH** — bug fixes only; no new capability.

`versionCode` increases by one for every shipped build; `versionName` is `MAJOR.MINOR.PATCH`.
**1.3.1** (`versionCode` 6) was released on 2026-12-06. The next development line is **1.4.0**; the last mature line before it is 1.3.1.

When a feature and a fix ship together, the feature determines the minor bump. Do not label a feature release as a patch.

Adding an option that only makes an existing behavior configurable is usually a **PATCH**, not a MINOR: the default may change to fix an undesirable behavior, but the previous behavior stays reachable. Use MINOR only when the change introduces a genuinely new user-visible capability (a new trigger kind, action type, or config axis) rather than a preference over existing behavior. Record the reasoning in the CHANGELOG entry.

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

## Configurable behavior

- Prefer a stable configurable option with a recommended default over forcing a binary choice. Record the recommended default and make it restorable.
- Do not introduce fixed enum caps for partition/route/action/distance-slice counts unless an objective limit exists. Document the limit and keep a “custom” path with progressive disclosure; the default UI should stay simple.
- “Primary/secondary” is a legacy name for two default distance slices. New behavior is modeled as **distance slice → action bundle**, not as a fixed pair of action fields.
- Do not add a preference option that bypasses authorization, data integrity, or platform capability.

## AI usage disclosure

- The canonical record is [docs/AI-USAGE.md](docs/AI-USAGE.md). Update it for every release or milestone when the model, role, or time range changes.
- **Before every commit/push**, update the disclosure with the maintainer-provided model or a model field directly returned by the harness. Do not infer the model from the harness brand.
- The approved policy is **direct fields only, public disclosure minimized**. If the harness exposes only an internal routing identifier, record “underlying model not disclosed / unknown” without copying the identifier into public docs; do not resolve it through local gateway config or usage logs, and do not guess.
- Record the period, role, and model as reported by the maintainer. If the exact version is uncertain, say so and keep the stated default.
- Keep roles separate (main development, architecture/performance review, functional debug, UI design). Do not collapse multiple models into one author.
- Link the disclosure from release notes. Disclosure does not change the MIT license or human responsibility for decisions and acceptance.

## Independent product wording

- Public docs, code comments, and release notes must not name third-party apps or describe reverse-engineering. Describe OpenSwipe's own behavior, compatibility boundaries, and Android platform facts.
- Self-contained rationale is preferred: a comment should explain why the code works this way, not which other product inspired it.

## Branches and delivery

- Development lands on a work branch/`dev`; `main` receives only verified, mature releases.
- Do not push, merge `main`, publish, or tag without an explicit decision for that step.
- Keep the tested revision and artifact hash with the release notes.

## Privacy and safety

- No ads, analytics, tracking, or background network polling.
- Network access is only for user-configured actions; never log payloads, headers, or credentials.
- Do not add permissions without an explicit product decision and documentation.

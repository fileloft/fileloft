# Contributing to Fileloft

Thanks for your interest in Fileloft. This guide covers how to build the project and how changes are made.

## Prerequisites

- **JDK 25** (any distribution, e.g. Temurin or Corretto)
- Git

You do not need to install Maven; use the wrapper (`./mvnw`, or `mvnw.cmd` on Windows).

## Getting started

```bash
git clone git@github.com:fileloft/fileloft.git
cd fileloft
git config core.hooksPath .githooks   # enables the pre-commit formatting hook
./mvnw verify                         # build and run all tests
```

## Everyday commands

| Task | Command |
|---|---|
| Build and test everything | `./mvnw verify` |
| Format code | `./mvnw spotless:apply` |
| Test one module | `./mvnw test -pl fileloft-formats` |
| Run one test class | `./mvnw test -pl fileloft-app -Dtest=HealthEndpointTests` |
| Run the app | `./mvnw package` then `java -jar fileloft-app/target/fileloft-app-0.1.0-SNAPSHOT.jar` |

## Workflow

1. Create a branch from `main` named `type/short-description`, e.g. `feat/open-csv` or `fix/bom-detection`.
2. Make your change with tests. Keep pull requests small and focused.
3. Run `./mvnw verify` before pushing. CI runs the same command on every pull request.
4. Open a pull request using the template. The **title must follow [Conventional Commits](https://www.conventionalcommits.org/)**, for example `feat(formats): detect semicolon delimiter`, because it becomes the commit message on `main`.
5. Pull requests are squash merged.

## Code guidelines

- **Formatting** is enforced by Spotless (Palantir Java Format). The pre-commit hook formats staged Java files automatically; CI fails on unformatted code.
- **Module boundaries** are enforced by ArchUnit tests: library modules (`core`, `formats`, `tables`, `documents`, `pages`, `detection`) are plain Java with no Spring dependency, `core` depends on no other Fileloft module, and libraries never depend on `fileloft-app` or `fileloft-cli`.
- **Every behaviour change ships with tests**, including at least one failure case (empty file, malformed input, oversized upload).
- **Privacy rules that must never break:**
  - Never log or include file contents, cell values or document text in logs, metrics, errors or exceptions.
  - Never persist user data to disk outside the session's temporary working area.
  - Never add outbound network calls, telemetry or CDN assets.
- **SQL:** values always use parameters; table and column names are never passed as parameters and must go through the shared identifier helper.

## Reporting issues

- **Bugs and feature requests:** use the issue forms. Never attach files containing real personal data.
- **Security vulnerabilities:** report privately, see [SECURITY.md](SECURITY.md).

## License

By contributing, you agree that your contributions are licensed under the [Apache License 2.0](LICENSE).

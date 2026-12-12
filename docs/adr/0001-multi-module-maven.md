# 1. Multi-module Maven build (modular monolith)

Date: 2026-12-12 · Status: Accepted

## Context

Fileloft has two entry points (a web application and a command-line tool) that share the same file-processing logic. The logic must stay reusable without a web server, and the boundaries between areas (formats, table editing, documents, PDF pages, detection) should not erode as the codebase grows.

## Decision

Build Fileloft as a **modular monolith**: one deployable application, split into Maven modules. A root POM (`fileloft-parent`, inheriting `spring-boot-starter-parent`) manages versions; each module declares only the dependencies it uses. Only `fileloft-app` uses Spring Boot's web stack and the Spring Boot Maven plugin; library modules are plain Java jars.

## Alternatives considered

- **Single module:** simplest, but boundaries depend on discipline and the CLI would carry the web stack.
- **Microservices:** independent deployment and scaling, but network calls, failure handling and operational complexity with no benefit at this scale.
- **Gradle:** a capable alternative; Maven was chosen for its prevalence in Spring and enterprise Java and its explicit multi-module model.

## Consequences

- The compiler enforces boundaries: a module cannot use what its POM does not declare. ArchUnit tests add rules Maven cannot express (e.g. no Spring in libraries).
- The CLI reuses the libraries with no server.
- More POM files to maintain, and builds need `-pl`/`-am` to target modules.
- A clean module boundary makes it possible to extract a part into a separate service later if ever needed.

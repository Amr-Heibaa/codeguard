# Backend — CG-13 scaffold

Maven multi-module parent (`pom.xml`, Maven Wrapper 3.10.3) with `api`, `analyzer-core`, `analyzer-worker`. Java 21 (enforced) and Spring Boot 3.5.16 via `spring-boot-starter-parent`; core must not depend on API/Spring; worker depends on core. Shared contracts are frozen by CG-14. Build and test: `./mvnw -B verify`. Run the API: [api/README.md](api/README.md). See docs/architecture.

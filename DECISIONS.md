# Decisions

## From the plan

| Choice | Alternative | Reason |
| --- | --- | --- |
| Firestore, reached only through the API | Cloud SQL | No database server to run or pay for while idle. API-only access keeps the role checks in one place. |
| One Cloud Run service for React and the API | Two separate services | One thing to deploy, and no cross-origin setup. |
| The tablet creates the stop ID | The server creates it | An offline tablet can retry safely: the same ID and data never creates a second stop. |
| Corrections keep the original reason | Overwrite the reason | The history of what the operator first reported is not lost. |

## Step 1.1: empty API

| Choice | Alternative | Reason |
| --- | --- | --- |
| Java 25 | Java 21 | It is the installed version and a long-term support release. |
| Spring Boot 4.2.1 | 4.1.x or 4.0.x | Current stable release, and it supports Java 25. |
| Maven with its wrapper | Gradle, or a system Maven | The wrapper pins the Maven version, so laptops and CI build the same way. |
| Spring MVC (`starter-webmvc`) | WebFlux | Plain request and response code is easier to read and test. |
| Show only `/actuator/health` | Spring Boot's defaults | The defaults also serve an `/actuator` index and liveness and readiness URLs. Nothing uses them yet. |
| Health test on a real server and random port | MockMvc | It checks the real HTTP path, and cannot clash with an app already on port 8080. |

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
| A health check used for restarts stays UP when only Firestore is down | Report DOWN | A restart can't fix Firestore, and it would interrupt requests that don't need it. |

## Step 1.2: React page

| Choice | Alternative | Reason |
| --- | --- | --- |
| Vite builds straight into Spring Boot's `static` folder | A Maven plugin that runs npm | No extra plugin to learn. The cost: `npm run build` must run before the Maven build. |
| Vitest | Jest | It uses the same settings file as Vite, so TypeScript and React need no second setup. |
| Git ignores the built page | Commit it | It can always be rebuilt, and a committed copy could be older than the code. |
| npm packages may not run scripts during install | npm's default, which allows it | Several npm attacks stole tokens this way, and none of our packages need it. |

## Step 1.3: automated tests

| Choice | Alternative | Reason |
| --- | --- | --- |
| One CI job, frontend first, then backend | Two jobs at the same time | The backend build packs the built page, so the order matters. One job is also easier to read. |
| Actions fixed to an exact commit | A version tag such as `v7` | A tag can be moved to different code later. A commit can't change. |
| CI can only read the code | GitHub's default permissions | Running the tests needs nothing more, so a bad package could do less harm. |
| A backend test opens `/` and expects the LineCare page | Trust the build order | Without it, CI stays green when the page is missing. The cost: the frontend must be built before `./mvnw test`. |

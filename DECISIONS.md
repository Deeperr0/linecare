# Decisions

## Architecture

| Choice | Alternative | Reason |
| --- | --- | --- |
| Firestore, reached only through the API | Cloud SQL | No database server to run or pay for while idle. API-only access keeps the role checks in one place. |
| One Cloud Run service for React and the API | Two separate services | One thing to deploy, and no cross-origin setup. |
| The tablet creates the stop ID | The server creates it | An offline tablet can retry safely: the same ID and data never creates a second stop. |
| Corrections keep the original reason | Overwrite the reason | The history of what the operator first reported is not lost. |

## Backend foundation

| Choice | Alternative | Reason |
| --- | --- | --- |
| Java 25 | Java 21 | The current long-term support release. |
| Spring Boot 4.2.1 | 4.1.x or 4.0.x | Current stable release, and it supports Java 25. |
| Maven with its wrapper | Gradle, or a system Maven | The wrapper pins the Maven version, so laptops and CI build the same way. |
| Spring MVC (`starter-webmvc`) | WebFlux | Plain request and response code is easier to read and test. |
| Show only `/actuator/health` | Spring Boot's defaults | The defaults also serve an `/actuator` index and liveness and readiness URLs. Nothing uses them yet. |
| Health test on a real server and random port | MockMvc | It checks the real HTTP path, and cannot clash with an app already on port 8080. |
| A health check used for restarts stays UP when only Firestore is down | Report DOWN | A restart can't fix Firestore, and it would interrupt requests that don't need it. |

## Frontend foundation

| Choice | Alternative | Reason |
| --- | --- | --- |
| Vite builds straight into Spring Boot's `static` folder | A Maven plugin that runs npm | One plugin less to maintain. The cost: `npm run build` must run before the Maven build. |
| Vitest | Jest | It uses the same settings file as Vite, so TypeScript and React need no second setup. |
| Git ignores the built page | Commit it | It can always be rebuilt, and a committed copy could be older than the code. |
| npm packages may not run scripts during install | npm's default, which allows it | Several npm attacks stole tokens this way, and none of our packages need it. |

## Automated tests

| Choice | Alternative | Reason |
| --- | --- | --- |
| One CI job, frontend first, then backend | Two jobs at the same time | The backend build packs the built page, so the order matters. One job is also easier to read. |
| Actions fixed to an exact commit | A version tag such as `v7` | A tag can be moved to different code later. A commit can't change. |
| CI can only read the code | GitHub's default permissions | Running the tests needs nothing more, so a bad package could do less harm. |
| A backend test opens `/` and expects the LineCare page | Trust the build order | Without it, CI stays green when the page is missing. The cost: the frontend must be built before `./mvnw test`. |

## Product and operations

| Choice | Alternative | Reason |
| --- | --- | --- |
| An AI agent writes the code, and I set the rules and review each part | Write all of it by hand | The project is also about directing an agent well. [AI_REVIEW.md](AI_REVIEW.md) lists what it got wrong. |
| Check and save in one Firestore transaction | Look first, then save | Two identical requests at once would both find nothing and both save. |
| A list of who may call what, in one file, refusing everything else | Role checks spread over the controllers | A forgotten endpoint is closed instead of open. |
| The code that accepts the emulator's unsigned tokens is test code | A setting in the app | It isn't in the container at all, so a wrong setting can't switch it on. |
| The engineer sends the reason they saw | The last one wins | A colleague's newer correction isn't overwritten without anyone noticing. |
| Several matching machine stops: an engineer chooses | Take the longest overlap | A guess would look like a fact in the report. |
| Demo signals handled inside the app by default, Pub/Sub as a setting | Pub/Sub always | The app can go live with fewer parts, and both ways use the same code after receiving. |
| "Not exported yet" is saved together with the stop | Publish right after saving | A crash between the two can't lose the stop. |
| Before and after from Firestore by default, BigQuery as a setting | BigQuery always | It works without extra setup. BigQuery can be switched on once rows arrive. |
| Own service worker and queue, about 200 lines | Workbox and a queue library | Fewer packages, and short enough to review completely. |
| Google's emulators in their own folder | In the frontend's packages | They bring hundreds of packages that must never be near the deployed app. |
| Demo data script without packages | The Firebase Admin library | It uses Google's web API directly, so there is nothing more to install or check. |
| Redesign around a drawn machine and a timeline per line | The first version: one plain list per page | I found the first version too basic. The timeline shows when and where time was lost, which a list can't. |
| Design references from public galleries, styles written by hand | A paid generator or a component library | Free, no new packages, and the page doesn't look like everybody else's. |
| The overview gets all stops of 14 days once and calculates in the browser | One server request per chart | Fewer database reads, and changing the day is instant. |
| Second redesign: side menu, panels, filters and dense tables | The first redesign: big headline on a dark band | I liked the drawn machines, but the rest looked like a demo page. Real factory and planning tools are built like this. |
| Plain CSS in two files, one for everybody and one for the engineer's pages | One growing file, or a component library | The engineer's desk needs small type, the operator's tablet needs big buttons. No new package. |
| Movement with CSS and the browser's own animation functions | An animation library such as Motion or GSAP | The movements are short and simple, so a library would only make the page heavier. People who turned animations off in their system see none. |
| Movement shows something: a belt slows down, a day plays, a panel opens | Effects on everything | An engineer opens this page many times a day. Movement without a meaning gets annoying. |
| Water blue and navy by day, steel blue in the dark | Yellow, green, grey, brick and other sets | I chose it from pictures of the real app. Red and green stay free for "stopped" and "running". |
| Light is the standard, a button switches to dark and the browser remembers it | Follow the laptop's setting | The colours were designed for the light version, so everybody sees those first. |
| The logo is the letters L and C fitted into each other, drawn in the page | A picture file everywhere | It follows light and dark mode, and stays readable at the size of a browser tab. |

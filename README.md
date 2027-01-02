# LineCare

Minutes lost when a production line stops are easy to see. The reasons often aren't. In LineCare an
operator adds the reason on a tablet, even offline, and an engineer sees what costs the most time,
assigns a follow-up and compares the time lost before and after.

The factory, its data and the machine signals are invented. This is a portfolio project. I directed an
AI agent that wrote the code, and I reviewed it. [AI_REVIEW.md](AI_REVIEW.md) lists mistakes that were found.

![Three production lines with a timeline of today's stops, the lost time per day, and a list of what needs attention.](docs/screenshots/overview.png)

| Operator | Causes |
|---|---|
| ![A stopped line with a running clock and eight reasons](docs/screenshots/operator.png) | ![Lost time by reason, with each day of the last two weeks](docs/screenshots/causes.png) |

## Try it on your computer

You need Java 25, Node 22 and Chrome. Nothing touches Google Cloud.

```bash
(cd frontend && npm ci)
(cd emulators && npm ci)
./scripts/run-local.sh      # then open http://127.0.0.1:8080
```

| Role | Email | Password (only on your computer) |
|---|---|---|
| operator | operator@linecare.example | local-operator |
| engineer | engineer@linecare.example | local-engineer |
| viewer, read-only | viewer@linecare.example | look-around-2027 |

All tests: `./scripts/test.sh`. GitHub runs the same script on every pull request.

## How it works

```mermaid
flowchart LR
  T[Tablet with offline queue] -->|PUT with its own ID| A[Spring Boot on Cloud Run]
  E[Engineer's page] --> A
  A --> F[(Firestore)]
  A -->|demo signals| P[Pub/Sub]
  P -->|signed push| A
  A -->|stop versions| Q[Pub/Sub] --> B[(BigQuery)]
  B -->|before and after| A
  S[Firebase sign-in] -.->|signed token| T & E
```

One container serves the page and the API. Browsers never reach the database directly. Pub/Sub and
BigQuery are optional and off by default: then the app handles demo signals itself and calculates the
comparison from Firestore.

## What happens when it breaks

| Problem | What LineCare does | Test that shows it |
|---|---|---|
| The server saved the stop, but the reply got lost | The tablet keeps the stop and sends the same ID again. The server recognises it. | `linecare.spec.ts`, "if the reply gets lost" |
| Two identical requests at the same moment | Check and save are one transaction, so one stop is created. | `SaveStopTest.manyRequestsAtOnceStillSaveOneStop` |
| The operator taps twice | The stop gets its ID at the first tap. | `linecare.spec.ts`, "a double tap" |
| No connection, then a page reload | The page and the stop are both stored on the tablet. | `linecare.spec.ts`, "recorded offline" |
| Two engineers correct the same stop | The second one gets a message and nothing is overwritten. | `CorrectionTest.ofTwoEngineersAtOnceOnlyOneWins` |
| Somebody calls an endpoint that isn't for their role | 403, whatever the page shows. | `AccessTest.onlyTheListedRolesGetIn` |
| A forged, expired or foreign token | 401 | `AccessTest.badTokensAreRefusedWith401` |
| The overview and the list of causes disagree | Both count stops in one shared place, `CountedStops`. | `TimelineTest.showsEachStopOnceWithTheMachinesTimesAndNoNames` |
| Machine messages arrive twice or in the wrong order | The result is the same. | `MatchingTest.repeatedAndSwappedSignalsGiveTheSameResult` |
| Saving worked, but sending to BigQuery failed | The stop stays marked and is sent later. | `PendingStopExportTest.aFailedSendIsRepeatedAndASuccessfulOneIsNot` |

This is **not** "exactly once" delivery. Stops are sent at least once, and repeats have no extra effect.

## Security

- Every request is checked on the server. One file, `SecurityConfig.java`, says who may do what, and
  anything not listed is refused.
- Tokens: signature, issuer, audience and expiry are checked. The user always comes from the token.
- Unknown fields, unknown values, wrong types, impossible times and large bodies are refused.
- No Google keys are stored. GitHub gets access for a few minutes at a time (Workload Identity Federation).
- Passwords for the operator and engineer are in Secret Manager. The viewer's password is public on purpose.

## Known limits

- Clearing the browser data deletes unsent stops. They are only sent while the page is open.
- The first visit after a quiet period is slow, because the app shuts down when nobody uses it.
- A changed role counts once the old token runs out, which takes up to an hour.
- A tablet clock that is wrong by more than 2 minutes into the future is refused. Smaller errors stay.
- Somebody could change the public viewer's password or use up the free reads. `demo-data.mjs` resets
  the password, and each account is limited to 240 requests per minute and app instance.
- The demo line only moves while an engineer's page is open. Close it during a stop, and the line shows as
  stopped until somebody starts the demo again, for 12 hours at most.
- If an operator's stop covers two machine stops and only the first has arrived, it is matched to that one.
- One factory, and a fixed list of lines and reasons.
- Totals are added up in Java. That is fine for one factory and would be too slow for a hundred.

## More

- [docs/SETUP-GCP.md](docs/SETUP-GCP.md): from nothing to a live app, with costs
- [DECISIONS.md](DECISIONS.md): what was chosen, and why
- [frontend/src/offline-queue](frontend/src/offline-queue/README.md): the queue, usable on its own

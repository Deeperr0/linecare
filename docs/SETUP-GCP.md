# From nothing to a live app

You run these commands yourself, one step at a time. **They have not been run yet**, so read the output
after each one. Stop if something looks different from what is described here.

Do steps 1 to 6 to get a live app. Steps 7 to 10 are separate and can wait.

## What it costs

Figures from Google's pages on 1 January 2027. Check them again before each step:
[free tier](https://docs.cloud.google.com/free/docs/free-cloud-features),
[Cloud Run](https://cloud.google.com/run/pricing),
[monitoring](https://cloud.google.com/products/observability/pricing).

| Service | Free per month |
|---|---|
| Cloud Run | 2 million requests, 180,000 vCPU-seconds, 360,000 GB-seconds |
| Firestore | per day: 50,000 reads, 20,000 writes, 20,000 deletes. 1 GiB stored |
| Artifact Registry | 0.5 GB stored |
| Secret Manager | 6 active versions, 10,000 reads |
| Pub/Sub | 10 GiB |
| BigQuery | 1 TiB of queries, 10 GiB stored |
| Alerts | free until at least 1 September 2027 |

An open operator page or overview asks for the machine's state every 5 seconds. That is about 17,000 reads in
24 hours, so close it when you don't need it.

The free trial is $300 for 90 days. Google doesn't charge you during the trial unless you upgrade.
**A budget alert only sends an email. It does not stop spending.**

## 1. Account, project and tools

1. Install gcloud: <https://cloud.google.com/sdk/docs/install> (choose Red Hat/Fedora).
2. Start the free trial at <https://cloud.google.com/free>. Don't upgrade.
3. Create the project. IDs are unique worldwide, so add something of your own:

```bash
gcloud auth login
export PROJECT=linecare-CHANGE-ME
gcloud projects create $PROJECT --name=LineCare
gcloud config set project $PROJECT
gcloud billing accounts list
gcloud billing projects link $PROJECT --billing-account=ACCOUNT_ID
```

If you open a new terminal later, run the `export PROJECT=...` line again.

## 2. Budget alert, before anything else

In the console: Billing, Budgets & alerts, Create budget.
- Project: only LineCare. Amount: 5.
- **Untick the credits**, such as promotions. Otherwise the trial credit hides what you use.
- Alerts at 20 %, 50 % and 100 %, by email.

## 3. Database and sign-in

```bash
gcloud services enable run.googleapis.com firestore.googleapis.com artifactregistry.googleapis.com \
  secretmanager.googleapis.com identitytoolkit.googleapis.com iamcredentials.googleapis.com firebase.googleapis.com
gcloud firestore databases create --location=europe-west1
```

The location can't be changed later. Then open <https://console.firebase.google.com>:
1. Add Firebase to the existing project. Google Analytics isn't needed.
2. Authentication, Get started, Email/Password, Enable. Leave "Email link" off.
3. Authentication, Settings, User actions: turn off **Enable create (sign-up)**. If you can't find it,
   nothing breaks: a stranger could register, but without a role the server refuses every request.
4. Project settings, Your apps, Web app, name "LineCare", without Hosting. Note the `apiKey`. It only
   names the project and is not a secret.

Close the database to browsers and create the indexes. `firebase login` opens your browser:

```bash
cd emulators
npx firebase login
npx firebase deploy --only firestore --project $PROJECT
cd ..
```

## 4. Passwords and demo data

Each command waits for you to type a password (at least 12 characters), so it isn't in your shell history:

```bash
read -rs P && printf %s "$P" | gcloud secrets create operator-password --data-file=- ; unset P
read -rs P && printf %s "$P" | gcloud secrets create engineer-password --data-file=- ; unset P
node scripts/demo-data.mjs --project $PROJECT
```

The script creates the three accounts and the invented data. Run it again at any time to reset everything.
It deletes all stops, so it asks you to type the project ID.

## 5. The app's own identity

The app gets only what it needs: read and write Firestore.

```bash
gcloud iam service-accounts create linecare-app
gcloud projects add-iam-policy-binding $PROJECT --role=roles/datastore.user --condition=None \
  --member=serviceAccount:linecare-app@$PROJECT.iam.gserviceaccount.com
gcloud artifacts repositories create linecare --repository-format=docker --location=europe-west1
```

Old images cost storage. In the console, open Artifact Registry, linecare, Edit, and add cleanup policies:
keep the 2 most recent versions, and delete versions older than 1 day.

## 6. First deployment, by hand

```bash
export IMAGE=europe-west1-docker.pkg.dev/$PROJECT/linecare/app:first
export API_KEY=the-apiKey-from-step-3
gcloud auth configure-docker europe-west1-docker.pkg.dev
docker build -t $IMAGE \
  --build-arg VITE_FIREBASE_API_KEY=$API_KEY \
  --build-arg VITE_FIREBASE_PROJECT_ID=$PROJECT \
  --build-arg VITE_VIEWER_EMAIL=viewer@linecare.example \
  --build-arg VITE_VIEWER_PASSWORD=look-around-2027 .
docker push $IMAGE
gcloud run deploy linecare --image=$IMAGE --region=europe-west1 --allow-unauthenticated \
  --service-account=linecare-app@$PROJECT.iam.gserviceaccount.com \
  --min-instances=0 --max-instances=2 --memory=1Gi --cpu=1 --cpu-boost \
  --set-env-vars=GCP_PROJECT_ID=$PROJECT
```

`--allow-unauthenticated` lets browsers load the page. The API still checks a token on every request.

`--cpu-boost` lends the app more processor power while it starts. Those seconds count towards the free amount.

**Undo a bad release:**

```bash
gcloud run revisions list --service=linecare --region=europe-west1
gcloud run services update-traffic linecare --region=europe-west1 --to-revisions=GOOD_REVISION=100
```

After that, new deployments get no traffic until you run the same command with `--to-latest`.

## 7. Let GitHub deploy, without a key

```bash
export REPO=YOUR_GITHUB_NAME/linecare
export NUMBER=$(gcloud projects describe $PROJECT --format='value(projectNumber)')
export DEPLOYER=deployer@$PROJECT.iam.gserviceaccount.com

gcloud iam service-accounts create deployer
gcloud projects add-iam-policy-binding $PROJECT --member=serviceAccount:$DEPLOYER --role=roles/run.developer --condition=None
gcloud artifacts repositories add-iam-policy-binding linecare --location=europe-west1 \
  --member=serviceAccount:$DEPLOYER --role=roles/artifactregistry.writer
gcloud iam service-accounts add-iam-policy-binding linecare-app@$PROJECT.iam.gserviceaccount.com \
  --member=serviceAccount:$DEPLOYER --role=roles/iam.serviceAccountUser

gcloud iam workload-identity-pools create github --location=global
gcloud iam workload-identity-pools providers create-oidc github --location=global \
  --workload-identity-pool=github --issuer-uri=https://token.actions.githubusercontent.com \
  --attribute-mapping=google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.ref=assertion.ref \
  --attribute-condition="assertion.repository == '$REPO' && assertion.ref == 'refs/heads/main'"
gcloud iam service-accounts add-iam-policy-binding $DEPLOYER --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$NUMBER/locations/global/workloadIdentityPools/github/attribute.repository/$REPO"
```

The condition is the important part: only the `main` branch of your repository gets in. Then tell GitHub
the values. None of them is secret. Set the project ID last, because it switches deployments on:

```bash
gh variable set GCP_IDENTITY_PROVIDER --body "projects/$NUMBER/locations/global/workloadIdentityPools/github/providers/github"
gh variable set VITE_FIREBASE_API_KEY --body "$API_KEY"
gh variable set VITE_VIEWER_EMAIL --body viewer@linecare.example
gh variable set VITE_VIEWER_PASSWORD --body look-around-2027
gh variable set GCP_PROJECT_ID --body "$PROJECT"
```

Also turn on branch protection: GitHub, Settings, Rules, New branch ruleset, target `main`, require a pull
request and require the status check `test`.

## 8. Demo signals through Pub/Sub (optional)

```bash
export URL=$(gcloud run services describe linecare --region=europe-west1 --format='value(status.url)')
gcloud services enable pubsub.googleapis.com
gcloud iam service-accounts create pubsub-push
gcloud pubsub topics create machine-events
gcloud pubsub topics add-iam-policy-binding machine-events --role=roles/pubsub.publisher \
  --member=serviceAccount:linecare-app@$PROJECT.iam.gserviceaccount.com
gcloud run services update linecare --region=europe-west1 --update-env-vars=MACHINE_EVENTS_DELIVERY=pubsub,MACHINE_EVENTS_TOPIC=machine-events,MACHINE_EVENTS_PUSH_AUDIENCE=$URL,MACHINE_EVENTS_PUSH_SERVICE_ACCOUNT=pubsub-push@$PROJECT.iam.gserviceaccount.com
gcloud pubsub subscriptions create machine-events-push --topic=machine-events \
  --push-endpoint=$URL/internal/machine-events --push-auth-token-audience=$URL \
  --push-auth-service-account=pubsub-push@$PROJECT.iam.gserviceaccount.com \
  --message-retention-duration=10m --min-retry-delay=10s
```

A message that can never be read is tried for 10 minutes and then dropped.

## 9. Before and after from BigQuery (optional)

```bash
export NUMBER=$(gcloud projects describe $PROJECT --format='value(projectNumber)')
export APP=serviceAccount:linecare-app@$PROJECT.iam.gserviceaccount.com
gcloud services enable bigquery.googleapis.com pubsub.googleapis.com
bq --location=europe-west1 mk --dataset $PROJECT:linecare
bq mk --table --time_partitioning_field=day $PROJECT:linecare.stop_versions infra/stop-versions.json
bq add-iam-policy-binding --member=serviceAccount:service-$NUMBER@gcp-sa-pubsub.iam.gserviceaccount.com \
  --role=roles/bigquery.dataEditor --table=true $PROJECT:linecare.stop_versions
bq add-iam-policy-binding --member=$APP --role=roles/bigquery.dataViewer --table=true $PROJECT:linecare.stop_versions
gcloud projects add-iam-policy-binding $PROJECT --member=$APP --role=roles/bigquery.jobUser --condition=None

gcloud pubsub topics create stop-versions
gcloud pubsub topics add-iam-policy-binding stop-versions --member=$APP --role=roles/pubsub.publisher
gcloud pubsub subscriptions create stop-versions-to-bigquery --topic=stop-versions \
  --bigquery-table=$PROJECT:linecare.stop_versions --use-table-schema
gcloud run services update linecare --region=europe-west1 --update-env-vars=STOP_EXPORT_TOPIC=stop-versions
```

Each save, correction and demo tick sends up to 20 waiting stops. Let the demo line run for a minute, then
look: `bq query --use_legacy_sql=false 'SELECT COUNT(*) FROM linecare.stop_versions'`. If rows arrive, switch over:

```bash
gcloud run services update linecare --region=europe-west1 \
  --update-env-vars=IMPACT_SOURCE=bigquery,IMPACT_TABLE=$PROJECT.linecare.stop_versions
```

Resetting the demo data doesn't empty this table. Run `bq query --use_legacy_sql=false 'TRUNCATE TABLE linecare.stop_versions'` first.

## 10. One email alert for server errors

Console, Logging, Logs Explorer, enter this query, then Create alert:

```
resource.type="cloud_run_revision" resource.labels.service_name="linecare" severity>=ERROR
```

Choose at most one email per hour. To find one request in the logs, search for its `requestId`, which the
browser shows as the `X-Request-Id` header.

## Turn everything off

```bash
gcloud projects delete $PROJECT
```

This deletes the whole project. Google keeps it for 30 days in case you change your mind.

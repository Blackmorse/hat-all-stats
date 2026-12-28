# Developing Hattid

## Prerequisites

- JDK 21 and sbt. The build pins sbt 1.9.0 and Scala 3.7.4.
- Node.js 24 (the frontend image uses Node 24) and npm.
- Docker with the Compose plugin for a local ClickHouse instance, or an
  existing ClickHouse instance with the `hattrick` schema.
- Hattrick CHPP OAuth credentials for the API and loader. The API fetches
  translations from CHPP at startup, even when using local sample data.

## Run locally

### 1. Start ClickHouse

From the repository root:

```sh
docker compose up -d hattrick-clickhouse
```

This exposes ClickHouse on port `8123`. Use the local `CLICKHOUSE_USER` and
`CLICKHOUSE_PASSWORD` from [`docker-compose.yml`](docker-compose.yml). The
container applies the SQL in [`sql/init_scripts/`](sql/init_scripts/) on first
initialization. The other Compose services still reference the retired web and
frontend setup; start the API and frontend separately as shown below.

The repository includes a small historical dataset. The seed script uses the
default ClickHouse account, so with the Compose credentials you may see
authentication errors from that script. Once ClickHouse has finished starting,
run it with the configured account:

```sh
docker compose exec -T hattrick-clickhouse bash -c '
  clickhouse-client() {
    command clickhouse-client --user "$CLICKHOUSE_USER" --password "$CLICKHOUSE_PASSWORD" "$@"
  }
  export -f clickhouse-client
  bash /docker-entrypoint-initdb.d/10-insert-data.sh
'
```

The script seeds only empty tables. The fixtures cover a subset of historical
matches, players and rankings, so current pages may have no results. Use the
[loader](#load-data-from-hattrick) to fetch current data.

### 2. Start the REST API

Create `web-zio/conf/configuration.conf` with the following HOCON
configuration. Replace the placeholders with your own credentials and the
ClickHouse credentials from the previous step.

```hocon
hattrick {
  customerKey = "<CHPP consumer key>"
  customerSecret = "<CHPP consumer secret>"
  accessToken = "<CHPP access token>"
  accessTokenSecret = "<CHPP access token secret>"
}

db.default {
  driver = "ru.yandex.clickhouse.ClickHouseDriver"
  url = "jdbc:clickhouse://localhost:8123/hattrick"
  user = "<ClickHouse user>"
  password = "<ClickHouse password>"
  logStatements = false
}
```

From the repository root:

```sh
sbt "webZio/run web-zio/conf/configuration.conf"
```

The API takes the config path as its first argument and listens on port `9000`.
Keep the local config out of version control; it is gitignored.

### 3. Start the frontend

In a separate terminal, from the repository root:

```sh
cd front
npm ci
VITE_HATTID_SERVER_URL= npm run dev -- --strictPort
```

Open <http://localhost:5173>. The empty API base URL makes the browser send
relative `/api` requests, which Vite proxies to `http://localhost:9000`. For a
persistent local override, put `VITE_HATTID_SERVER_URL=` in `front/.env.local`.
Without the override, the checked-in `front/.env` directs requests to
`https://hattid.com`.

## Load data from Hattrick

From the repository root:

```sh
cp akka-loader/src/main/resources/application-example.conf \
   akka-loader/src/main/resources/application.conf
```

In the local copy, set `tokens.authCustomerKey`, `tokens.clientSecret`,
`tokens.authToken` and `tokens.tokenSecret` to the CHPP consumer key, consumer
secret, access token and access token secret respectively. Fill in
`crobox.clickhouse.client.connection` and
`crobox.clickhouse.client.authentication` for your ClickHouse instance. Keep
`database_name` set to `hattrick` and use `http://localhost:9000/api` for
`hattid_web_url` to send loading notifications to the local API.

Example commands:

```sh
sbt "akkaLoader/run load --entity league --leagues 100"
sbt "akkaLoader/run schedule --entity cup"
sbt "akkaLoader/run loadScheduled --entity auto"
```

`load` queues the specified leagues immediately. `schedule` queues upcoming
load times and accepts `--from` to start at a particular league. Both accept
`league` or `cup` as the entity. `loadScheduled` runs the scheduled loads and
also accepts `auto` to choose the entity based on the day of the week. For
`--leagues` and `--from`, use CHPP league IDs or exact league names.

Include league ID `100` in league loads when populating a local database: the
API uses it as the reference for the current league round.

## Build and test

From the repository root:

```sh
sbt compile
sbt webZio/test
sbt webZio/assembly akkaLoader/assembly
```

The backend test suite checks generated queries without a running database.
See [`web-zio/AGENTS.md`](web-zio/AGENTS.md) for backend layout and query-test
conventions. For schema changes, add a new numbered file in
[`sql/init_scripts/`](sql/init_scripts/) so it can also be applied to existing
databases.

From `front/`, after installing dependencies:

```sh
npm run build
npm run lint
```

Vite writes the production frontend to `front/dist/`.

## Container images

The [GitHub Actions workflows](.github/workflows/) publish `amd64` and `arm64`
images to `ghcr.io/blackmorse/hat-all-stats` on pushes to `master` that match
each workflow's path filters:

| Image | Dockerfile |
| --- | --- |
| `webzio` | [`Dockerfile_webZio`](Dockerfile_webZio) |
| `akka_loader` | [`Dockerfile_akka_loader`](Dockerfile_akka_loader) |
| `front` | [`front/Dockerfile`](front/Dockerfile) |

Parts of [`ansible/`](ansible/) still target the retired stack. Use the
Dockerfiles and workflows above as the reference for current image builds.

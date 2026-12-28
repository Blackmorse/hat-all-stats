# Hattid

[Hattid](https://hattid.com) is a statistics site for the online football manager
[Hattrick](https://www.hattrick.org/). It was originally called AlltidLike,
after the Alltid statistics site that inspired it.

Browse rankings and historical statistics for clubs, players, series, divisions
and countries. Club pages include team rating trends, memorable matches and
all-time player records.

## How it works

The Scala loader fetches league and cup data from the Hattrick CHPP API and writes
it to ClickHouse. A Scala REST API serves the stored statistics and fetches some
live data from CHPP. The React frontend uses that API to display tables, charts
and match details.

| Directory | Role |
| --- | --- |
| [`front/`](front/) | React, TypeScript and Vite frontend |
| [`web-zio/`](web-zio/) | ZIO HTTP REST API under `/api` |
| [`akka-loader/`](akka-loader/) | Apache Pekko batch loader |
| [`chpp/`](chpp/) | Shared Scala client and XML models for Hattrick CHPP |
| [`scala-common/`](scala-common/) | Shared constants and utilities |
| [`sqlBuilder/`](sqlBuilder/) | SQL query builder used by the API |
| [`sql/init_scripts/`](sql/init_scripts/) | ClickHouse schema and sample data |

See [DEVELOP.md](DEVELOP.md) for local setup, CHPP configuration, build and test
commands, and how to run the loader.

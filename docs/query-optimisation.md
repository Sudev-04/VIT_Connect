# Query optimisation: what was measured and what changed

All numbers below are **measured**, not estimated. This page explains how, what changed, and what was
deliberately *not* changed.

## How it was measured

- **Data:** a separate database filled by [`backend/perf/seed.sql`](../backend/perf/seed.sql) at roughly
  all-VIT scale: 60,000 students across 4 campuses, 300 skills (popular ones much more common, like real life),
  284k student-skill links, 200,000 posts, 394k post-skill links, 300,000 comments, 300,000 likes and
  160,000 connections.
- **Queries:** [`backend/perf/benchmark.py`](../backend/perf/benchmark.py) runs the same SQL that Hibernate
  generates for each endpoint (checked with `spring.jpa.show-sql`), 7 times each with
  `EXPLAIN (ANALYZE, BUFFERS)`, and reports the **median** execution time and the plan PostgreSQL chose.
- **Environment:** PostgreSQL 16 in a cloud dev workspace, warm cache. Absolute times will differ on another
  machine (e.g. PostgreSQL 17 on a laptop); the before/after *ratios* and plan changes are the point.
- **Reproduce:** create an empty database, apply migrations V1 to V3, run `seed.sql`, run
  `python3 benchmark.py before`, apply `V4__performance_indexes.sql` + `ANALYZE`, run `python3 benchmark.py after`.

## 1. N+1 queries: 17 → 3 SQL statements per page

Loading a feed page of 15 posts ran **17** SQL statements: 1 for the posts, 1 for "which did I like",
and **one per post** to load its skills. People search had the same problem with each student's skills.

- **Fix:** `hibernate.default_batch_fetch_size: 50` (skills for a whole page load in one `WHERE id IN (...)`
  query), plus an explicit one-query skill load for the feed.
- **Result:** **3 statements** for both endpoints, whatever the page size.
- **Guarded by a test:** [`QueryCountTest`](../backend/src/test/java/com/vitconnect/QueryCountTest.java) counts the
  statements with Hibernate statistics and fails the build if the number grows.
- **A real bug the test caught:** batch fetching alone fixed people search but *not* the feed. The feed runs a
  native SQL query ("which posts did I like") between loading the posts and reading their skills, and that
  native query cleared Hibernate's batch queue, silently bringing back one query per post. The feed now loads
  all skills for the page in one explicit query, so it no longer depends on query order.

## 2. Indexes (migration V4): before vs after

Before V4, every query below was a sequential scan (PostgreSQL reading the whole table).
Times are median milliseconds.

| # | Query | Before (ms) | After (ms) | Speed-up |
|---|---|---:|---:|---:|
| S1 | People search: popular skill (react), page 1 | 32.8 | 22.16 | 1.5× |
| S2 | People search: niche skill (skill-200), page 1 | 21.7 | 2.83 | 8× |
| S3 | People search: niche skill, total count | 23.0 | 1.89 | 12× |
| S4 | People search: name contains 'priya iyer', page 1 | 14.3 | 0.67 | 21× |
| F1 | Feed: first page | 109.5 | 1.00 | 109× |
| F2 | Feed: page 500 with OFFSET | 155.9 | 36.43 | 4× |
| F3 | Feed: page 500 with cursor (a < x OR (a = x AND b < y)) | 107.5 | 13.32 | 8× |
| F4 | Feed: page 500 with cursor (row comparison (a, b) < (x, y)) | 122.0 | 0.98 | 125× |
| T1 | Team finder: open team requests needing 'android' | 57.1 | 25.73 | 2× |
| P1 | A student's own posts (profile page) | 28.5 | 0.16 | 178× |
| C1 | Comments on a post, page 1 | 15.3 | 0.19 | 82× |
| N1 | Incoming connection requests | 7.6 | 0.15 | 49× |
| N2 | Connection between two students (OR form) | 8.6 | 0.15 | 57× |
| N3 | Feed: my connections only, first page (first version: sub-queries) | 73.5 | 138.30 | 0.5× |
| N4a | Feed: my connections only, step 1: look up connection ids | 15.0 | 0.17 | 90× |
| N4b | Feed: my connections only, step 2: posts by those ids (final version) | 30.3 | 0.47 | 65× |

What each index is for is commented in
[`V4__performance_indexes.sql`](../backend/src/main/resources/db/migration/V4__performance_indexes.sql).
Highlights:

- **Feed first page: 109 ms → 1.0 ms.** Without an index PostgreSQL read and sorted all 200k posts to return 21.
  An index in the feed's exact order (`created_at DESC, id DESC`) lets it read only the 21 rows it needs.
- **Name search: 14 ms → 0.7 ms.** `LIKE '%priya%'` can't use a normal index because of the leading `%`;
  a trigram (`pg_trgm`) GIN index can.
- **Profile posts, comments, connection requests: 50× to 180× faster**, each from a composite index that
  matches the query's filter *and* sort order.

## 3. Query rewrites the measurements led to

**Cursor pagination, written as a row comparison (F3 → F4: 13 ms → 1 ms).**
The feed pages with a cursor (`before=<last post>`) instead of `OFFSET`. Written as
`created_at < x OR (created_at = x AND id < y)`, PostgreSQL scanned from the top of the index and filtered.
Written as the equivalent row comparison `(created_at, id) < (x, y)`, it starts the index scan exactly at the
cursor. The feed now uses the row form (`PostFeedRepository`).

**Cursor vs OFFSET (F2 vs F4: 36 ms vs 1 ms on page 500).** With `OFFSET 10000`, PostgreSQL still walks
10,000 index entries and throws them away; the cost grows with every page. The cursor stays at about 1 ms on
any page, and new posts arriving don't shift or duplicate items between pages.

**"My connections" feed (N3 → N4: 138 ms → 0.6 ms). An index made this one *slower* at first.**
The first version filtered posts with sub-queries on `connections`. After adding the feed index it went from
74 ms to **138 ms**: PostgreSQL chose to walk all posts newest-first and test each author against the
sub-queries, which is slow for a student with only 16 connections. The fix is two simple queries:
look up the connection ids (0.17 ms), then fetch posts with `author_id IN (...)` using the per-author index
(0.47 ms).

## 4. What was deliberately not changed

- **Searching a very popular skill is still ~22 ms (S1).** "react" matches 7,700 students who then have to be
  sorted by name. The index helps finding them (33 → 22 ms) but not the sort. Fine at this scale; a search
  engine would be the next step at much larger scale.
- **Team finder for a popular skill is ~26 ms (T1).** A partial index on open team requests was tested: 31 → 25 ms
  for a popular skill and no change for niche ones. Not worth an extra index to maintain on every write.
- **No index on `users.campus`.** There are only 4 campuses, so a campus filter matches about 20% of all students.
  PostgreSQL would read most of the table anyway, so an index would only slow down writes.
- **Like/comment counts are stored on the post** (`like_count`, `comment_count`) and changed with atomic
  `SET like_count = like_count + 1` updates, so the feed never runs `COUNT(*)` per post and two students liking
  at the same moment are both counted.

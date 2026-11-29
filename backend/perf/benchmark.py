#!/usr/bin/env python3
"""
Times the API's real queries against the seeded benchmark database (see seed.sql).

Each query runs 7 times with EXPLAIN (ANALYZE, BUFFERS); we report the median execution time
and the scan types PostgreSQL chose, so "before" and "after" adding indexes can be compared.
The SQL mirrors what Hibernate generates for each endpoint (checked with spring.jpa.show-sql).

Usage:  python3 benchmark.py <label>          (reads PG* env vars; database vitconnect_perf)
"""
import json
import os
import statistics
import subprocess
import sys

DB = os.environ.get("PERF_DB", "vitconnect_perf")
RUNS = 7


def psql(sql: str) -> str:
    out = subprocess.run(["psql", "-h", "localhost", "-U", "vitconnect", "-d", DB, "-At", "-c", sql],
                         capture_output=True, text=True, check=True)
    return out.stdout.strip()


def scalar(sql: str) -> str:
    return psql(sql).splitlines()[0]


# Pick realistic parameters from the data itself.
ME = scalar("SELECT addressee_id FROM connections WHERE status='PENDING' GROUP BY addressee_id ORDER BY count(*) DESC, addressee_id LIMIT 1")
SOCIAL = scalar("SELECT u FROM (SELECT requester_id u FROM connections WHERE status='ACCEPTED' UNION ALL SELECT addressee_id FROM connections WHERE status='ACCEPTED') x GROUP BY u ORDER BY count(*) DESC, u LIMIT 1")
OTHER = scalar(f"SELECT requester_id FROM connections WHERE addressee_id={ME} LIMIT 1")
AUTHOR = scalar("SELECT author_id FROM posts GROUP BY author_id ORDER BY count(*) DESC, author_id LIMIT 1")
POST = scalar("SELECT id FROM posts ORDER BY comment_count DESC, id LIMIT 1")
SOCIAL_IDS = scalar(f"SELECT string_agg(x::text, ',') FROM (SELECT {SOCIAL} x UNION SELECT addressee_id FROM connections WHERE requester_id = {SOCIAL} AND status = 'ACCEPTED' UNION SELECT requester_id FROM connections WHERE addressee_id = {SOCIAL} AND status = 'ACCEPTED') t")
CUR_TS, CUR_ID = psql("SELECT created_at, id FROM posts ORDER BY created_at DESC, id DESC OFFSET 9999 LIMIT 1").split("|")

FEED_COLS = "p.*, a.id AS a_id, a.full_name, a.campus, a.branch, a.graduation_year"
USER_COLS = "u.*"

QUERIES = [
    ("S1", "People search: popular skill (react), page 1",
     f"""SELECT {USER_COLS} FROM users u JOIN user_skills us ON u.id = us.user_id JOIN skills s ON s.id = us.skill_id
         WHERE u.id <> {ME} AND s.name = 'react' ORDER BY u.full_name, u.id LIMIT 20"""),
    ("S2", "People search: niche skill (skill-200), page 1",
     f"""SELECT {USER_COLS} FROM users u JOIN user_skills us ON u.id = us.user_id JOIN skills s ON s.id = us.skill_id
         WHERE u.id <> {ME} AND s.name = 'skill-200' ORDER BY u.full_name, u.id LIMIT 20"""),
    ("S3", "People search: niche skill, total count",
     f"""SELECT count(u.id) FROM users u JOIN user_skills us ON u.id = us.user_id JOIN skills s ON s.id = us.skill_id
         WHERE u.id <> {ME} AND s.name = 'skill-200'"""),
    ("S4", "People search: name contains 'priya iyer', page 1",
     f"""SELECT {USER_COLS} FROM users u WHERE u.id <> {ME} AND lower(u.full_name) LIKE '%priya iyer%'
         ORDER BY u.full_name, u.id LIMIT 20"""),
    ("F1", "Feed: first page",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id
         ORDER BY p.created_at DESC, p.id DESC LIMIT 21"""),
    ("F2", "Feed: page 500 with OFFSET",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id
         ORDER BY p.created_at DESC, p.id DESC OFFSET 10000 LIMIT 21"""),
    ("F3", "Feed: page 500 with cursor (a < x OR (a = x AND b < y))",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id
         WHERE (p.created_at < '{CUR_TS}' OR (p.created_at = '{CUR_TS}' AND p.id < {CUR_ID}))
         ORDER BY p.created_at DESC, p.id DESC LIMIT 21"""),
    ("F4", "Feed: page 500 with cursor (row comparison (a, b) < (x, y))",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id
         WHERE (p.created_at, p.id) < ('{CUR_TS}', {CUR_ID})
         ORDER BY p.created_at DESC, p.id DESC LIMIT 21"""),
    ("T1", "Team finder: open team requests needing 'android'",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id
         WHERE p.type = 'TEAM_REQUEST' AND p.team_status = 'OPEN'
           AND EXISTS (SELECT 1 FROM post_skills ps JOIN skills s ON s.id = ps.skill_id
                       WHERE ps.post_id = p.id AND s.name = 'android')
         ORDER BY p.created_at DESC, p.id DESC LIMIT 21"""),
    ("P1", "A student's own posts (profile page)",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id WHERE a.id = {AUTHOR}
         ORDER BY p.created_at DESC, p.id DESC LIMIT 21"""),
    ("C1", "Comments on a post, page 1",
     f"""SELECT c.*, u.full_name FROM comments c JOIN users u ON u.id = c.author_id WHERE c.post_id = {POST}
         ORDER BY c.created_at, c.id LIMIT 20"""),
    ("N1", "Incoming connection requests",
     f"""SELECT c.*, u.full_name FROM connections c JOIN users u ON u.id = c.requester_id
         WHERE c.addressee_id = {ME} AND c.status = 'PENDING' ORDER BY c.created_at DESC, c.id DESC"""),
    ("N2", "Connection between two students (OR form)",
     f"""SELECT * FROM connections c WHERE (c.requester_id = {ME} AND c.addressee_id = {OTHER})
         OR (c.requester_id = {OTHER} AND c.addressee_id = {ME})"""),
    ("N3", "Feed: my connections only, first page (first version: sub-queries)",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id
         WHERE (a.id = {SOCIAL}
                OR a.id IN (SELECT c.addressee_id FROM connections c WHERE c.requester_id = {SOCIAL} AND c.status = 'ACCEPTED')
                OR a.id IN (SELECT c.requester_id FROM connections c WHERE c.addressee_id = {SOCIAL} AND c.status = 'ACCEPTED'))
         ORDER BY p.created_at DESC, p.id DESC LIMIT 21"""),
    ("N4a", "Feed: my connections only, step 1: look up connection ids",
     f"""SELECT addressee_id FROM connections WHERE requester_id = {SOCIAL} AND status = 'ACCEPTED'
         UNION SELECT requester_id FROM connections WHERE addressee_id = {SOCIAL} AND status = 'ACCEPTED'"""),
    ("N4b", "Feed: my connections only, step 2: posts by those ids (final version)",
     f"""SELECT {FEED_COLS} FROM posts p JOIN users a ON a.id = p.author_id WHERE a.id IN ({SOCIAL_IDS})
         ORDER BY p.created_at DESC, p.id DESC LIMIT 21"""),
]


def scans(plan: dict) -> list:
    """Collects the interesting plan nodes, e.g. 'Seq Scan on posts' or 'Index Scan using idx_x'."""
    found = []
    node = plan.get("Node Type", "")
    if "Scan" in node and node not in ("Subquery Scan", "Function Scan"):
        what = plan.get("Index Name") or plan.get("Relation Name") or ""
        found.append(f"{node} ({what})" if what else node)
    for child in plan.get("Plans", []):
        found.extend(scans(child))
    return found


def main() -> None:
    label = sys.argv[1] if len(sys.argv) > 1 else "run"
    results = {}
    for qid, title, sql in QUERIES:
        times = []
        plan_scans = []
        for _ in range(RUNS):
            raw = psql("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + " ".join(sql.split()))
            data = json.loads(raw)[0]
            times.append(data["Execution Time"])
            plan_scans = scans(data["Plan"])
        results[qid] = {"title": title, "median_ms": round(statistics.median(times), 3),
                        "scans": sorted(set(plan_scans))}
        print(f"{qid:3} {results[qid]['median_ms']:>9.3f} ms  {title}  |  {', '.join(results[qid]['scans'])}")
    with open(os.path.join(os.path.dirname(__file__), f"results-{label}.json"), "w") as f:
        json.dump({"params": {"me": ME, "social": SOCIAL, "author": AUTHOR, "post": POST}, "results": results},
                  f, indent=2)


if __name__ == "__main__":
    main()

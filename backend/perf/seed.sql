-- Fills an EMPTY database (after migrations V1-V3) with campus-scale fake data for benchmarking.
-- Scale: 60k students across 4 campuses, 300 skills, 200k posts, 300k comments, 300k likes, 150k connections.
-- Popular skills are much more common than niche ones (like real life), via random()^3.
SELECT setseed(0.42);

INSERT INTO skills (name)
SELECT CASE n WHEN 1 THEN 'python' WHEN 2 THEN 'java' WHEN 3 THEN 'react' WHEN 4 THEN 'machine learning'
              WHEN 5 THEN 'spring boot' WHEN 6 THEN 'android' WHEN 7 THEN 'figma' WHEN 8 THEN 'docker'
              ELSE 'skill-' || n END
FROM generate_series(1, 300) n;

INSERT INTO users (email, password_hash, full_name, campus, branch, graduation_year, created_at, updated_at)
SELECT 'student' || n || '@' || CASE c WHEN 'AP' THEN 'vitapstudent.ac.in' WHEN 'BHOPAL' THEN 'vitbhopal.ac.in' ELSE 'vitstudent.ac.in' END,
       '$2a$10$abcdefghijklmnopqrstuuJ3Q5zQx1q6W6Rk1yq9yYd4QmQ1zG2iK',
       (ARRAY['Aarav','Priya','Rahul','Ananya','Vikram','Sneha','Arjun','Divya','Karthik','Meera',
              'Rohan','Kavya','Aditya','Pooja','Siddharth','Nisha','Varun','Shreya','Harsh','Lakshmi',
              'Nikhil','Aishwarya','Manoj','Riya','Suresh','Tanvi','Abhishek','Deepa','Gautam','Isha',
              'Kiran','Neha','Pranav','Swathi','Rajesh','Bhavna','Akash','Keerthi','Sai','Fathima'])[1 + floor(random() * 40)::int]
       || ' ' ||
       (ARRAY['Sharma','Reddy','Nair','Iyer','Kumar','Rao','Patel','Singh','Menon','Gupta',
              'Pillai','Das','Verma','Naidu','Joshi','Krishnan','Mehta','Bose','Shetty','Chowdary',
              'Mishra','Agarwal','Kapoor','Banerjee','Varma','Hegde','Saxena','Kulkarni','Desai','Thomas',
              'Mathew','Khan','Yadav','Pandey','Sinha','Ghosh','Raju','Subramanian','Prasad','Jain'])[1 + floor(random() * 40)::int],
       c,
       (ARRAY['CSE','ECE','EEE','MECH','IT','AI&ML','Civil','Biotech'])[1 + floor(random() * 8)::int],
       2024 + floor(random() * 5)::int,
       now() - random() * interval '3 years', now()
FROM (SELECT n, (ARRAY['VELLORE','VELLORE','CHENNAI','AP','BHOPAL'])[1 + floor(random() * 5)::int] AS c
      FROM generate_series(1, 60000) n) t;

INSERT INTO user_skills (user_id, skill_id)
SELECT DISTINCT u.id, 1 + floor(300 * power(random(), 3))::int
FROM users u CROSS JOIN generate_series(1, 5)
ON CONFLICT DO NOTHING;

INSERT INTO posts (author_id, type, content, title, event_name, team_size_needed, team_status, created_at, updated_at)
SELECT 1 + floor(random() * 60000)::int,
       CASE WHEN r < 0.2 THEN 'TEAM_REQUEST' ELSE 'GENERAL' END,
       'Post number ' || n || ' about campus life, projects and events',
       CASE WHEN r < 0.2 THEN 'Team for project ' || n END,
       CASE WHEN r < 0.2 THEN 'Hackathon ' || (n % 50) END,
       CASE WHEN r < 0.2 THEN 1 + floor(random() * 4)::int END,
       CASE WHEN r < 0.2 THEN (CASE WHEN random() < 0.7 THEN 'OPEN' ELSE 'CLOSED' END) END,
       ts, ts
FROM (SELECT n, random() AS r, now() - random() * interval '365 days' AS ts FROM generate_series(1, 200000) n) t;

INSERT INTO post_skills (post_id, skill_id)
SELECT DISTINCT p.id, 1 + floor(300 * power(random(), 3))::int
FROM posts p CROSS JOIN generate_series(1, 2)
ON CONFLICT DO NOTHING;

INSERT INTO comments (post_id, author_id, content, created_at)
SELECT 1 + floor(random() * 200000)::int, 1 + floor(random() * 60000)::int, 'Nice! Count me in.',
       now() - random() * interval '365 days'
FROM generate_series(1, 300000);

INSERT INTO post_likes (post_id, user_id)
SELECT 1 + floor(random() * 200000)::int, 1 + floor(random() * 60000)::int
FROM generate_series(1, 300000)
ON CONFLICT DO NOTHING;

INSERT INTO connections (requester_id, addressee_id, status, created_at, responded_at)
SELECT a, b, CASE WHEN random() < 0.8 THEN 'ACCEPTED' ELSE 'PENDING' END, now() - interval '30 days', now()
FROM (SELECT DISTINCT ON (LEAST(a, b), GREATEST(a, b)) a, b
      FROM (SELECT 1 + floor(random() * 60000)::int a, 1 + floor(random() * 60000)::int b
            FROM generate_series(1, 160000)) x
      WHERE a <> b) y
ON CONFLICT DO NOTHING;

-- Keep the denormalised counters honest.
UPDATE posts p SET like_count = l.c FROM (SELECT post_id, count(*) c FROM post_likes GROUP BY post_id) l WHERE l.post_id = p.id;
UPDATE posts p SET comment_count = c.c FROM (SELECT post_id, count(*) c FROM comments GROUP BY post_id) c WHERE c.post_id = p.id;

VACUUM ANALYZE;

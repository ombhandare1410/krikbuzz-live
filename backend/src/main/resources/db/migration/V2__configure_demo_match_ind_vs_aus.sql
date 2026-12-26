-- =============================================================================
-- V2: Configure Main Demonstration Match (`demo`) as India (IND) vs Australia (AUS)
-- Safe for BOTH:
--   1. Existing Phase 2 MySQL databases containing Mumbai Mavericks (MUM) vs Bengaluru Blazers (BLR)
--   2. Fresh empty MySQL databases initialized by V1__init_schema.sql
-- Guarantees:
--   - Preserves ALL users and any unrelated non-`demo` matches/data
--   - Cleans dependent `demo` match records ONLY when `demo` is still using legacy fictional teams
--   - Never resets live IND vs AUS match data if already migrated
--   - Removes orphaned legacy MUM/BLR teams only if unreferenced by any remaining match or innings
-- =============================================================================

-- 1. Upsert official India (IND) and Australia (AUS) teams
INSERT INTO teams (id, code, name, color)
VALUES
    ('11111111-1111-4111-8111-111111111101', 'IND', 'India', '#2563eb'),
    ('22222222-2222-4222-8222-222222222202', 'AUS', 'Australia', '#eab308')
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    color = VALUES(color),
    updated_at = CURRENT_TIMESTAMP(6);

SET @ind_id = (SELECT id FROM teams WHERE code = 'IND' LIMIT 1);
SET @aus_id = (SELECT id FROM teams WHERE code = 'AUS' LIMIT 1);

-- 2. Upsert India Playing XI (positions 7-11 form the 5-bowler attack used by BallSimulatorService)
INSERT INTO players (id, team_id, name, role, order_idx)
VALUES
    ('11111111-1111-4111-8111-000000000101', @ind_id, 'Rohit Sharma', 'BATTER', 1),
    ('11111111-1111-4111-8111-000000000102', @ind_id, 'Yashasvi Jaiswal', 'BATTER', 2),
    ('11111111-1111-4111-8111-000000000103', @ind_id, 'Virat Kohli', 'BATTER', 3),
    ('11111111-1111-4111-8111-000000000104', @ind_id, 'Suryakumar Yadav', 'BATTER', 4),
    ('11111111-1111-4111-8111-000000000105', @ind_id, 'Rishabh Pant', 'WICKET_KEEPER', 5),
    ('11111111-1111-4111-8111-000000000106', @ind_id, 'Hardik Pandya', 'ALL_ROUNDER', 6),
    ('11111111-1111-4111-8111-000000000107', @ind_id, 'Ravindra Jadeja', 'ALL_ROUNDER', 7),
    ('11111111-1111-4111-8111-000000000108', @ind_id, 'Axar Patel', 'ALL_ROUNDER', 8),
    ('11111111-1111-4111-8111-000000000109', @ind_id, 'Kuldeep Yadav', 'BOWLER', 9),
    ('11111111-1111-4111-8111-000000000110', @ind_id, 'Jasprit Bumrah', 'BOWLER', 10),
    ('11111111-1111-4111-8111-000000000111', @ind_id, 'Arshdeep Singh', 'BOWLER', 11)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    role = VALUES(role),
    updated_at = CURRENT_TIMESTAMP(6);

-- 3. Upsert Australia Playing XI (positions 7-11 form the 5-bowler attack used by BallSimulatorService)
INSERT INTO players (id, team_id, name, role, order_idx)
VALUES
    ('22222222-2222-4222-8222-000000000201', @aus_id, 'Travis Head', 'BATTER', 1),
    ('22222222-2222-4222-8222-000000000202', @aus_id, 'Mitchell Marsh', 'ALL_ROUNDER', 2),
    ('22222222-2222-4222-8222-000000000203', @aus_id, 'Steven Smith', 'BATTER', 3),
    ('22222222-2222-4222-8222-000000000204', @aus_id, 'Glenn Maxwell', 'ALL_ROUNDER', 4),
    ('22222222-2222-4222-8222-000000000205', @aus_id, 'Josh Inglis', 'WICKET_KEEPER', 5),
    ('22222222-2222-4222-8222-000000000206', @aus_id, 'Tim David', 'BATTER', 6),
    ('22222222-2222-4222-8222-000000000207', @aus_id, 'Marcus Stoinis', 'ALL_ROUNDER', 7),
    ('22222222-2222-4222-8222-000000000208', @aus_id, 'Pat Cummins', 'BOWLER', 8),
    ('22222222-2222-4222-8222-000000000209', @aus_id, 'Mitchell Starc', 'BOWLER', 9),
    ('22222222-2222-4222-8222-000000000210', @aus_id, 'Adam Zampa', 'BOWLER', 10),
    ('22222222-2222-4222-8222-000000000211', @aus_id, 'Josh Hazlewood', 'BOWLER', 11)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    role = VALUES(role),
    updated_at = CURRENT_TIMESTAMP(6);

-- 4. Detect if an existing `demo` match is still configured with legacy fictional teams
SET @demo_is_legacy = (
    SELECT CASE
        WHEN EXISTS (
            SELECT 1
            FROM matches m
            JOIN teams ta ON ta.id = m.team_a_id
            JOIN teams tb ON tb.id = m.team_b_id
            WHERE m.id = 'demo'
              AND (ta.code <> 'IND' OR tb.code <> 'AUS')
        ) THEN 1
        ELSE 0
    END
);

-- 5. Clean dependent `demo` match records in strict FK-safe order ONLY if migrating from legacy teams
--    (Preserves ALL users and any other matches in the database)
DELETE FROM prediction_scores WHERE match_id = 'demo' AND @demo_is_legacy = 1;
DELETE FROM predictions       WHERE match_id = 'demo' AND @demo_is_legacy = 1;
DELETE FROM commentaries      WHERE match_id = 'demo' AND @demo_is_legacy = 1;
DELETE FROM balls             WHERE match_id = 'demo' AND @demo_is_legacy = 1;
DELETE FROM chat_messages     WHERE match_id = 'demo' AND @demo_is_legacy = 1;
DELETE FROM innings           WHERE match_id = 'demo' AND @demo_is_legacy = 1;

-- 6. Reconfigure existing legacy `demo` match row to India vs Australia
UPDATE matches
SET
    title = 'India vs Australia',
    venue = 'Melbourne Cricket Ground (MCG)',
    format = 'T10',
    max_overs = 10,
    status = 'LIVE',
    team_a_id = @ind_id,
    team_b_id = @aus_id,
    current_cycle = 1,
    current_innings = 1,
    last_seq = 0,
    result_text = NULL,
    updated_at = CURRENT_TIMESTAMP(6)
WHERE id = 'demo' AND @demo_is_legacy = 1;

-- 7. Insert `demo` match if database was fresh (no-op if `demo` already exists)
INSERT IGNORE INTO matches (
    id, title, venue, format, max_overs, status,
    team_a_id, team_b_id, current_cycle, current_innings, last_seq
)
VALUES (
    'demo', 'India vs Australia', 'Melbourne Cricket Ground (MCG)', 'T10', 10, 'LIVE',
    @ind_id, @aus_id, 1, 1, 0
);

-- 8. Ensure initial Innings 1 (India batting, Australia bowling) exists for Cycle 1 (no-op if present)
INSERT IGNORE INTO innings (
    id, match_id, cycle_number, innings_number,
    batting_team_id, bowling_team_id,
    total_runs, wickets, legal_balls, extras, is_completed
)
VALUES (
    '33333333-3333-4333-8333-333333333301', 'demo', 1, 1,
    @ind_id, @aus_id,
    0, 0, 0, 0, b'0'
);

-- 9. Remove orphaned legacy fictional teams (MUM / BLR) & cascaded players only if completely unreferenced
DELETE FROM teams
WHERE code IN ('MUM', 'BLR')
  AND NOT EXISTS (SELECT 1 FROM matches m WHERE m.team_a_id = teams.id OR m.team_b_id = teams.id)
  AND NOT EXISTS (SELECT 1 FROM innings i WHERE i.batting_team_id = teams.id OR i.bowling_team_id = teams.id);

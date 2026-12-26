-- Krikbuzz Live Phase 1 Schema (MySQL 8 / InnoDB) — includes Phase 2 tables ready for seamless extension

CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'FAN',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_users_email UNIQUE (email),
    INDEX idx_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE teams (
    id VARCHAR(36) PRIMARY KEY,
    code VARCHAR(16) NOT NULL,
    name VARCHAR(120) NOT NULL,
    color VARCHAR(32) NOT NULL DEFAULT '#84cc16',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_teams_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE players (
    id VARCHAR(36) PRIMARY KEY,
    team_id VARCHAR(36) NOT NULL,
    name VARCHAR(120) NOT NULL,
    role VARCHAR(40) NOT NULL,
    order_idx INT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_players_team_order UNIQUE (team_id, order_idx),
    INDEX idx_players_team_id (team_id),
    CONSTRAINT fk_players_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE matches (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    venue VARCHAR(200) NOT NULL,
    format VARCHAR(20) NOT NULL DEFAULT 'T10',
    max_overs INT NOT NULL DEFAULT 10,
    status VARCHAR(20) NOT NULL DEFAULT 'LIVE',
    team_a_id VARCHAR(36) NOT NULL,
    team_b_id VARCHAR(36) NOT NULL,
    current_cycle INT NOT NULL DEFAULT 1,
    current_innings INT NOT NULL DEFAULT 1,
    last_seq INT NOT NULL DEFAULT 0,
    result_text VARCHAR(255),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_matches_status (status),
    CONSTRAINT fk_matches_team_a FOREIGN KEY (team_a_id) REFERENCES teams(id),
    CONSTRAINT fk_matches_team_b FOREIGN KEY (team_b_id) REFERENCES teams(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE innings (
    id VARCHAR(36) PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    cycle_number INT NOT NULL DEFAULT 1,
    innings_number INT NOT NULL,
    batting_team_id VARCHAR(36) NOT NULL,
    bowling_team_id VARCHAR(36) NOT NULL,
    total_runs INT NOT NULL DEFAULT 0,
    wickets INT NOT NULL DEFAULT 0,
    legal_balls INT NOT NULL DEFAULT 0,
    extras INT NOT NULL DEFAULT 0,
    target INT,
    is_completed BIT(1) NOT NULL DEFAULT b'0',
    ai_summary TEXT,
    highlights_json TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_innings_match_cycle_num UNIQUE (match_id, cycle_number, innings_number),
    INDEX idx_innings_match_cycle (match_id, cycle_number),
    CONSTRAINT fk_innings_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_innings_batting_team FOREIGN KEY (batting_team_id) REFERENCES teams(id),
    CONSTRAINT fk_innings_bowling_team FOREIGN KEY (bowling_team_id) REFERENCES teams(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE balls (
    id VARCHAR(36) PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    cycle_number INT NOT NULL DEFAULT 1,
    seq INT NOT NULL,
    innings_number INT NOT NULL,
    over_number INT NOT NULL,
    ball_number INT NOT NULL,
    is_legal BIT(1) NOT NULL DEFAULT b'1',
    runs INT NOT NULL,
    batsman_runs INT NOT NULL DEFAULT 0,
    extra_runs INT NOT NULL DEFAULT 0,
    extra_type VARCHAR(20) NOT NULL DEFAULT 'NONE',
    wicket BIT(1) NOT NULL DEFAULT b'0',
    wicket_type VARCHAR(40),
    dismissed_name VARCHAR(120),
    batter_name VARCHAR(120) NOT NULL,
    non_striker_name VARCHAR(120) NOT NULL,
    bowler_name VARCHAR(120) NOT NULL,
    batting_team VARCHAR(120) NOT NULL,
    bowling_team VARCHAR(120) NOT NULL,
    team_runs INT NOT NULL,
    team_wickets INT NOT NULL,
    team_legal_balls INT NOT NULL,
    commentary_text TEXT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_balls_match_seq UNIQUE (match_id, seq),
    INDEX idx_balls_match_seq (match_id, seq),
    INDEX idx_balls_match_cycle_inn_over (match_id, cycle_number, innings_number, over_number),
    CONSTRAINT fk_balls_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE commentaries (
    id VARCHAR(36) PRIMARY KEY,
    ball_id VARCHAR(36) NOT NULL,
    match_id VARCHAR(64) NOT NULL,
    seq INT NOT NULL,
    text TEXT NOT NULL,
    provider VARCHAR(40) NOT NULL DEFAULT 'gemini',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_commentaries_ball_id UNIQUE (ball_id),
    INDEX idx_commentaries_match_seq (match_id, seq),
    CONSTRAINT fk_commentaries_ball FOREIGN KEY (ball_id) REFERENCES balls(id) ON DELETE CASCADE,
    CONSTRAINT fk_commentaries_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE predictions (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    match_id VARCHAR(64) NOT NULL,
    cycle_number INT NOT NULL DEFAULT 1,
    innings_number INT NOT NULL,
    over_number INT NOT NULL,
    bucket VARCHAR(20) NOT NULL,
    scored BIT(1) NOT NULL DEFAULT b'0',
    actual_runs INT,
    points INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_predictions_user_over UNIQUE (user_id, match_id, cycle_number, innings_number, over_number),
    INDEX idx_predictions_match_over (match_id, cycle_number, innings_number, over_number),
    CONSTRAINT fk_predictions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_predictions_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE prediction_scores (
    id VARCHAR(36) PRIMARY KEY,
    prediction_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    match_id VARCHAR(64) NOT NULL,
    cycle_number INT NOT NULL DEFAULT 1,
    innings_number INT NOT NULL,
    over_number INT NOT NULL,
    actual_runs INT NOT NULL,
    actual_bucket VARCHAR(20) NOT NULL,
    points_awarded INT NOT NULL,
    is_exact BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_prediction_scores_pred_id UNIQUE (prediction_id),
    INDEX idx_prediction_scores_match_user (match_id, user_id),
    CONSTRAINT fk_prediction_scores_prediction FOREIGN KEY (prediction_id) REFERENCES predictions(id) ON DELETE CASCADE,
    CONSTRAINT fk_prediction_scores_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_prediction_scores_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE chat_messages (
    id VARCHAR(36) PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    user_name VARCHAR(100) NOT NULL,
    text VARCHAR(400) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_chat_messages_match_created (match_id, created_at),
    CONSTRAINT fk_chat_messages_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_messages_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

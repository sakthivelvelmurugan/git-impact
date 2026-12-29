CREATE TABLE IF NOT EXISTS gi_meta (
    id boolean PRIMARY KEY DEFAULT true,
    repository text NOT NULL,
    revision text NOT NULL,
    imported_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS gi_commits (
    id text PRIMARY KEY,
    committed_at timestamptz NOT NULL,
    subject text NOT NULL,
    position_in_history integer
);
ALTER TABLE gi_commits ADD COLUMN IF NOT EXISTS position_in_history integer;
CREATE TABLE IF NOT EXISTS gi_paths (
    commit_id text NOT NULL REFERENCES gi_commits(id) ON DELETE CASCADE,
    path text NOT NULL,
    PRIMARY KEY(commit_id, path)
);
CREATE TABLE IF NOT EXISTS gi_files (path text PRIMARY KEY);

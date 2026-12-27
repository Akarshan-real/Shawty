CREATE TABLE IF NOT EXISTS email_queue (
  id TEXT PRIMARY KEY,
  email TEXT NOT NULL,
  username TEXT,
  reason TEXT NOT NULL,
  payload_json TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending',
  attempts INTEGER NOT NULL DEFAULT 0,
  last_error TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_email_queue_status_created
  ON email_queue (status, created_at);

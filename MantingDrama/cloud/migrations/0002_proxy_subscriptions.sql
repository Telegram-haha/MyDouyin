CREATE TABLE IF NOT EXISTS proxy_subscriptions (
  device_hash TEXT PRIMARY KEY,
  iv TEXT NOT NULL,
  ciphertext TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_proxy_subscriptions_updated ON proxy_subscriptions(updated_at);

CREATE TABLE IF NOT EXISTS proxy_audit (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  device_hash TEXT NOT NULL,
  action TEXT NOT NULL,
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_proxy_audit_created ON proxy_audit(created_at);

-- Apply to the intended database after backup; do not rerun the bootstrap on an existing database.
CREATE TABLE IF NOT EXISTS launch_subscribers (
    email VARCHAR(254) PRIMARY KEY,
    unsubscribe_token UUID NOT NULL UNIQUE,
    subscribed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    unsubscribed_at TIMESTAMP WITH TIME ZONE
);

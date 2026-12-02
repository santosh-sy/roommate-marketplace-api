-- Apply to the verified target database before deploying roommate messaging.
ALTER TABLE conversations ALTER COLUMN listing_id DROP NOT NULL;
-- Direct conversations are unique regardless of which participant starts them.
CREATE UNIQUE INDEX IF NOT EXISTS uq_direct_conversation_participants
    ON conversations (LEAST(sender_id, receiver_id), GREATEST(sender_id, receiver_id))
    WHERE listing_id IS NULL;

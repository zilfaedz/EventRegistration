ALTER TABLE events
    DROP CONSTRAINT events_status_check,
    ADD CONSTRAINT events_status_check CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED'));

ALTER TABLE registrations
    ADD COLUMN waitlist_joined_at timestamptz,
    ADD COLUMN cancelled_at timestamptz,
    DROP CONSTRAINT registrations_status_check,
    ADD CONSTRAINT registrations_status_check
        CHECK (status IN ('CONFIRMED', 'CHECKED_IN', 'WAITLISTED', 'CANCELLED')),
    ADD CONSTRAINT registrations_waitlist_time_check
        CHECK (status <> 'WAITLISTED' OR waitlist_joined_at IS NOT NULL),
    ADD CONSTRAINT registrations_cancelled_time_check
        CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL));

-- The event lock serializes insertion into each queue. The identity keeps FIFO stable
-- even when timestamps tie or a host clock is adjusted.
CREATE INDEX registrations_waitlist_fifo_idx ON registrations (event_id, id)
    WHERE status = 'WAITLISTED';

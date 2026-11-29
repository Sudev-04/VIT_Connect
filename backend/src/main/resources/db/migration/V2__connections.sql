-- V2: connections between students (like LinkedIn connections).
-- A row starts as PENDING when someone sends a request and becomes ACCEPTED when the other person accepts.
-- Declining, cancelling or removing a connection deletes the row.

CREATE TABLE connections (
    id           BIGSERIAL PRIMARY KEY,
    requester_id BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    addressee_id BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status       VARCHAR(10) NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    responded_at TIMESTAMPTZ,
    CHECK (requester_id <> addressee_id)
);

-- At most one connection per pair of students, whichever direction it was sent in.
-- If both students click "connect" at the same moment, the second insert fails here instead of creating a duplicate.
CREATE UNIQUE INDEX uq_connections_pair
    ON connections (LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id));

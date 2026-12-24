CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Stored lower-cased by the application, so a plain UNIQUE is case-insensitive in practice.
    email         VARCHAR(255) NOT NULL,
    -- BCrypt hashes are 60 chars; extra room allows a future algorithm change.
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE registered_agent (
    id UUID PRIMARY KEY,
    owner_sub VARCHAR(255) NOT NULL,
    symbol VARCHAR(255) NOT NULL,
    encrypted_token TEXT NOT NULL,
    reset_date TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT registered_agent_owner_reset_key UNIQUE (owner_sub, reset_date)
);

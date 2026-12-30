CREATE TABLE game_document (
    kind VARCHAR(20) NOT NULL,
    id VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    PRIMARY KEY (kind, id)
);

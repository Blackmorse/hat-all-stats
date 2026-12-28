CREATE TABLE IF NOT EXISTS hattrick.embeddings
(
    `vector` Array(Float32),
    `text` String
)
    ENGINE = MergeTree
ORDER BY tuple()

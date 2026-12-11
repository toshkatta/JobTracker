-- An encoded Argon2id hash is about 97 characters, close to the old limit of 100 that fit BCrypt's 60
ALTER TABLE users ALTER COLUMN password_hash TYPE VARCHAR(255);

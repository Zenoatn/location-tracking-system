-- Run after database/schema.sql using a local MySQL administrator account.
-- Replace the placeholder below with a strong local password before execution.
CREATE USER 'location_tracking_app'@'127.0.0.1'
    IDENTIFIED BY 'CHANGE_ME_REPLACE_WITH_A_STRONG_LOCAL_PASSWORD';

GRANT SELECT, INSERT, UPDATE, DELETE
    ON location_tracking.*
    TO 'location_tracking_app'@'127.0.0.1';
BEGIN;

INSERT INTO users (last_name, email, password_hash)
VALUES ('Chernozemov', 'test@example.com', 'test_hash');

INSERT INTO tasks (user_id, title, date, start_time, end_time)
VALUES (
    (SELECT id FROM users WHERE email = 'test@example.com'),
    'Study Java',
    '2026-12-03',
    '10:00',
    '12:00'
);

SELECT * FROM users;
SELECT * FROM tasks;

UPDATE tasks
SET done = TRUE,
    updated_at = CURRENT_TIMESTAMP
WHERE user_id = (
    SELECT id FROM users
    WHERE email = 'test@example.com'
);

SELECT id, title, done FROM tasks;

INSERT INTO plans (user_id, title)
VALUES (
    (SELECT id FROM users WHERE email = 'test@example.com'),
    'Study Plan'
);

INSERT INTO plan_tasks (
    plan_id, title, date, start_time, end_time, note, done
)
SELECT
    (SELECT id FROM plans WHERE title = 'Study Plan'
        AND user_id = tasks.user_id),
    title, date, start_time, end_time, note, done
FROM tasks
WHERE user_id = (
    SELECT id FROM users WHERE email = 'test@example.com'
);

SELECT * FROM plans;
SELECT * FROM plan_tasks;

DELETE FROM users
WHERE email = 'test@example.com';

SELECT COUNT(*) FROM users;
SELECT COUNT(*) FROM tasks;
SELECT COUNT(*) FROM plans;
SELECT COUNT(*) FROM plan_tasks;

DO $$
BEGIN
    INSERT INTO users (last_name, email, password_hash)
    VALUES ('Chernozemov', 'duplicate@example.com', 'test_hash');

    BEGIN
        INSERT INTO users (last_name, email, password_hash)
        VALUES ('Kowalski', 'DUPLICATE@example.com', 'test_hash');

        RAISE EXCEPTION 'FAIL: duplicate email accepted';
    EXCEPTION
        WHEN unique_violation THEN
            RAISE NOTICE 'PASS: duplicate email rejected';
    END;

    BEGIN
        INSERT INTO tasks (user_id, title, date)
        VALUES (-1, 'Invalid task', CURRENT_DATE);

        RAISE EXCEPTION 'FAIL: invalid user accepted';
    EXCEPTION
        WHEN foreign_key_violation THEN
            RAISE NOTICE 'PASS: invalid user rejected';
    END;

    BEGIN
        INSERT INTO tasks (
            user_id, title, date, start_time, end_time
        )
        VALUES (
            (SELECT id FROM users WHERE email = 'duplicate@example.com'),
            'Invalid time', CURRENT_DATE, '15:00', '10:00'
        );

        RAISE EXCEPTION 'FAIL: invalid time accepted';
    EXCEPTION
        WHEN check_violation THEN
            RAISE NOTICE 'PASS: invalid time rejected';
    END;

    BEGIN
        INSERT INTO users (email, password_hash)
        VALUES ('missing@example.com', 'test_hash');

        RAISE EXCEPTION 'FAIL: missing last name accepted';
    EXCEPTION
        WHEN not_null_violation THEN
            RAISE NOTICE 'PASS: missing last name rejected';
    END;
END $$;

ROLLBACK;
USE location_tracking;

START TRANSACTION;

-- ============================================
-- CADASTRO DOS VEÍCULOS
-- ============================================

INSERT INTO vehicles (identification, type, description, active)
VALUES
    ('Van 01', 'VAN', 'Van 01 - Transporte Circular Mauá', TRUE),
    ('Van 02', 'VAN', 'Van 02 - Transporte Circular Mauá', TRUE),
    ('Micro-ônibus', 'MICRO_ONIBUS', 'Micro-ônibus - Transporte Circular Mauá', TRUE),
    ('Ônibus', 'ONIBUS', 'Ônibus - Transporte Circular Mauá', TRUE)
ON DUPLICATE KEY UPDATE active = TRUE;


-- ============================================
-- HORÁRIOS DE SEGUNDA A SEXTA
-- ============================================

INSERT INTO schedules (vehicle_id, departure_time, direction, day_type, active)

SELECT v.id, s.departure_time, s.direction, 'WEEKDAY', TRUE
FROM (
    SELECT 'Van 01' AS identification, '06:30:00' AS departure_time, 'CAMPUS' AS direction
    UNION ALL SELECT 'Van 02', '06:45:00', 'CAMPUS'
    UNION ALL SELECT 'Micro-ônibus', '07:00:00', 'CAMPUS'
    UNION ALL SELECT 'Ônibus', '07:15:00', 'CAMPUS'
    UNION ALL SELECT 'Van 01', '07:30:00', 'CAMPUS'
    UNION ALL SELECT 'Van 02', '07:45:00', 'CAMPUS'
    UNION ALL SELECT 'Micro-ônibus', '08:00:00', 'CAMPUS'
    UNION ALL SELECT 'Ônibus', '08:15:00', 'CAMPUS'
    UNION ALL SELECT 'Van 01', '08:30:00', 'CAMPUS'
    UNION ALL SELECT 'Van 02', '08:45:00', 'CAMPUS'
    UNION ALL SELECT 'Micro-ônibus', '09:00:00', 'CAMPUS'
    UNION ALL SELECT 'Ônibus', '09:15:00', 'CAMPUS'
    UNION ALL SELECT 'Van 01', '09:30:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '09:45:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '10:30:00', 'CAMPUS'
    UNION ALL SELECT 'Van 02', '10:45:00', 'CAMPUS'
    UNION ALL SELECT 'Van 01', '11:00:00', 'CENTRO'
    UNION ALL SELECT 'Micro-ônibus', '11:20:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '11:30:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '11:50:00', 'CAMPUS'
    UNION ALL SELECT 'Ônibus', '12:00:00', 'CENTRO'
    UNION ALL SELECT 'Ônibus', '12:10:00', 'CAMPUS'
    UNION ALL SELECT 'Van 02', '12:30:00', 'CAMPUS'
    UNION ALL SELECT 'Micro-ônibus', '12:30:00', 'CENTRO'
    UNION ALL SELECT 'Ônibus', '13:00:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '13:10:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '13:20:00', 'CENTRO'
    UNION ALL SELECT 'Micro-ônibus', '13:30:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '14:00:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '14:30:00', 'CAMPUS'
    UNION ALL SELECT 'Micro-ônibus', '15:10:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '16:00:00', 'CENTRO'
    UNION ALL SELECT 'Micro-ônibus', '16:15:00', 'CAMPUS'
    UNION ALL SELECT 'Ônibus', '16:40:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '16:50:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '17:00:00', 'CENTRO'
    UNION ALL SELECT 'Micro-ônibus', '17:00:00', 'CENTRO'
    UNION ALL SELECT 'Ônibus', '17:10:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '17:20:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '17:45:00', 'CENTRO'
    UNION ALL SELECT 'Micro-ônibus', '18:00:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '18:00:00', 'CAMPUS'
    UNION ALL SELECT 'Van 02', '18:20:00', 'CAMPUS'
    UNION ALL SELECT 'Micro-ônibus', '19:00:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '19:30:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '20:15:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '21:00:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '21:50:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '22:40:00', 'CENTRO'
) AS s
JOIN vehicles v ON v.identification = s.identification

ON DUPLICATE KEY UPDATE active = TRUE;


-- ============================================
-- HORÁRIOS DE SÁBADO
-- ============================================

INSERT INTO schedules (vehicle_id, departure_time, direction, day_type, active)

SELECT v.id, s.departure_time, s.direction, 'SATURDAY', TRUE
FROM (
    SELECT 'Van 01' AS identification, '07:00:00' AS departure_time, 'CAMPUS' AS direction
    UNION ALL SELECT 'Van 02', '08:00:00', 'CAMPUS'
    UNION ALL SELECT 'Van 01', '09:00:00', 'CAMPUS'
    UNION ALL SELECT 'Van 02', '09:30:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '09:40:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '10:30:00', 'CAMPUS'
    UNION ALL SELECT 'Van 01', '10:50:00', 'CAMPUS'
    UNION ALL SELECT 'Van 02', '11:20:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '11:40:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '13:20:00', 'CENTRO'
    UNION ALL SELECT 'Van 01', '14:00:00', 'CENTRO'
    UNION ALL SELECT 'Van 02', '15:00:00', 'CENTRO'
) AS s
JOIN vehicles v ON v.identification = s.identification

ON DUPLICATE KEY UPDATE active = TRUE;


-- ============================================
-- FINALIZAÇÃO
-- ============================================

COMMIT;


-- ============================================
-- CONFERÊNCIA DOS HORÁRIOS
-- ============================================

SELECT
    day_type,
    COUNT(*) AS total_horarios
FROM schedules
WHERE active = TRUE
GROUP BY day_type
ORDER BY day_type;
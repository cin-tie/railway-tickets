-- Типы вагонов
INSERT INTO carriage_type (code, name, seats_count) VALUES
    ('SEAT',      'Сидячий',  64),
    ('PLATZKART', 'Плацкарт', 54),
    ('COUPE',     'Купе',     36),
    ('LUX',       'СВ',       18);

-- Категории пассажиров
INSERT INTO passenger_category (code, name, coefficient, max_age) VALUES
    ('ADULT', 'Взрослый', 1.00, NULL),
    ('CHILD', 'Детский',  0.50, 9);

-- Станции
INSERT INTO station (code, name, city, timezone) VALUES
    ('MIN', 'Минск-Пассажирский',      'Минск',    'Europe/Minsk'),
    ('STB', 'Столбцы',                 'Столбцы',  'Europe/Minsk'),
    ('BAR', 'Барановичи-Центральные',  'Барановичи','Europe/Minsk'),
    ('BRS', 'Брест-Центральный',       'Брест',    'Europe/Minsk'),
    ('OSP', 'Осиповичи I',             'Осиповичи','Europe/Minsk'),
    ('ZHL', 'Жлобин',                  'Жлобин',   'Europe/Minsk'),
    ('GOM', 'Гомель-Пассажирский',     'Гомель',   'Europe/Minsk'),
    ('VIT', 'Витебск-Пассажирский',    'Витебск',  'Europe/Minsk'),
    ('GRD', 'Гродно',                  'Гродно',   'Europe/Minsk'),
    ('MOG', 'Могилёв-1',               'Могилёв',  'Europe/Minsk')
ON CONFLICT (code) DO NOTHING;

-- Поезда (номера условные)
INSERT INTO train (number, name, kind) VALUES
    ('701', 'Скорый Минск — Брест',  'FAST'),
    ('703', 'Скорый Минск — Гомель', 'FAST');

-- Состав: у обоих поездов 8 вагонов
INSERT INTO train_carriage (train_id, carriage_number, carriage_type_id)
SELECT t.id, v.n, ct.id
FROM train t
CROSS JOIN (VALUES (1,'SEAT'),(2,'SEAT'),(3,'PLATZKART'),(4,'PLATZKART'),
                   (5,'COUPE'),(6,'COUPE'),(7,'COUPE'),(8,'LUX')) AS v(n, code)
JOIN carriage_type ct ON ct.code = v.code;

-- Маршруты
INSERT INTO route (code, name, train_id)
SELECT 'MIN-BRS-1', 'Минск — Брест', id FROM train WHERE number = '701';
INSERT INTO route (code, name, train_id)
SELECT 'MIN-GOM-1', 'Минск — Гомель', id FROM train WHERE number = '703';

-- Остановки: Минск — Брест
INSERT INTO route_stop (route_id, stop_order, station_id, arrival_offset_min, departure_offset_min, distance_km)
SELECT r.id, v.ord, s.id, v.arr, v.dep, v.km
FROM route r
CROSS JOIN (VALUES (1,'MIN', NULL::int,   0,   0),
                   (2,'STB',   55,       57,  66),
                   (3,'BAR',  105,      108, 145),
                   (4,'BRS',  230, NULL::int, 345)) AS v(ord, code, arr, dep, km)
JOIN station s ON s.code = v.code
WHERE r.code = 'MIN-BRS-1';

-- Остановки: Минск — Гомель
INSERT INTO route_stop (route_id, stop_order, station_id, arrival_offset_min, departure_offset_min, distance_km)
SELECT r.id, v.ord, s.id, v.arr, v.dep, v.km
FROM route r
CROSS JOIN (VALUES (1,'MIN', NULL::int,   0,   0),
                   (2,'OSP',   85,       87, 135),
                   (3,'ZHL',  150,      152, 215),
                   (4,'GOM',  200, NULL::int, 305)) AS v(ord, code, arr, dep, km)
JOIN station s ON s.code = v.code
WHERE r.code = 'MIN-GOM-1';

-- Тарифы (BYN за км), одинаковые для обоих маршрутов
INSERT INTO fare (route_id, carriage_type_id, price_per_km, valid_from)
SELECT r.id, ct.id, v.rate, DATE '2026-01-01'
FROM route r
CROSS JOIN (VALUES ('SEAT',0.05),('PLATZKART',0.065),('COUPE',0.10),('LUX',0.20)) AS v(code, rate)
JOIN carriage_type ct ON ct.code = v.code;

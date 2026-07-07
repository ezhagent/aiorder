-- =====================================================
-- Online Shopping Mall System - seed data
-- Import AFTER schema.sql.
--
-- Test accounts (BCrypt hashes below really match these passwords):
--   admin / admin123   (ADMIN)
--   user  / user123    (USER)
--   user2 / user123    (USER)
-- =====================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------
-- users
-- ---------------------------------------------------
INSERT INTO user (id, username, password, nickname, phone, role, status) VALUES
(1, 'admin', '$2a$10$o59D/4E0om48Xg5inYMhIuv8C/X1l4./t9QGngkp4HXiGEQVxcVYK', 'Administrator', '13900000000', 'ADMIN', 1),
(2, 'user',  '$2a$10$/0cYeTIoR2mauao1zXML..Dvt7425RAMhi/fGFIuK8Bi.KgEE6SSC', 'Alice',         '13800001111', 'USER',  1),
(3, 'user2', '$2a$10$/0cYeTIoR2mauao1zXML..Dvt7425RAMhi/fGFIuK8Bi.KgEE6SSC', 'Bob',           '13800002222', 'USER',  1);

-- ---------------------------------------------------
-- categories
-- ---------------------------------------------------
INSERT INTO category (id, name, sort, status) VALUES
(1, 'Phones & Accessories', 1, 1),
(2, 'Computers & Office',   2, 1),
(3, 'Home Appliances',      3, 1),
(4, 'Food & Beverage',      4, 1),
(5, 'Books & Stationery',   5, 1);

-- ---------------------------------------------------
-- products
-- ---------------------------------------------------
INSERT INTO product (id, category_id, name, subtitle, description, price, stock, image, sales, status) VALUES
(1,  1, 'Aurora X5 Smartphone',           '6.5" AMOLED flagship, 256GB',        'Flagship smartphone with a 6.5 inch AMOLED display, 256GB storage, 5000mAh battery and a triple camera system.', 5999.00, 50,  '/upload/p1.svg',  120, 1),
(2,  1, 'Aurora X5 Lite',                 'Budget 5G phone, 128GB',             'Affordable 5G smartphone with a 6.1 inch LCD display, 128GB storage and all-day battery life.',                  2999.00, 80,  '/upload/p2.svg',  95,  1),
(3,  1, 'Pulse Wireless Earbuds',         'Active noise cancelling',            'True wireless earbuds with hybrid active noise cancelling, 30h total battery and wireless charging case.',      399.00,  200, '/upload/p3.svg',  341, 1),
(4,  1, 'VoltFast 65W GaN Charger',       'Dual USB-C fast charging',           'Compact 65W GaN wall charger with two USB-C ports and one USB-A port, supports PD 3.0 and QC 4.0.',              129.00,  300, '/upload/p4.svg',  210, 1),
(5,  2, 'SwiftBook Pro 14 Laptop',        'i7 / 16GB / 512GB SSD',              '14 inch productivity laptop with a 2.8K 90Hz screen, Intel i7 CPU, 16GB RAM and 512GB NVMe SSD.',                7499.00, 30,  '/upload/p5.svg',  60,  1),
(6,  2, 'SwiftBook Air 13',               'Light office laptop, 1.1kg',         'Ultra-light 13.3 inch laptop for study and office work. i5 CPU, 16GB RAM, 512GB SSD, 18h battery.',              4999.00, 40,  '/upload/p6.svg',  85,  1),
(7,  2, 'Mech K87 Keyboard',              'Hot-swap mechanical, RGB',           '87-key mechanical keyboard with hot-swappable switches, PBT keycaps and tri-mode connection.',                    349.00,  150, '/upload/p7.svg',  171, 1),
(8,  2, 'Precision M2 Wireless Mouse',    'Ergonomic, silent clicks',           'Ergonomic wireless mouse with 4000 DPI sensor, silent switches and 3-device Bluetooth pairing.',                  159.00,  180, '/upload/p8.svg',  220, 1),
(9,  3, 'BreezeCool Tower Fan',           'Quiet DC motor, remote',             'Bladeless-style tower fan with 12 speeds, quiet DC motor, 12h timer and remote control.',                         499.00,  60,  '/upload/p9.svg',  45,  1),
(10, 3, 'PureAir Purifier P3',            'HEPA H13, 40m2 coverage',            'Air purifier with true HEPA H13 filter, PM2.5 display and sleep mode for rooms up to 40 square meters.',          1299.00, 45,  '/upload/p10.svg', 38,  1),
(11, 3, 'ChefMate Smart Rice Cooker',     '4L, 24h preset',                     '4L smart rice cooker with non-stick inner pot, 8 cooking programs and 24 hour preset timer.',                     329.00,  90,  '/upload/p11.svg', 130, 1),
(12, 3, 'FrostBite Mini Fridge 45L',      'Perfect for dorms',                  '45L compact refrigerator with adjustable thermostat, ideal for dormitories and small offices.',                   899.00,  25,  '/upload/p12.svg', 20,  1),
(13, 4, 'Golden Roast Coffee Beans 1kg',  'Medium roast arabica',               '100% arabica coffee beans, medium roast with notes of chocolate and hazelnut. Roasted within 30 days.',           118.00,  500, '/upload/p13.svg', 412, 1),
(14, 4, 'Alpine Spring Water 24-pack',    'Natural mineral water 550ml',        'Case of 24 bottles of natural alpine spring water, 550ml per bottle.',                                            45.00,   800, '/upload/p14.svg', 650, 1),
(15, 4, 'Sunrise Cereal Mix 900g',        'Whole grain breakfast',              'Crunchy whole grain cereal mix with oats, nuts and dried fruit. No added artificial flavors.',                    39.90,   400, '/upload/p15.svg', 280, 1),
(16, 4, 'Velvet Dark Chocolate Gift Box', '70% cocoa, 24 pieces',               'Gift box of 24 handmade dark chocolate pieces, 70% cocoa, in six flavors.',                                       88.00,   260, '/upload/p16.svg', 190, 1),
(17, 5, 'Introduction to Algorithms 4e',  'The classic CS textbook',            'The fourth edition of the classic algorithms textbook by Cormen, Leiserson, Rivest and Stein.',                   128.00,  120, '/upload/p17.svg', 75,  1),
(18, 5, 'The Pragmatic Programmer',       '20th anniversary edition',           'Your journey to mastery. The 20th anniversary edition of the classic software engineering book.',                 79.00,   150, '/upload/p18.svg', 140, 1),
(19, 5, 'FieldNote A5 Notebook 3-pack',   'Dotted pages, lay-flat',             'Set of three A5 notebooks with 120gsm dotted paper, lay-flat binding and elastic closure.',                       29.90,   600, '/upload/p19.svg', 320, 1),
(20, 5, 'InkFlow Gel Pen 12-pack',        '0.5mm, smooth black ink',            'Twelve smooth-writing 0.5mm gel pens with quick-dry black ink and comfortable grip.',                             19.90,   700, '/upload/p20.svg', 460, 1);

-- ---------------------------------------------------
-- addresses
-- ---------------------------------------------------
INSERT INTO address (id, user_id, receiver, phone, province, city, district, detail_address, is_default) VALUES
(1, 2, 'Alice Wang', '13800001111', 'Guangdong', 'Shenzhen', 'Nanshan District', '88 Keji Road, Building A, Room 1203', 1),
(2, 2, 'Alice Wang', '13800001111', 'Guangdong', 'Guangzhou', 'Tianhe District', '15 Huacheng Avenue, Tower B, Floor 8', 0),
(3, 3, 'Bob Li',     '13800002222', 'Zhejiang',  'Hangzhou', 'Xihu District',   '3 Wenyi West Road, Lane 21, No. 5',    1);

-- ---------------------------------------------------
-- sample orders
-- order 1: COMPLETED order of user "user"  -> reviewable / reviewed
-- order 2: SHIPPED order of user "user2"   -> can demo "confirm receipt"
-- order 3: PENDING_PAYMENT order of "user" -> can demo pay / cancel
-- ---------------------------------------------------
INSERT INTO orders (id, order_no, user_id, total_amount, status, receiver_name, receiver_phone, receiver_address, create_time, pay_time, ship_time, finish_time, cancel_time) VALUES
(1, '20260620100501001', 2, 635.00,  'COMPLETED',       'Alice Wang', '13800001111', 'Guangdong Shenzhen Nanshan District 88 Keji Road, Building A, Room 1203', '2026-06-20 10:05:01', '2026-06-20 10:06:12', '2026-06-21 09:00:00', '2026-06-25 18:30:00', NULL),
(2, '20260701120301002', 3, 349.00,  'SHIPPED',         'Bob Li',     '13800002222', 'Zhejiang Hangzhou Xihu District 3 Wenyi West Road, Lane 21, No. 5',       '2026-07-01 12:03:01', '2026-07-01 12:05:40', '2026-07-02 10:00:00', NULL, NULL),
(3, '20260705090001003', 2, 5999.00, 'PENDING_PAYMENT', 'Alice Wang', '13800001111', 'Guangdong Shenzhen Nanshan District 88 Keji Road, Building A, Room 1203', '2026-07-05 09:00:01', NULL, NULL, NULL, NULL);

INSERT INTO order_item (id, order_id, product_id, product_name, product_image, product_price, quantity, subtotal) VALUES
(1, 1, 3,  'Pulse Wireless Earbuds',        '/upload/p3.svg',  399.00,  1, 399.00),
(2, 1, 13, 'Golden Roast Coffee Beans 1kg', '/upload/p13.svg', 118.00,  2, 236.00),
(3, 2, 7,  'Mech K87 Keyboard',             '/upload/p7.svg',  349.00,  1, 349.00),
(4, 3, 1,  'Aurora X5 Smartphone',          '/upload/p1.svg',  5999.00, 1, 5999.00);

-- ---------------------------------------------------
-- sample reviews (for the COMPLETED order 1)
-- ---------------------------------------------------
INSERT INTO review (id, user_id, product_id, order_id, rating, content, status, create_time) VALUES
(1, 2, 3,  1, 5, 'Great sound quality and the noise cancelling works surprisingly well at this price.', 1, '2026-06-26 09:12:00'),
(2, 2, 13, 1, 4, 'Fresh beans with a nice medium roast. Will buy again.',                               1, '2026-06-26 09:15:00');

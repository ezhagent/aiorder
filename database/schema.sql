-- =====================================================
-- Online Shopping Mall System - database schema
-- Compatible with MySQL 8.x and MariaDB 10.x
--
-- Usage:
--   CREATE DATABASE mall CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
--   USE mall;
--   SOURCE schema.sql;
--   SOURCE data.sql;
-- =====================================================

SET NAMES utf8mb4;

DROP TABLE IF EXISTS review;
DROP TABLE IF EXISTS order_item;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS address;
DROP TABLE IF EXISTS cart;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS category;
DROP TABLE IF EXISTS user;

-- ---------------------------------------------------
-- user
-- ---------------------------------------------------
CREATE TABLE user (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    username    VARCHAR(50)  NOT NULL COMMENT 'login name, unique',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt hash',
    nickname    VARCHAR(50)  DEFAULT NULL,
    phone       VARCHAR(20)  DEFAULT NULL,
    avatar      VARCHAR(255) DEFAULT NULL,
    role        VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 enabled, 0 disabled',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'users';

-- ---------------------------------------------------
-- category
-- ---------------------------------------------------
CREATE TABLE category (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    name        VARCHAR(50) NOT NULL,
    sort        INT         NOT NULL DEFAULT 0 COMMENT 'display order, ascending',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '1 enabled, 0 disabled',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'product categories';

-- ---------------------------------------------------
-- product
-- ---------------------------------------------------
CREATE TABLE product (
    id          BIGINT         NOT NULL AUTO_INCREMENT,
    category_id BIGINT         NOT NULL,
    name        VARCHAR(100)   NOT NULL,
    subtitle    VARCHAR(200)   DEFAULT NULL,
    description TEXT,
    price       DECIMAL(10, 2) NOT NULL,
    stock       INT            NOT NULL DEFAULT 0,
    image       VARCHAR(255)   DEFAULT NULL,
    sales       INT            NOT NULL DEFAULT 0 COMMENT 'accumulated sold quantity',
    status      TINYINT        NOT NULL DEFAULT 1 COMMENT '1 on sale, 0 off shelf',
    create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_category (category_id),
    CONSTRAINT chk_stock CHECK (stock >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'products';

-- ---------------------------------------------------
-- cart
-- ---------------------------------------------------
CREATE TABLE cart (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    user_id     BIGINT   NOT NULL,
    product_id  BIGINT   NOT NULL,
    quantity    INT      NOT NULL DEFAULT 1,
    selected    TINYINT  NOT NULL DEFAULT 1 COMMENT '1 selected for checkout, 0 not',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_product (user_id, product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'shopping cart items';

-- ---------------------------------------------------
-- address
-- ---------------------------------------------------
CREATE TABLE address (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    user_id        BIGINT       NOT NULL,
    receiver       VARCHAR(50)  NOT NULL,
    phone          VARCHAR(20)  NOT NULL,
    province       VARCHAR(50)  NOT NULL,
    city           VARCHAR(50)  NOT NULL,
    district       VARCHAR(50)  NOT NULL,
    detail_address VARCHAR(200) NOT NULL,
    is_default     TINYINT      NOT NULL DEFAULT 0 COMMENT '1 default address, 0 not',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'delivery addresses';

-- ---------------------------------------------------
-- orders  (named "orders" because ORDER is a reserved word)
-- ---------------------------------------------------
CREATE TABLE orders (
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    order_no         VARCHAR(32)    NOT NULL,
    user_id          BIGINT         NOT NULL,
    total_amount     DECIMAL(10, 2) NOT NULL,
    status           VARCHAR(20)    NOT NULL DEFAULT 'PENDING_PAYMENT'
        COMMENT 'PENDING_PAYMENT / PENDING_SHIPMENT / SHIPPED / COMPLETED / CANCELLED',
    receiver_name    VARCHAR(50)    NOT NULL,
    receiver_phone   VARCHAR(20)    NOT NULL,
    receiver_address VARCHAR(300)   NOT NULL,
    create_time      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    pay_time         DATETIME       DEFAULT NULL,
    ship_time        DATETIME       DEFAULT NULL,
    finish_time      DATETIME       DEFAULT NULL,
    cancel_time      DATETIME       DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'orders';

-- ---------------------------------------------------
-- order_item (stores a snapshot of the product at purchase time)
-- ---------------------------------------------------
CREATE TABLE order_item (
    id            BIGINT         NOT NULL AUTO_INCREMENT,
    order_id      BIGINT         NOT NULL,
    product_id    BIGINT         NOT NULL,
    product_name  VARCHAR(100)   NOT NULL COMMENT 'snapshot',
    product_image VARCHAR(255)   DEFAULT NULL COMMENT 'snapshot',
    product_price DECIMAL(10, 2) NOT NULL COMMENT 'snapshot price at purchase time',
    quantity      INT            NOT NULL,
    subtotal      DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_order (order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'order line items';

-- ---------------------------------------------------
-- review
-- ---------------------------------------------------
CREATE TABLE review (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    product_id  BIGINT       NOT NULL,
    order_id    BIGINT       NOT NULL,
    rating      TINYINT      NOT NULL COMMENT '1 - 5',
    content     VARCHAR(500) DEFAULT NULL,
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 visible, 0 hidden',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_product (order_id, product_id),
    KEY idx_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'product reviews';

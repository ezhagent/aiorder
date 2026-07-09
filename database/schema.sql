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

DROP TABLE IF EXISTS user_preference;
DROP TABLE IF EXISTS agent_audit_alert;
DROP TABLE IF EXISTS agent_audit_run;
DROP TABLE IF EXISTS agent_action_log;
DROP TABLE IF EXISTS agent_trace;
DROP TABLE IF EXISTS agent_context_product;
DROP TABLE IF EXISTS agent_message;
DROP TABLE IF EXISTS agent_session;
DROP TABLE IF EXISTS agent_fewshot_example;
DROP TABLE IF EXISTS agent_recovery_skill;
DROP TABLE IF EXISTS agent_model_slot;
DROP TABLE IF EXISTS agent_prompt_template;
DROP TABLE IF EXISTS agent_model_provider;
DROP TABLE IF EXISTS review;
DROP TABLE IF EXISTS product_spec;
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
-- product_spec: structured specification rows per product.
-- Shown as the "Specifications" table on the detail page and used by the
-- AI compare_products tool as real comparison dimensions.
-- ---------------------------------------------------
CREATE TABLE product_spec (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    product_id BIGINT       NOT NULL,
    spec_name  VARCHAR(50)  NOT NULL COMMENT 'e.g. CPU / RAM / Weight',
    spec_value VARCHAR(200) NOT NULL,
    sort       INT          NOT NULL DEFAULT 0 COMMENT 'display order, ascending',
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_spec (product_id, spec_name),
    KEY idx_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'product specifications';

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

-- =====================================================
-- AI Agent module (see docs/agent/*.md)
-- =====================================================

-- ---------------------------------------------------
-- agent_model_provider: OpenAI-compatible API endpoints
-- ---------------------------------------------------
CREATE TABLE agent_model_provider (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    provider_name      VARCHAR(100) NOT NULL,
    base_url           VARCHAR(300) NOT NULL COMMENT 'e.g. https://api.example.com/v1',
    api_key_ciphertext VARCHAR(1000) DEFAULT NULL COMMENT 'AES-GCM encrypted, never plaintext',
    protocol           VARCHAR(30)  NOT NULL DEFAULT 'CHAT_COMPLETIONS',
    timeout_ms         INT          NOT NULL DEFAULT 60000,
    enabled            TINYINT      NOT NULL DEFAULT 1,
    create_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent model providers';

-- ---------------------------------------------------
-- agent_prompt_template: system prompts per model slot
-- ---------------------------------------------------
CREATE TABLE agent_prompt_template (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    name               VARCHAR(100) NOT NULL,
    slot               VARCHAR(30) NOT NULL COMMENT 'ORCHESTRATOR / SAFETY_GUARDIAN / RECOVERY_MANAGER',
    language           VARCHAR(10) NOT NULL DEFAULT 'en',
    system_prompt      TEXT        NOT NULL,
    output_schema_json TEXT,
    version            INT         NOT NULL DEFAULT 1,
    enabled            TINYINT     NOT NULL DEFAULT 1,
    create_time        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_slot (slot)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent prompt templates';

-- ---------------------------------------------------
-- agent_model_slot: the three logical roles
-- (few-shot examples attach to the prompt template, so no fewshot_set_id)
-- ---------------------------------------------------
CREATE TABLE agent_model_slot (
    id                         BIGINT        NOT NULL AUTO_INCREMENT,
    slot                       VARCHAR(30)   NOT NULL COMMENT 'ORCHESTRATOR / SAFETY_GUARDIAN / RECOVERY_MANAGER',
    provider_id                BIGINT        DEFAULT NULL,
    model_name                 VARCHAR(100)  DEFAULT NULL,
    prompt_template_id         BIGINT        DEFAULT NULL,
    temperature                DECIMAL(3, 2) NOT NULL DEFAULT 0.20,
    max_tokens                 INT           NOT NULL DEFAULT 2000,
    supports_tools             TINYINT       NOT NULL DEFAULT 1,
    supports_structured_output TINYINT       NOT NULL DEFAULT 1,
    enabled                    TINYINT       NOT NULL DEFAULT 0,
    create_time                DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time                DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_slot (slot)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent model slots';

-- ---------------------------------------------------
-- agent_fewshot_example
-- ---------------------------------------------------
CREATE TABLE agent_fewshot_example (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    prompt_template_id       BIGINT       NOT NULL,
    scenario                 VARCHAR(200) NOT NULL,
    user_input               TEXT         NOT NULL,
    context_json             TEXT,
    expected_tool_calls_json TEXT,
    expected_output_json     TEXT,
    tags                     VARCHAR(300) DEFAULT NULL COMMENT 'comma-separated, drives selection',
    priority                 INT          NOT NULL DEFAULT 0,
    enabled                  TINYINT      NOT NULL DEFAULT 1,
    create_time              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_template (prompt_template_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent few-shot examples';

-- ---------------------------------------------------
-- agent_recovery_skill: deterministic recovery catalog
-- ---------------------------------------------------
CREATE TABLE agent_recovery_skill (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    skill_name         VARCHAR(100) NOT NULL,
    trigger_error_type VARCHAR(50)  NOT NULL,
    description        VARCHAR(500) DEFAULT NULL,
    config_json        TEXT,
    priority           INT          NOT NULL DEFAULT 0,
    enabled            TINYINT      NOT NULL DEFAULT 1,
    create_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill (skill_name),
    KEY idx_error_type (trigger_error_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent recovery skills';

-- ---------------------------------------------------
-- agent_session: one shopping conversation
-- ---------------------------------------------------
CREATE TABLE agent_session (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    user_id           BIGINT       NOT NULL,
    title             VARCHAR(200) DEFAULT NULL,
    response_language VARCHAR(10)  DEFAULT NULL,
    summary           TEXT,
    state_json        TEXT COMMENT 'context pack, see conversation-context-design.md',
    create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent sessions';

-- ---------------------------------------------------
-- agent_message
-- ---------------------------------------------------
CREATE TABLE agent_message (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    session_id  BIGINT      NOT NULL,
    role        VARCHAR(20) NOT NULL COMMENT 'user / assistant / system',
    content     TEXT        NOT NULL,
    ui_json     TEXT COMMENT 'assistant UI plan (component list with product ids)',
    language    VARCHAR(10) DEFAULT NULL,
    model_slot  VARCHAR(30) DEFAULT NULL,
    model_name  VARCHAR(100) DEFAULT NULL,
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_session (session_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent conversation messages';

-- ---------------------------------------------------
-- agent_context_product: products added to the conversation
-- ---------------------------------------------------
CREATE TABLE agent_context_product (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    session_id  BIGINT      NOT NULL,
    product_id  BIGINT      NOT NULL,
    source_page VARCHAR(30) DEFAULT NULL COMMENT 'PRODUCT_DETAIL / PRODUCT_CARD / CART / ORDER / FAVORITES',
    pinned      TINYINT     NOT NULL DEFAULT 0,
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_product (session_id, product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent context products';

-- ---------------------------------------------------
-- agent_trace: one row per runtime step, for the admin trace page
-- ---------------------------------------------------
CREATE TABLE agent_trace (
    id                    BIGINT      NOT NULL AUTO_INCREMENT,
    session_id            BIGINT      NOT NULL,
    run_id                VARCHAR(40) NOT NULL,
    step_index            INT         NOT NULL,
    model_slot            VARCHAR(30) DEFAULT NULL,
    model_name            VARCHAR(100) DEFAULT NULL,
    tool_name             VARCHAR(100) DEFAULT NULL,
    arguments_json        TEXT,
    safety_decision       VARCHAR(30) DEFAULT NULL,
    execution_result_json TEXT,
    error_type            VARCHAR(50) DEFAULT NULL,
    recovery_skill        VARCHAR(100) DEFAULT NULL,
    retry_count           INT         NOT NULL DEFAULT 0,
    fallback_used         TINYINT     NOT NULL DEFAULT 0,
    latency_ms            INT         DEFAULT NULL,
    success               TINYINT     NOT NULL DEFAULT 1,
    create_time           DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_run (run_id),
    KEY idx_session (session_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent execution traces';

-- ---------------------------------------------------
-- agent_action_log: durable record of every executed (or denied) confirm
-- of an agent-prepared action. Written outside the model loop, at the moment
-- the user clicks confirm. The audit agent verifies these rows against the
-- business tables. See docs/agent/audit-recovery-design.md.
-- ---------------------------------------------------
CREATE TABLE agent_action_log (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    user_id      BIGINT       NOT NULL,
    session_id   BIGINT       DEFAULT NULL,
    token_prefix VARCHAR(12)  DEFAULT NULL COMMENT 'first chars of the confirm token, for trace correlation',
    action       VARCHAR(40)  NOT NULL COMMENT 'ADD_TO_CART / CREATE_ORDER / REPAIR_*',
    payload_json TEXT COMMENT 'the confirmed payload (after user selection)',
    result_json  TEXT COMMENT 'business result: order id/no, cart product ids…',
    safety_decision VARCHAR(30) DEFAULT NULL COMMENT 'confirm-time safety re-check outcome',
    status       VARCHAR(20)  NOT NULL COMMENT 'EXECUTED / DENIED / FAILED',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id),
    KEY idx_session (session_id),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent confirmed-action log';

-- ---------------------------------------------------
-- agent_audit_run: one row per audit sweep (scheduled or manual).
-- The admin Audit & Recovery page lists these to show the agent is
-- checking regularly.
-- ---------------------------------------------------
CREATE TABLE agent_audit_run (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    triggered_by  VARCHAR(20) NOT NULL DEFAULT 'SCHEDULE' COMMENT 'SCHEDULE / MANUAL',
    checks_run    INT         NOT NULL DEFAULT 0,
    entities_checked INT      NOT NULL DEFAULT 0,
    findings      INT         NOT NULL DEFAULT 0 COMMENT 'new alerts opened by this run',
    detail_json   TEXT COMMENT 'per-check counts',
    started_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at   DATETIME    DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent audit sweeps';

-- ---------------------------------------------------
-- agent_audit_alert: a discrepancy found by the audit agent. OPEN alerts
-- carry a machine-readable proposed fix; repairs execute only after an
-- admin confirmation AND a safety-gate review, then the alert closes.
-- ---------------------------------------------------
CREATE TABLE agent_audit_alert (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    audit_run_id      BIGINT       DEFAULT NULL,
    check_name        VARCHAR(60)  NOT NULL COMMENT 'e.g. order_total_mismatch',
    severity          VARCHAR(10)  NOT NULL DEFAULT 'MEDIUM' COMMENT 'LOW / MEDIUM / HIGH',
    entity_type       VARCHAR(30)  NOT NULL COMMENT 'ORDER / ORDER_ITEM / CART / PRODUCT / ACTION_LOG',
    entity_id         BIGINT       NOT NULL,
    expected_json     TEXT COMMENT 'what the DB should contain',
    actual_json       TEXT COMMENT 'what the DB actually contains',
    proposed_fix_json TEXT COMMENT 'machine-readable repair plan',
    status            VARCHAR(20)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN / REPAIRED / DISMISSED / STALE',
    safety_decision   VARCHAR(30)  DEFAULT NULL COMMENT 'safety review outcome of the repair',
    resolved_by       BIGINT       DEFAULT NULL COMMENT 'admin user id',
    resolution_json   TEXT COMMENT 'what the repair actually changed',
    create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolve_time      DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_status (status),
    KEY idx_entity (entity_type, entity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'agent audit alerts';

-- ---------------------------------------------------
-- user_preference: long-term preference memory (projection wired in P2)
-- ---------------------------------------------------
CREATE TABLE user_preference (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    user_id         BIGINT        NOT NULL,
    preference_type VARCHAR(20)   NOT NULL COMMENT 'PREFERS / AVOIDS',
    target_type     VARCHAR(30)   NOT NULL COMMENT 'ATTRIBUTE / CATEGORY / BRAND / PRICE_BAND',
    target_key      VARCHAR(100)  NOT NULL,
    weight          DECIMAL(4, 3) NOT NULL DEFAULT 0.100,
    confidence      DECIMAL(4, 3) NOT NULL DEFAULT 0.100,
    source          VARCHAR(20)   NOT NULL DEFAULT 'IMPLICIT' COMMENT 'EXPLICIT / IMPLICIT',
    context_json    TEXT,
    last_seen_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decay_rate      DECIMAL(5, 4) NOT NULL DEFAULT 0.0200,
    create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_pref (user_id, preference_type, target_type, target_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'long-term user preferences';

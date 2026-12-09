-- Task #105: Corporate Login and Custom Pricing
-- REVIEW ONLY: Do not execute without team approval.
-- Target: MySQL 8
--
-- Prerequisites:
-- 1. Confirm a database backup exists.
-- 2. Confirm users and products tables exist.
-- 3. Inspect existing corporate tables and constraints.
-- 4. Confirm existing user role values and enum definition.
-- 5. Test against a copy of the target database.
-- 6. Coordinate migration before application deployment.
--
-- Assumes corporate tables and corporate_account_id
-- do not already exist in the target schema.
-- Not intended for repeated execution.
-- Does not migrate legacy corporate_users records.
-- MySQL DDL may implicitly commit.

-- Step 1: Corporate accounts

CREATE TABLE corporate_accounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    is_active BIT(1) NOT NULL,
    number_of_orders_placed INT NOT NULL,
    purchases DECIMAL(15,2) DEFAULT NULL,
    date_of_joined DATETIME(6) DEFAULT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;

-- Step 2: Company-specific product pricing

CREATE TABLE corporate_prices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    corporate_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    price_in_cents BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    effective_from DATETIME(6) NOT NULL,
    effective_to DATETIME(6) DEFAULT NULL,
    updated_by VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_corporate_price_period
        UNIQUE (corporate_id, product_id, effective_from),
    CONSTRAINT fk_corporate_price_product
        FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;

-- Step 3: Corporate user association

ALTER TABLE users
    ADD COLUMN corporate_account_id BIGINT NULL;

-- Step 4: Corporate user role
-- Confirm target enum definition before execution.

ALTER TABLE users
    MODIFY COLUMN role
    ENUM('ADMIN', 'CORPORATE', 'SUPER_ADMIN', 'USER')
    NOT NULL;

-- Step 5: User-to-company relationship

ALTER TABLE users
    ADD CONSTRAINT fk_users_corporate_account
    FOREIGN KEY (corporate_account_id)
    REFERENCES corporate_accounts(id);

-- Post-migration verification

SHOW CREATE TABLE corporate_accounts;
SHOW CREATE TABLE corporate_prices;
SHOW CREATE TABLE users;

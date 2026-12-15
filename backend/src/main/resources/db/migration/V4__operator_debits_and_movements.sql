-- Idempotence register of the operator: one row per transaction id, whatever the outcome.
-- A refused debit is remembered too, so replaying it never re-evaluates the balance.
CREATE TABLE operator_debits (
    transaction_id VARCHAR(64) PRIMARY KEY,
    phone_number   VARCHAR(20) NOT NULL,
    amount         BIGINT      NOT NULL CHECK (amount > 0),
    -- PENDING only lives inside the transaction that claims the id; it is never committed as such.
    status         VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'DEBITED', 'INSUFFICIENT_FUNDS')),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Ledger: only real money movements (a refused debit moves nothing, so it is not here).
-- It references the transaction id, not a payment: the operator knows nothing about payments.
CREATE TABLE account_movements (
    id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id     UUID        NOT NULL REFERENCES operator_accounts (id),
    transaction_id VARCHAR(64) NOT NULL,
    type           VARCHAR(10) NOT NULL CHECK (type IN ('DEBIT', 'CREDIT')),
    amount         BIGINT      NOT NULL CHECK (amount > 0),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- A transaction moves money at most once in each direction.
    UNIQUE (transaction_id, type)
);

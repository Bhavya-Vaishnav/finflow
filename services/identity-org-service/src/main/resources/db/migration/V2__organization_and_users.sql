-- Identity and Organization tables (FR-ORG-001 to 007, FR-IDENTITY-001 to 015).
-- Foreign keys include organization_id: referential checks ignore row-level security,
-- so a plain id reference could point into another tenant.
-- No idempotency table: FR-PLATFORM-002 applies to financial commands, which live elsewhere.

CREATE TABLE organization (
    id                      uuid PRIMARY KEY,
    legal_name              varchar(150) NOT NULL CHECK (char_length(legal_name) >= 2),
    trade_name              varchar(150),
    pan                     varchar(10) CHECK (pan ~ '^[A-Z]{5}[0-9]{4}[A-Z]$'),
    gstin                   varchar(15) CHECK (gstin ~ '^[0-9A-Z]{15}$'),
    address                 varchar(500) NOT NULL,
    state_code              varchar(2) NOT NULL CHECK (char_length(state_code) = 2),
    fiscal_year_start_month smallint NOT NULL DEFAULT 4 CHECK (fiscal_year_start_month BETWEEN 1 AND 12),
    base_currency           varchar(3) NOT NULL DEFAULT 'INR' CHECK (base_currency = 'INR'),
    time_zone               varchar(50) NOT NULL DEFAULT 'Asia/Kolkata',
    locale                  varchar(10) NOT NULL DEFAULT 'en-IN',
    default_branch_id       uuid,
    version                 bigint NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    created_by              uuid,
    updated_at              timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE branch (
    id              uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES organization (id),
    code            varchar(10) NOT NULL CHECK (code ~ '^[A-Z0-9]{2,10}$'),
    name            varchar(150) NOT NULL,
    address         varchar(500) NOT NULL,
    gstin           varchar(15) CHECK (gstin ~ '^[0-9A-Z]{15}$'),
    status          varchar(8) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    head_office     boolean NOT NULL DEFAULT false,
    version         bigint NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    created_by      uuid,
    updated_at      timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, id),
    UNIQUE (organization_id, code),
    CHECK (NOT head_office OR status = 'ACTIVE')
);
CREATE UNIQUE INDEX branch_one_head_office ON branch (organization_id) WHERE head_office;

ALTER TABLE organization
    ADD FOREIGN KEY (id, default_branch_id) REFERENCES branch (organization_id, id);

CREATE TABLE app_user (
    id                  uuid PRIMARY KEY,
    organization_id     uuid NOT NULL REFERENCES organization (id),
    email               varchar(254) NOT NULL,
    full_name           varchar(150) NOT NULL,
    password_hash       varchar(100),
    status              varchar(12) NOT NULL
                        CHECK (status IN ('INVITED', 'UNVERIFIED', 'ACTIVE', 'DEACTIVATED')),
    failed_sign_ins     integer NOT NULL DEFAULT 0 CHECK (failed_sign_ins >= 0),
    first_failed_at     timestamptz,
    locked_until        timestamptz,
    branch_id           uuid,
    version             bigint NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    created_by          uuid,
    updated_at          timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, id),
    FOREIGN KEY (organization_id, branch_id) REFERENCES branch (organization_id, id),
    CHECK (status <> 'ACTIVE' OR password_hash IS NOT NULL)
);
-- Unique across the platform, ignoring case (FR-IDENTITY-001).
CREATE UNIQUE INDEX app_user_email ON app_user (lower(email));

CREATE TABLE user_role (
    organization_id uuid NOT NULL,
    user_id         uuid NOT NULL,
    role            varchar(20) NOT NULL
                    CHECK (role IN ('ORG_OWNER', 'ORG_ADMIN', 'ACCOUNTANT', 'BILLING_CLERK', 'AUDITOR')),
    created_at      timestamptz NOT NULL DEFAULT now(),
    created_by      uuid,
    PRIMARY KEY (user_id, role),
    FOREIGN KEY (organization_id, user_id) REFERENCES app_user (organization_id, id)
);

CREATE TABLE employee (
    id              uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES organization (id),
    employee_code   varchar(30) NOT NULL,
    name            varchar(150) NOT NULL,
    work_email      varchar(254) NOT NULL,
    designation     varchar(100),
    branch_id       uuid NOT NULL,
    user_id         uuid UNIQUE,
    status          varchar(8) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    version         bigint NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    created_by      uuid,
    updated_at      timestamptz NOT NULL DEFAULT now(),
    UNIQUE (organization_id, employee_code),
    FOREIGN KEY (organization_id, branch_id) REFERENCES branch (organization_id, id),
    FOREIGN KEY (organization_id, user_id) REFERENCES app_user (organization_id, id)
);

CREATE TABLE refresh_token (
    id                uuid PRIMARY KEY,
    organization_id   uuid NOT NULL,
    user_id           uuid NOT NULL,
    family_id         uuid NOT NULL,
    token_hash        bytea NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    expires_at        timestamptz NOT NULL,
    family_expires_at timestamptz NOT NULL,
    rotated_at        timestamptz,
    revoked_at        timestamptz,
    version           bigint NOT NULL DEFAULT 0,
    created_at        timestamptz NOT NULL DEFAULT now(),
    created_by        uuid,
    updated_at        timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (organization_id, user_id) REFERENCES app_user (organization_id, id)
);
CREATE INDEX refresh_token_user ON refresh_token (user_id);
CREATE INDEX refresh_token_family ON refresh_token (family_id);

CREATE TABLE one_time_token (
    id              uuid PRIMARY KEY,
    organization_id uuid NOT NULL,
    user_id         uuid NOT NULL,
    purpose         varchar(20) NOT NULL
                    CHECK (purpose IN ('INVITATION', 'EMAIL_VERIFICATION', 'PASSWORD_RESET')),
    token_hash      bytea NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    expires_at      timestamptz NOT NULL,
    used_at         timestamptz,
    version         bigint NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    created_by      uuid,
    updated_at      timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (organization_id, user_id) REFERENCES app_user (organization_id, id)
);

ALTER TABLE organization ENABLE ROW LEVEL SECURITY;
ALTER TABLE branch ENABLE ROW LEVEL SECURITY;
ALTER TABLE app_user ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_role ENABLE ROW LEVEL SECURITY;
ALTER TABLE employee ENABLE ROW LEVEL SECURITY;
ALTER TABLE refresh_token ENABLE ROW LEVEL SECURITY;
ALTER TABLE one_time_token ENABLE ROW LEVEL SECURITY;

-- USING also applies to new rows when a policy has no WITH CHECK clause.
CREATE POLICY tenant ON organization USING (id = current_org());
CREATE POLICY tenant ON branch USING (organization_id = current_org());
CREATE POLICY tenant ON app_user USING (organization_id = current_org());
CREATE POLICY tenant ON user_role USING (organization_id = current_org());
CREATE POLICY tenant ON employee USING (organization_id = current_org());
CREATE POLICY tenant ON refresh_token USING (organization_id = current_org());
CREATE POLICY tenant ON one_time_token USING (organization_id = current_org());

-- Users and branches are deactivated, never deleted; only role assignments are removed.
GRANT SELECT, INSERT, UPDATE
    ON organization, branch, app_user, employee, refresh_token, one_time_token TO identity_app;
GRANT SELECT, INSERT, DELETE ON user_role TO identity_app;

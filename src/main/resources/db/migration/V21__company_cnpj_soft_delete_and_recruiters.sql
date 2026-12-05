ALTER TABLE companies ADD COLUMN cnpj VARCHAR(14);
CREATE UNIQUE INDEX ux_companies_cnpj ON companies (cnpj);
ALTER TABLE companies ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE companies ADD COLUMN deleted_at TIMESTAMP;

CREATE TABLE company_recruiters (
    company_id UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    user_id    UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (company_id, user_id)
);

CREATE UNIQUE INDEX ux_company_recruiters_user_id ON company_recruiters (user_id);

-- Organization contact fields for profile management (FR-ORG-003).
ALTER TABLE organization
    ADD COLUMN contact_email varchar(254),
    ADD COLUMN contact_phone varchar(30);

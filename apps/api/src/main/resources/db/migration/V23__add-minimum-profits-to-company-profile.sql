ALTER TABLE company_profile
    ADD COLUMN staffing_minimum_profit NUMERIC(5, 4),
    ADD COLUMN software_minimum_profit NUMERIC(5, 4);

UPDATE company_profile
SET staffing_minimum_profit = 0.07,
    software_minimum_profit = 0.15;

ALTER TABLE company_profile
    ALTER COLUMN staffing_minimum_profit SET NOT NULL,
    ALTER COLUMN software_minimum_profit SET NOT NULL;

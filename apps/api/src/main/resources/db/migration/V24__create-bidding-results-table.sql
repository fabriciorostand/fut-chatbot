ALTER TABLE biddings
    ADD COLUMN pncp_number VARCHAR(40);

CREATE TABLE bidding_results (
    id UUID PRIMARY KEY,
    bidding_id UUID NOT NULL REFERENCES biddings(id) ON DELETE CASCADE,
    item_number INTEGER NOT NULL,
    item_description TEXT NOT NULL,
    winner_name VARCHAR(255) NOT NULL,
    winner_document VARCHAR(30) NOT NULL,
    quantity NUMERIC(19, 4) NOT NULL,
    unit_price NUMERIC(19, 4) NOT NULL,
    total_price NUMERIC(19, 4) NOT NULL,
    result_date DATE NOT NULL
);

CREATE INDEX idx_bidding_results_bidding_id ON bidding_results (bidding_id);

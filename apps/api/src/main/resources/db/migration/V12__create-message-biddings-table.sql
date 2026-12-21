CREATE TABLE message_biddings (
    message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    bidding_id UUID NOT NULL REFERENCES biddings(id),
    PRIMARY KEY (message_id, bidding_id)
);

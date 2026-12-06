ALTER TABLE public.bet_tickets DROP CONSTRAINT IF EXISTS bet_tickets_state_check;
ALTER TABLE public.bet_tickets
    ADD CONSTRAINT bet_tickets_state_check
    CHECK (state IN ('PENDING', 'REDEEMED', 'LOST'));

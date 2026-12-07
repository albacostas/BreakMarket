-- Tabla de pedidos automáticos (entidad BetOrder)
CREATE TABLE public.bet_order (
    uuid uuid NOT NULL,
    user_uuid uuid NOT NULL,
    bet_uuid uuid NOT NULL,
    option_uuid uuid NOT NULL,
    bet_ticket_uuid uuid,
    target_rate numeric(38,2) NOT NULL,
    quantity integer NOT NULL,
    order_type character varying(255) NOT NULL,
    status smallint NOT NULL,
    created_date timestamp(6) with time zone NOT NULL,
    resolved_date timestamp(6) with time zone,
    error_message character varying(255),
    CONSTRAINT bet_order_pkey PRIMARY KEY (uuid),
    CONSTRAINT bet_order_order_type_check CHECK (order_type IN ('BUY_LOWER', 'BUY_HIGHER')),
    CONSTRAINT bet_order_status_check CHECK (status BETWEEN 0 AND 2)
);

ALTER TABLE public.bet_order
    ADD CONSTRAINT fk2lb29o215u55hm15n3xs697nu FOREIGN KEY (bet_uuid) REFERENCES public.bets(uuid);
ALTER TABLE public.bet_order
    ADD CONSTRAINT fk8rcmm77g0ergvlcslk9sslmib FOREIGN KEY (option_uuid) REFERENCES public.bet_options(uuid);
ALTER TABLE public.bet_order
    ADD CONSTRAINT fkn0fw8rh3ouxskbp60j6wn8ga1 FOREIGN KEY (bet_ticket_uuid) REFERENCES public.bet_tickets(uuid);
ALTER TABLE public.bet_order
    ADD CONSTRAINT fkvwj7soy1wadjimcqcwnir18k FOREIGN KEY (user_uuid) REFERENCES public.users(uuid);

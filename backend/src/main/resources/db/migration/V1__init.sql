--
-- PostgreSQL database dump
--


-- Dumped from database version 19.0 (Debian 19.0-1.pgdg13+1)
-- Dumped by pg_dump version 19.0 (Debian 19.0-1.pgdg13+1)




--
-- Name: bet_options; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bet_options (
    uuid uuid NOT NULL,
    current_rate numeric(8,4) NOT NULL,
    description character varying(255) NOT NULL,
    total_pool integer NOT NULL,
    bet_uuid uuid NOT NULL
);


--
-- Name: bet_tickets; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bet_tickets (
    uuid uuid NOT NULL,
    created_date timestamp(6) with time zone NOT NULL,
    quantity integer NOT NULL,
    rate real NOT NULL,
    resolved_date timestamp(6) with time zone,
    state character varying(255) NOT NULL,
    bet_uuid uuid NOT NULL,
    option_uuid uuid NOT NULL,
    user_uuid uuid NOT NULL,
    CONSTRAINT bet_tickets_state_check CHECK (((state)::text = ANY ((ARRAY['PENDING'::character varying, 'REDEEMED'::character varying])::text[])))
);


--
-- Name: bets; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bets (
    uuid uuid NOT NULL,
    description character varying(255) NOT NULL,
    end_date timestamp(6) with time zone,
    start_date timestamp(6) with time zone NOT NULL,
    state character varying(255) NOT NULL,
    type character varying(255) NOT NULL,
    couple_uuid uuid NOT NULL,
    user_uuid uuid NOT NULL,
    CONSTRAINT bets_state_check CHECK (((state)::text = ANY ((ARRAY['ACTIVE'::character varying, 'CLOSED'::character varying])::text[]))),
    CONSTRAINT bets_type_check CHECK (((type)::text = ANY ((ARRAY['DATE'::character varying, 'PERSON'::character varying, 'YES_NO'::character varying])::text[])))
);


--
-- Name: couples; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.couples (
    uuid uuid NOT NULL,
    end_date timestamp(6) with time zone,
    start_date timestamp(6) with time zone,
    status character varying(255) NOT NULL,
    persona_uuid uuid NOT NULL,
    personb_uuid uuid NOT NULL,
    CONSTRAINT couples_status_check CHECK (((status)::text = ANY ((ARRAY['BREAK_UP'::character varying, 'RELATIONSHIP'::character varying, 'HOOKING_UP'::character varying, 'AFFAIR'::character varying, 'OPEN_RELATIONSHIP'::character varying])::text[])))
);


--
-- Name: evidences; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evidences (
    uuid uuid NOT NULL,
    comment character varying(255) NOT NULL,
    reviewed_date timestamp(6) with time zone,
    state character varying(255) NOT NULL,
    submitted_date timestamp(6) with time zone NOT NULL,
    author_id uuid NOT NULL,
    bet_uuid uuid NOT NULL,
    reviewer_id uuid,
    CONSTRAINT evidences_state_check CHECK (((state)::text = ANY ((ARRAY['PENDING'::character varying, 'VALIDATED'::character varying, 'NOT_ACCEPTED'::character varying])::text[])))
);


--
-- Name: person; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.person (
    uuid uuid NOT NULL,
    full_name character varying(255) NOT NULL
);


--
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    uuid uuid NOT NULL,
    coins numeric(12,2) NOT NULL,
    email character varying(255) NOT NULL,
    full_name character varying(255) NOT NULL,
    role character varying(255) NOT NULL,
    username character varying(255) NOT NULL,
    password character varying(255),
    CONSTRAINT users_role_check CHECK (((role)::text = ANY ((ARRAY['ADMIN'::character varying, 'USER'::character varying])::text[])))
);


--
-- Name: bet_options bet_options_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bet_options
    ADD CONSTRAINT bet_options_pkey PRIMARY KEY (uuid);


--
-- Name: bet_tickets bet_tickets_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bet_tickets
    ADD CONSTRAINT bet_tickets_pkey PRIMARY KEY (uuid);


--
-- Name: bets bets_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bets
    ADD CONSTRAINT bets_pkey PRIMARY KEY (uuid);


--
-- Name: couples couples_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.couples
    ADD CONSTRAINT couples_pkey PRIMARY KEY (uuid);


--
-- Name: evidences evidences_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evidences
    ADD CONSTRAINT evidences_pkey PRIMARY KEY (uuid);


--
-- Name: person person_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.person
    ADD CONSTRAINT person_pkey PRIMARY KEY (uuid);


--
-- Name: person uk48v9lmgy7c2j2wsawwbapaceb; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.person
    ADD CONSTRAINT uk48v9lmgy7c2j2wsawwbapaceb UNIQUE (full_name);


--
-- Name: users uk6dotkott2kjsp8vw4d0m25fb7; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT uk6dotkott2kjsp8vw4d0m25fb7 UNIQUE (email);


--
-- Name: users ukr43af9ap4edm43mmtq01oddj6; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT ukr43af9ap4edm43mmtq01oddj6 UNIQUE (username);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (uuid);


--
-- Name: evidences fk4xmr2wd5y9lrpra0aa6blj1aa; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evidences
    ADD CONSTRAINT fk4xmr2wd5y9lrpra0aa6blj1aa FOREIGN KEY (reviewer_id) REFERENCES public.users(uuid);


--
-- Name: bet_tickets fk8r8fw999u0mqsam86olcd8sl8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bet_tickets
    ADD CONSTRAINT fk8r8fw999u0mqsam86olcd8sl8 FOREIGN KEY (bet_uuid) REFERENCES public.bets(uuid);


--
-- Name: couples fkb87sh6skixqudnccxa8urften; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.couples
    ADD CONSTRAINT fkb87sh6skixqudnccxa8urften FOREIGN KEY (personb_uuid) REFERENCES public.person(uuid);


--
-- Name: evidences fkdf1e3b44krlokl3mt0hy0yc28; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evidences
    ADD CONSTRAINT fkdf1e3b44krlokl3mt0hy0yc28 FOREIGN KEY (author_id) REFERENCES public.users(uuid);


--
-- Name: bets fkegsmfn0sb2sba8rx97sw7gte0; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bets
    ADD CONSTRAINT fkegsmfn0sb2sba8rx97sw7gte0 FOREIGN KEY (couple_uuid) REFERENCES public.couples(uuid);


--
-- Name: couples fkepkbg40pjn9doin21sr8ftn6p; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.couples
    ADD CONSTRAINT fkepkbg40pjn9doin21sr8ftn6p FOREIGN KEY (persona_uuid) REFERENCES public.person(uuid);


--
-- Name: bet_options fkow36n5g52d1am45rhf2uld34e; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bet_options
    ADD CONSTRAINT fkow36n5g52d1am45rhf2uld34e FOREIGN KEY (bet_uuid) REFERENCES public.bets(uuid);


--
-- Name: evidences fkqcs9bp0fwtdtqakwq2lo0wgkj; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evidences
    ADD CONSTRAINT fkqcs9bp0fwtdtqakwq2lo0wgkj FOREIGN KEY (bet_uuid) REFERENCES public.bets(uuid);


--
-- Name: bet_tickets fkqu3anlstexd325vncb3jfav9r; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bet_tickets
    ADD CONSTRAINT fkqu3anlstexd325vncb3jfav9r FOREIGN KEY (option_uuid) REFERENCES public.bet_options(uuid);


--
-- Name: bet_tickets fkrdw5tb2mf6jhvfidmo4rtoh70; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bet_tickets
    ADD CONSTRAINT fkrdw5tb2mf6jhvfidmo4rtoh70 FOREIGN KEY (user_uuid) REFERENCES public.users(uuid);


--
-- Name: bets fkt2w3iwvqp7ttn9nw4ubskfffm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bets
    ADD CONSTRAINT fkt2w3iwvqp7ttn9nw4ubskfffm FOREIGN KEY (user_uuid) REFERENCES public.users(uuid);


--
-- PostgreSQL database dump complete
--



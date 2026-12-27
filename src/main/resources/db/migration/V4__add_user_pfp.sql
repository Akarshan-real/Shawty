ALTER TABLE users
    ADD COLUMN pfp VARCHAR(32) NOT NULL DEFAULT 'LUFFY';

ALTER TABLE users
    ADD CONSTRAINT ck_users_pfp CHECK (
        pfp IN (
            'ACE', 'BROOK', 'BUGGY', 'CHOPPA', 'CORAZON', 'DOFI', 'ENEL',
            'FRANKY', 'JIMBE', 'LAW', 'LUFFY', 'MERRY', 'NAMI', 'ROBIN',
            'ROGER', 'SANJI', 'SHANKS', 'SUNNY', 'USOPP', 'YAMATO', 'ZORO'
        )
    );

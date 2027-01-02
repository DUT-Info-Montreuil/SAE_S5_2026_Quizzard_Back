-- =====================================================================================
-- V9 : positions proposées après l'import d'une nouvelle version du cours (QUIZZARD-210, UC6).
--
-- « valide » dit qu'une position attend la validation de l'enseignant, mais pas pourquoi ni d'où vient la page. Ces
-- deux colonnes permettent de rouvrir l'aperçu après un rechargement de l'éditeur (E3). Les lignes existantes ont
-- toutes valide = TRUE : elles respectent les contraintes sans reprise de données.
-- =====================================================================================

ALTER TABLE page_inseree
    ADD COLUMN etat_proposition      VARCHAR(12),
    ADD COLUMN numero_page_precedent INT,
    ADD CONSTRAINT ck_page_inseree_etat_proposition
        CHECK (etat_proposition IN ('INCHANGEE', 'DEPLACEE', 'A_VERIFIER')),
    -- Une position est validée, ou proposée avec son état et son ancien numéro.
    ADD CONSTRAINT ck_page_inseree_proposition
        CHECK (valide = (etat_proposition IS NULL) AND valide = (numero_page_precedent IS NULL));

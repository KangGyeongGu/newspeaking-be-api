CREATE TABLE learning_history (
                                  learn_history_id     BIGSERIAL PRIMARY KEY,
                                  status               VARCHAR(20) NOT NULL,
                                  ipa_score_id         BIGINT UNIQUE,
                                  member_id            BIGINT NOT NULL REFERENCES members (id),
                                  news_category        VARCHAR(255),
                                  audio_object_key     VARCHAR(512),
                                  overall_score        DOUBLE PRECISION,
                                  pronunciation_score  DOUBLE PRECISION,
                                  context_check_score  DOUBLE PRECISION,
                                  grammar_score        DOUBLE PRECISION,
                                  keyword_usage_score  DOUBLE PRECISION,
                                  result_json          TEXT,
                                  created_at           TIMESTAMP WITH TIME ZONE NOT NULL,
                                  updated_at           TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE ipa_score (
                           ipa_score_id        BIGSERIAL PRIMARY KEY,
                           learning_history_id BIGINT NOT NULL UNIQUE REFERENCES learning_history (learn_history_id),
                           aa_score            DOUBLE PRECISION,
                           ae_score            DOUBLE PRECISION,
                           ah_score            DOUBLE PRECISION,
                           ao_score            DOUBLE PRECISION,
                           aw_score            DOUBLE PRECISION,
                           ay_score            DOUBLE PRECISION,
                           b_score             DOUBLE PRECISION,
                           ch_score            DOUBLE PRECISION,
                           d_score             DOUBLE PRECISION,
                           dh_score            DOUBLE PRECISION,
                           eh_score            DOUBLE PRECISION,
                           er_score            DOUBLE PRECISION,
                           ey_score            DOUBLE PRECISION,
                           f_score             DOUBLE PRECISION,
                           g_score             DOUBLE PRECISION,
                           hh_score            DOUBLE PRECISION,
                           ih_score            DOUBLE PRECISION,
                           iy_score            DOUBLE PRECISION,
                           jh_score            DOUBLE PRECISION,
                           k_score             DOUBLE PRECISION,
                           l_score             DOUBLE PRECISION,
                           m_score             DOUBLE PRECISION,
                           n_score             DOUBLE PRECISION,
                           ng_score            DOUBLE PRECISION,
                           ow_score            DOUBLE PRECISION,
                           oy_score            DOUBLE PRECISION,
                           p_score             DOUBLE PRECISION,
                           r_score             DOUBLE PRECISION,
                           s_score             DOUBLE PRECISION,
                           sh_score            DOUBLE PRECISION,
                           t_score             DOUBLE PRECISION,
                           th_score            DOUBLE PRECISION,
                           uh_score            DOUBLE PRECISION,
                           uw_score            DOUBLE PRECISION,
                           v_score             DOUBLE PRECISION,
                           w_score             DOUBLE PRECISION,
                           y_score             DOUBLE PRECISION,
                           z_score             DOUBLE PRECISION,
                           zh_score            DOUBLE PRECISION,
                           created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
                           updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE word_evaluation (
                                 word_evaluation_id  BIGSERIAL PRIMARY KEY,
                                 learning_history_id BIGINT NOT NULL REFERENCES learning_history (learn_history_id),
                                 word                VARCHAR(255) NOT NULL,
                                 score               DOUBLE PRECISION,
                                 created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
                                 updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

ALTER TABLE learning_history
    ADD CONSTRAINT fk_learning_history_ipa_score
        FOREIGN KEY (ipa_score_id) REFERENCES ipa_score (ipa_score_id);

CREATE INDEX idx_learning_history_member ON learning_history (member_id);
CREATE INDEX idx_word_evaluation_history ON word_evaluation (learning_history_id);

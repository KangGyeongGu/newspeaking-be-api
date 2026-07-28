package com.newspeaking.beapi.modules.scoring.domain;

import com.newspeaking.beapi.common.domain.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

@Entity
@Table(name = "ipa_score")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IpaScore extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ipa_score_id")
    private Long id;

    @Column(name = "learning_history_id", nullable = false, unique = true)
    private Long learningHistoryId;

    @Column(name = "aa_score") private Double aaScore;
    @Column(name = "ae_score") private Double aeScore;
    @Column(name = "ah_score") private Double ahScore;
    @Column(name = "ao_score") private Double aoScore;
    @Column(name = "aw_score") private Double awScore;
    @Column(name = "ay_score") private Double ayScore;
    @Column(name = "b_score")  private Double bScore;
    @Column(name = "ch_score") private Double chScore;
    @Column(name = "d_score")  private Double dScore;
    @Column(name = "dh_score") private Double dhScore;
    @Column(name = "eh_score") private Double ehScore;
    @Column(name = "er_score") private Double erScore;
    @Column(name = "ey_score") private Double eyScore;
    @Column(name = "f_score")  private Double fScore;
    @Column(name = "g_score")  private Double gScore;
    @Column(name = "hh_score") private Double hhScore;
    @Column(name = "ih_score") private Double ihScore;
    @Column(name = "iy_score") private Double iyScore;
    @Column(name = "jh_score") private Double jhScore;
    @Column(name = "k_score")  private Double kScore;
    @Column(name = "l_score")  private Double lScore;
    @Column(name = "m_score")  private Double mScore;
    @Column(name = "n_score")  private Double nScore;
    @Column(name = "ng_score") private Double ngScore;
    @Column(name = "ow_score") private Double owScore;
    @Column(name = "oy_score") private Double oyScore;
    @Column(name = "p_score")  private Double pScore;
    @Column(name = "r_score")  private Double rScore;
    @Column(name = "s_score")  private Double sScore;
    @Column(name = "sh_score") private Double shScore;
    @Column(name = "t_score")  private Double tScore;
    @Column(name = "th_score") private Double thScore;
    @Column(name = "uh_score") private Double uhScore;
    @Column(name = "uw_score") private Double uwScore;
    @Column(name = "v_score")  private Double vScore;
    @Column(name = "w_score")  private Double wScore;
    @Column(name = "y_score")  private Double yScore;
    @Column(name = "z_score")  private Double zScore;
    @Column(name = "zh_score") private Double zhScore;

    public static IpaScore of(Long learningHistoryId, Map<String, Double> phonemes) {
        IpaScore score = new IpaScore();
        score.learningHistoryId = learningHistoryId;
        if (phonemes != null) {
            phonemes.forEach(score::assign);
        }
        return score;
    }

    private void assign(String code, Double value) {
        switch (code) {
            case "aa" -> aaScore = value;   case "ae" -> aeScore = value;
            case "ah" -> ahScore = value;   case "ao" -> aoScore = value;
            case "aw" -> awScore = value;   case "ay" -> ayScore = value;
            case "b"  -> bScore = value;    case "ch" -> chScore = value;
            case "d"  -> dScore = value;    case "dh" -> dhScore = value;
            case "eh" -> ehScore = value;   case "er" -> erScore = value;
            case "ey" -> eyScore = value;   case "f"  -> fScore = value;
            case "g"  -> gScore = value;    case "hh" -> hhScore = value;
            case "ih" -> ihScore = value;   case "iy" -> iyScore = value;
            case "jh" -> jhScore = value;   case "k"  -> kScore = value;
            case "l"  -> lScore = value;    case "m"  -> mScore = value;
            case "n"  -> nScore = value;    case "ng" -> ngScore = value;
            case "ow" -> owScore = value;   case "oy" -> oyScore = value;
            case "p"  -> pScore = value;    case "r"  -> rScore = value;
            case "s"  -> sScore = value;    case "sh" -> shScore = value;
            case "t"  -> tScore = value;    case "th" -> thScore = value;
            case "uh" -> uhScore = value;   case "uw" -> uwScore = value;
            case "v"  -> vScore = value;    case "w"  -> wScore = value;
            case "y"  -> yScore = value;    case "z"  -> zScore = value;
            case "zh" -> zhScore = value;
            default -> {  }
        }
    }
}

package com.newspeaking.beapi.modules.scoring.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public enum IpaCode {
    AA("ɑ"), AE("æ"), AH("ə"), AO("ɔ"), AW("aʊ"), AY("aɪ"),
    EH("ɛ"), ER("ɚ"), EY("eɪ"), IH("ɪ"), IY("i"), OW("oʊ"),
    OY("ɔɪ"), UH("ʊ"), UW("u"),
    B("b"), CH("tʃ"), D("d"), DH("ð"), F("f"), G("g"),
    HH("h"), JH("dʒ"), K("k"), L("l"), M("m"), N("n"),
    NG("ŋ"), P("p"), R("r"), S("s"), SH("ʃ"), T("t"),
    TH("θ"), V("v"), W("w"), Y("j"), Z("z"), ZH("ʒ");

    private static final Map<String, IpaCode> BY_IPA = new HashMap<>();

    static {
        for (IpaCode code : values()) {
            BY_IPA.put(code.ipa, code);
        }
    }

    private final String ipa;

    IpaCode(String ipa) {
        this.ipa = ipa;
    }

    public static Optional<IpaCode> safeFromIpa(String ipa) {
        return Optional.ofNullable(BY_IPA.get(ipa));
    }
}

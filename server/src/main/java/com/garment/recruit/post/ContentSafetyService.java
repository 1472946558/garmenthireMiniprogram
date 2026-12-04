package com.garment.recruit.post;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class ContentSafetyService {
    private static final List<String> BLOCKED = List.of(
            "赌博", "博彩", "毒品", "色情", "裸聊", "传销", "代孕", "诈骗", "刷单",
            "黑中介", "办假证", "办证", "发票", "枪支", "爆炸物", "迷药",
            "押金", "保证金", "培训费", "服装费", "体检费"
    );
    private static final Set<String> CHARGE_WORDS = Set.of("押金", "保证金", "培训费", "服装费", "体检费");

    public SafetyResult check(String title, String content) {
        String text = ((title == null ? "" : title) + "\n" + (content == null ? "" : content)).toLowerCase();
        for (String word : BLOCKED) {
            if (!text.contains(word)) continue;
            if (CHARGE_WORDS.contains(word) && isNegated(text, word)) continue;
            return new SafetyResult(false, word, "内容包含平台禁止词“" + word + "”，请修改后再提交");
        }
        return new SafetyResult(true, null, null);
    }

    private static boolean isNegated(String text, String word) {
        return text.contains("不收取" + word)
                || text.contains("不收" + word)
                || text.contains("不交" + word)
                || text.contains("无需" + word)
                || text.contains("禁止" + word)
                || text.contains("严禁" + word);
    }

    public record SafetyResult(boolean passed, String word, String message) {}
}

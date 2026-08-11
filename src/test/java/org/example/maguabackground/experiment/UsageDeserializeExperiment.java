package org.example.maguabackground.experiment;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 独立实验：验证 Jackson 3 对「非静态内部类」的反序列化行为。
 *
 * 场景：项目 Usage 中的 CompletionTokensDetails 是【非静态内部类】，
 * 用你实测的真实 usage JSON 走一遍 treeToValue，观察是否抛异常。
 *
 * 运行方式：直接在 IDE 里 Run 这个 main 方法即可。
 */
public class UsageDeserializeExperiment {

    /**
     * 完全复刻项目 Usage 的结构 —— 关键点：
     * CompletionTokensDetails / PromptTokensDetails 都是【非静态内部类】（没加 static）。
     */
    public static class Usage {
        // 返回的token数
        public int completion_tokens;

        // 请求的token数
        public int prompt_tokens;

        // 该次所有token数
        public int total_tokens;

        // 缓存命中的token数
        public int prompt_cache_hit_tokens;

        // 缓存未命中的token数
        public int prompt_cache_miss_tokens;

        // 思维链的token数（明细对象）—— 非静态内部类，有默认实例
        public CompletionTokensDetails completion_tokens_details = new CompletionTokensDetails();

        // 请求侧的明细对象（缓存命中 token 数等）—— 非静态内部类，有默认实例
        public PromptTokensDetails prompt_tokens_details = new PromptTokensDetails();

        /** 非静态内部类（复刻原 private class，只是改成 public 便于访问） */
        public class CompletionTokensDetails {
            public int reasoning_tokens;
        }

        /** 非静态内部类 */
        public class PromptTokensDetails {
            public int cached_tokens;
        }
    }

    public static void main(String[] args) {
        // 你实测返回的真实 usage JSON
        String rawJson = "{\"prompt_tokens\":39167,\"completion_tokens\":1419,\"total_tokens\":40586,"
                + "\"prompt_tokens_details\":{\"cached_tokens\":38400},"
                + "\"completion_tokens_details\":{\"reasoning_tokens\":1169},"
                + "\"prompt_cache_hit_tokens\":38400,\"prompt_cache_miss_tokens\":767}";

        System.out.println("========== 实验开始 ==========");
        System.out.println("输入 JSON:");
        System.out.println(rawJson);
        System.out.println();

        JsonMapper jsonMapper = JsonMapper.builder().build();
        try {
            JsonNode node = jsonMapper.readTree(rawJson);
            System.out.println(">>> treeToValue(Usage.class) ...");
            Usage usage = jsonMapper.treeToValue(node, Usage.class);

            System.out.println("【成功】反序列化没有抛异常！");
            System.out.println("  prompt_tokens            = " + usage.prompt_tokens);
            System.out.println("  completion_tokens        = " + usage.completion_tokens);
            System.out.println("  total_tokens             = " + usage.total_tokens);
            System.out.println("  prompt_cache_hit_tokens  = " + usage.prompt_cache_hit_tokens);
            System.out.println("  prompt_cache_miss_tokens = " + usage.prompt_cache_miss_tokens);
            System.out.println("  completion_tokens_details = " + (usage.completion_tokens_details == null ? "null" : usage.completion_tokens_details.reasoning_tokens));
            System.out.println("  prompt_tokens_details     = " + (usage.prompt_tokens_details == null ? "null" : usage.prompt_tokens_details.cached_tokens));
        } catch (Exception e) {
            System.out.println("【失败】反序列化抛出了异常！");
            System.out.println("  异常类型: " + e.getClass().getName());
            System.out.println("  异常信息: " + e.getMessage());
            System.out.println();
            System.out.println("完整堆栈:");
            e.printStackTrace();
        }
        System.out.println();
        System.out.println("========== 实验结束 ==========");
    }
}

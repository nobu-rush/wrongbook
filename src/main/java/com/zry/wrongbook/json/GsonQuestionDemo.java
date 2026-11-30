package com.zry.wrongbook.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.zry.wrongbook.entity.Question;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Gson 双向转换演示：JSON 字符串 ⇄ Question 对象。
 *
 * <p>流程：fromJson 反序列化 → 打印字段 → toJson 序列化 → 对比两次文本
 * → 再解析一次做往返校验 → 最后演示 List 的读写。</p>
 *
 * <p>运行方式：给项目配好 Gson 依赖后（见 pom.xml），在 IDE 里直接运行本类的 main。</p>
 */
public class GsonQuestionDemo {

    /**
     * 第 1 步：准备好的 JSON 字符串。
     * 这里用了 Java 15+ 的文本块（"""），省去把每个双引号写成 \" 的麻烦。
     * 注意：wrong_count 是下划线风格，靠实体字段上的 @SerializedName 完成映射。
     */
    private static final String JSON = """
            {
              "id": 1,
              "tag": "数学",
              "content": "1 + 1 = ?",
              "answer": "2",
              "wrong_count": 3
            }
            """;

    public static void main(String[] args) {
        /*
         * Gson 实例是线程安全的，创建一次复用即可。
         *   setPrettyPrinting()   输出带缩进，便于人看和调试
         *   disableHtmlEscaping() 不把 < > & = ' 转成 \u003c 之类，题干含符号时更可读
         * 不加 serializeNulls()：值为 null 的字段默认不输出，JSON 更干净。
         */
        Gson gson = new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .create();

        // ============ 第 2 步：JSON → 对象，打印字段 ============
        System.out.println("===== 1. fromJson：字符串 → 对象 =====");
        Question question = gson.fromJson(JSON, Question.class);

        System.out.println("id         = " + question.getId());
        System.out.println("tag        = " + question.getTag());
        System.out.println("content    = " + question.getContent());
        System.out.println("answer     = " + question.getAnswer());
        System.out.println("wrongCount = " + question.getWrongCount());
        System.out.println("toString   = " + question);

        // Gson 不做任何校验：字段缺失时 int 得 0、String 得 null，读出来要自己判断。
        if (question.getWrongCount() == 0) {
            System.out.println("!! wrong_count 没映射上，请检查 @SerializedName");
        }

        // ============ 第 3 步：对象 → JSON，对比差异 ============
        System.out.println("\n===== 2. toJson：对象 → 字符串 =====");
        String back = gson.toJson(question);
        System.out.println(back);

        System.out.println("\n----- 两次输出对比 -----");
        System.out.println("原串长度   = " + JSON.length());
        System.out.println("回串长度   = " + back.length());
        System.out.println("字符串相等 = " + JSON.equals(back)
                + "   ← 一般不相等，不能用它判断转换成功");

        /*
         * 判断“内容”是否一致的正确方式：两边都解析成 JsonElement 再比较。
         * JsonObject 的 equals 不看键的顺序，也不看空白和缩进。
         */
        boolean sameContent = JsonParser.parseString(JSON)
                .equals(JsonParser.parseString(back));
        System.out.println("语义相等   = " + sameContent + "   ← 这才说明数据没丢");

        // ============ 第 4 步：往返校验（对象 → 文本 → 对象） ============
        System.out.println("\n===== 3. 往返校验 =====");
        Question copy = gson.fromJson(back, Question.class);
        boolean roundTripOk =
                copy.getId() == question.getId()
                && Objects.equals(copy.getTag(), question.getTag())
                && Objects.equals(copy.getContent(), question.getContent())
                && Objects.equals(copy.getAnswer(), question.getAnswer())
                && copy.getWrongCount() == question.getWrongCount();
        System.out.println("往返后字段完全一致 = " + roundTripOk);

        // ============ 第 5 步：List<Question> 的读写 ============
        System.out.println("\n===== 4. 列表读写 =====");
        List<Question> book = new ArrayList<>();
        book.add(new Question(1L, "数学", "1 + 1 = ?", "2"));
        book.add(new Question(2L, "英语", "apple 的中文意思是？", "苹果"));
        book.get(1).addWrongOnce(); // 第二条做错两次

        String arrayJson = gson.toJson(book);
        System.out.println("列表 → JSON：\n" + arrayJson);

        /*
         * 反序列化泛型集合必须用 TypeToken 保留 <Question> 信息。
         * 如果只写 List.class，元素会被解析成 LinkedTreeMap 而不是 Question。
         */
        Type listType = new TypeToken<List<Question>>() { }.getType();
        List<Question> parsed = gson.fromJson(arrayJson, listType);
        System.out.println("\nJSON → 列表：");
        for (Question q : parsed) {
            System.out.println("  " + q);
        }
    }
}

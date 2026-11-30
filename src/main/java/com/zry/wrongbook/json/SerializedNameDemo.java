package com.zry.wrongbook.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;

/**
 * 演示三件事：
 *
 * <ol>
 *   <li>{@code @SerializedName} 把 question_id 映射到 id、wrong_count 映射到 wrongCount；</li>
 *   <li>{@code alternate} 让同一个字段还能兼容旧名字（id、wrongCount）；</li>
 *   <li>用 {@link JsonParser} 手动读取实体类里没有定义的嵌套字段。</li>
 * </ol>
 *
 * <p>为什么另建 DTO 而不改 entity.Question？
 * question_id 是外部接口的字段风格，实体类保持自己的 id 更干净；
 * 如果直接把 Question.id 注解成 question_id，之前按 "id" 序列化的代码会全部变形。</p>
 */
public class SerializedNameDemo {

    /**
     * 新接口返回的 JSON：
     * 主键叫 question_id，次数叫 wrong_count，另外带一个嵌套的 meta 对象。
     * meta 故意不在 DTO 里建字段，留给第 3 部分用 JsonParser 手动取。
     */
    private static final String NEW_JSON = """
            {
              "question_id": 1001,
              "tag": "数学",
              "content": "解方程 2x + 3 = 7",
              "answer": "x = 2",
              "wrong_count": 4,
              "meta": {
                "source": "期中考试",
                "difficulty": 3,
                "knowledge_points": ["一元一次方程", "移项"]
              }
            }
            """;

    /**
     * 历史数据：主键叫 id，次数是驼峰 wrongCount。
     * 字段上的 alternate 让同一份 DTO 也能读这种旧格式。
     */
    private static final String LEGACY_JSON = """
            {
              "id": 1001,
              "tag": "数学",
              "content": "解方程 2x + 3 = 7",
              "answer": "x = 2",
              "wrongCount": 4
            }
            """;

    public static void main(String[] args) {
        Gson gson = new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .create();

        // ================= 1. 新字段名：question_id → id =================
        System.out.println("===== 1. question_id / wrong_count 映射到实体字段 =====");
        QuestionDto dto = gson.fromJson(NEW_JSON, QuestionDto.class);

        System.out.println("id         = " + dto.getId());
        System.out.println("tag        = " + dto.getTag());
        System.out.println("content    = " + dto.getContent());
        System.out.println("answer     = " + dto.getAnswer());
        System.out.println("wrongCount = " + dto.getWrongCount());

        /*
         * 序列化时 Gson 只用 value 指定的名字，alternate 只影响反序列化。
         * 所以输出里是 question_id / wrong_count，不会冒出 id / wrongCount。
         */
        System.out.println("\n再序列化回去（注意键名固定用 value）：");
        System.out.println(gson.toJson(dto));

        // ================= 2. alternate：兼容旧字段名 =================
        System.out.println("\n===== 2. alternate 兼容旧字段名 =====");
        QuestionDto legacy = gson.fromJson(LEGACY_JSON, QuestionDto.class);
        System.out.println("旧格式里的 id         -> " + legacy.getId());
        System.out.println("旧格式里的 wrongCount -> " + legacy.getWrongCount());
        System.out.println("tag                   -> " + legacy.getTag());

        // ================= 3. JsonParser：手动取嵌套字段 =================
        System.out.println("\n===== 3. JsonParser 手动取嵌套字段 =====");

        /*
         * JsonParser.parseString 返回的是“树模型” JsonElement，不经过任何实体类。
         * 适合：只关心一两个字段、结构不固定、或者字段类型和实体对不上。
         * 缺点：所有类型转换要自己写，字段名写错只能运行时才发现。
         */
        JsonObject root = JsonParser.parseString(NEW_JSON).getAsJsonObject();

        long questionId = root.get("question_id").getAsLong();
        System.out.println("question_id = " + questionId);

        // 取嵌套对象：meta 不存在时 getAsJsonObject 会返回 null 或抛异常，先判断
        if (root.has("meta") && root.get("meta").isJsonObject()) {
            JsonObject meta = root.getAsJsonObject("meta");

            String source = meta.get("source").getAsString();
            int difficulty = meta.get("difficulty").getAsInt();
            System.out.println("meta.source     = " + source);
            System.out.println("meta.difficulty = " + difficulty);

            // 取嵌套数组：getAsJsonArray 后可以 size()、for-each 遍历
            JsonArray points = meta.getAsJsonArray("knowledge_points");
            System.out.println("知识点共 " + points.size() + " 个：");
            for (JsonElement point : points) {
                System.out.println("  - " + point.getAsString());
            }
        }

        /*
         * 容错写法：JSON 里可能没有这个键。
         * 直接 root.get("note").getAsString() 在键不存在时会抛 NullPointerException。
         */
        String note = root.has("note") ? root.get("note").getAsString() : "(JSON 里没有 note 字段)";
        System.out.println("note = " + note);

        /*
         * 常见坑：getAsString() 对数字也能用（会把 3 转成 "3"），
         * 但 getAsInt() 对 "3" 这样的字符串也能转，类型不对时不一定报错，
         * 真正需要严格时可先用 isJsonPrimitive() 判断。
         */
        System.out.println("difficulty 是数字? " + root.getAsJsonObject("meta").get("difficulty").getAsJsonPrimitive().isNumber());

        // ================= 4. 手动遍历 JSON 数组 =================
        System.out.println("\n===== 4. JsonParser 遍历数组 =====");
        String arrayJson = """
                [
                  { "question_id": 1, "wrong_count": 2 },
                  { "question_id": 2, "wrong_count": 5 }
                ]
                """;
        JsonArray array = JsonParser.parseString(arrayJson).getAsJsonArray();
        int totalWrong = 0;
        for (JsonElement element : array) {
            JsonObject item = element.getAsJsonObject();
            long id = item.get("question_id").getAsLong();
            int wrong = item.get("wrong_count").getAsInt();
            totalWrong += wrong;
            System.out.println("id = " + id + "，错 " + wrong + " 次");
        }
        System.out.println("总错误次数 = " + totalWrong);
    }

    /**
     * 用于接收接口数据的 DTO（Data Transfer Object）。
     *
     * <p>它只描述“接口返回什么”，和业务实体 Question 分开：
     * 接口字段变了只改这里，不会波及控制台、仓库等其他层。</p>
     */
    static class QuestionDto {

        /**
         * JSON 中的主键有两种历史写法：新的是 question_id，旧的是 id。
         * value     ：序列化时输出 question_id
         * alternate ：反序列化时依次尝试 id、questionId
         */
        @SerializedName(value = "question_id", alternate = {"id", "questionId"})
        private long id;

        private String tag;

        private String content;

        private String answer;

        /** 同理：输出 wrong_count，读取时也接受 wrongCount。 */
        @SerializedName(value = "wrong_count", alternate = {"wrongCount"})
        private int wrongCount;

        public long getId() {
            return id;
        }

        public void setId(long id) {
            this.id = id;
        }

        public String getTag() {
            return tag;
        }

        public void setTag(String tag) {
            this.tag = tag;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public String getAnswer() {
            return answer;
        }

        public void setAnswer(String answer) {
            this.answer = answer;
        }

        public int getWrongCount() {
            return wrongCount;
        }

        public void setWrongCount(int wrongCount) {
            this.wrongCount = wrongCount;
        }

        @Override
        public String toString() {
            return id + " [" + tag + "] " + content + "（错 " + wrongCount + " 次）";
        }
    }
}

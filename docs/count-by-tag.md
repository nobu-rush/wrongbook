# 按标签统计：HashMap + merge → TreeMap

在 [QuestionBook.java:186](../src/com/zry/wrongbook/repository/QuestionBook.java#L186-L198)
新增 `countByTag()`，返回按标签字典序排列的 `TreeMap<String, Integer>`。

## 方法实现

```java
public TreeMap<String, Integer> countByTag() {
    Map<String, Integer> counts = new HashMap<>();
    for (Question question : questions) {
        // add() 已经拦了 null，这里再防一手：TreeMap 不接受 null key
        if (question.getTag() == null) {
            continue;
        }
        // 等价于：有该 tag 就把值 +1，没有就先放 1
        counts.merge(question.getTag(), 1, Integer::sum);
    }
    return new TreeMap<>(counts);
}
```

`Map.merge(key, value, remappingFunction)` 的规则：

- key 不存在（或值为 null）→ 直接放入 `value`（这里是 1）；
- key 已存在 → 用 `remappingFunction` 算新值，这里是 `Integer::sum`，
  即 `旧值 + 1`。

所以上面一行同时覆盖了“第一次出现”和“再次出现”两种情况，不用写
`if (containsKey) ... else ...`。

## 为什么先 HashMap 再 TreeMap

- `HashMap` 累加是平均 O(1)，适合“边遍历边计数”；
- `TreeMap` 每次 put 都要 O(log n) 维护红黑树，边统计边排序反而更慢；
- 统计完一次性 `new TreeMap<>(counts)`，只排一次序，语义也最清楚：
  “先用无序结构算，再用有序结构展示”。

`TreeMap` 的 key 天然有序，所以打印时不需要 `Collections.sort`。
返回类型写成 `TreeMap` 而不是 `Map`，是为了让调用方明确拿到的是有序结果，
还能直接用 `firstKey()` / `lastKey()` / `subMap()` 这些方法。

## 调用与打印示例

完整代码见 [CountByTagDemo.java](../src/com/zry/wrongbook/ui/CountByTagDemo.java)：

```java
QuestionBook book = new QuestionBook();
book.add("数学", "3 的平方是多少？", "9");
book.add("英语", "apple 的中文意思？", "苹果");
book.add("数学", "三角形内角和是多少度？", "180");
book.add("Java", "int 类型占几个字节？", "4");
book.add("英语", "book 的复数形式？", "books");
book.add("数学", "1 + 1 = ?", "2");

TreeMap<String, Integer> counts = book.countByTag();

for (Map.Entry<String, Integer> entry : counts.entrySet()) {
    System.out.println("  " + entry.getKey() + "：" + entry.getValue() + " 条");
}
System.out.println("直接打印 TreeMap：" + counts);
```

实际运行输出：

```text
错题本共 6 条，按标签统计：
  Java：1 条
  数学：3 条
  英语：2 条
直接打印 TreeMap：{Java=1, 数学=3, 英语=2}
“数学”共有 3 条
字典序第一个标签：Java，最后一个标签：英语
```

原始日志：[count-by-tag-output.txt](count-by-tag-output.txt)。

## 关于“字典序”的一个坑

`TreeMap` 默认用 `String.compareTo`，比较的是 UTF-16 码点，不是拼音：

- `"Java"` 的 `J` = 74，小于 `"数学"` 的 `数`（U+6570 = 25968），所以 Java 排最前；
- 中文标签之间也按码点排，例如 `"中文"`（中 U+4E2D = 20013）会排在
  `"英语"`（英 U+82F1 = 33521）前面，但按拼音 zhong 应该在 ying 后面。

如果老师要求按拼音排序，需要给 TreeMap 传 `Collator`（`java.text.Collator`）：

```java
TreeMap<String, Integer> pinyinOrder =
        new TreeMap<>(Collator.getInstance(Locale.CHINA));
pinyinOrder.putAll(counts);
```

## 运行

```powershell
cd D:\code\wrongbook\wrongbook
javac -encoding UTF-8 -d bin (Get-ChildItem -Recurse -Filter *.java).FullName
java "-Dstdout.encoding=UTF-8" -cp bin com.zry.wrongbook.ui.CountByTagDemo
```

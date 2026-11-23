# 第二步：遍历删除与导入去重

任务来源：按步骤完成任务（增强 for 里 remove → Iterator.remove → 导入去重）。

运行环境：JDK 25（javac 25.0.4.1 / Windows），源码 UTF-8。完整运行日志见
[step2-run-output.txt](step2-run-output.txt)。日志中的行号是当时运行时的记录，
后续代码有调整，行号以文中链接为准。

## 怎么运行

在 `D:\code\wrongbook\wrongbook` 目录下：

```powershell
.\mvnw.cmd -q clean package
java "-Dstdout.encoding=UTF-8" -cp target/classes com.zry.wrongbook.ui.StepTwoDemo
```

VS Code 里也可以直接打开
[StepTwoDemo.java](../src/main/java/com/zry/wrongbook/ui/StepTwoDemo.java) 点 Run。

## 第 1 步：先复现 ConcurrentModificationException

错误写法在 [QuestionBook.java:122](../src/main/java/com/zry/wrongbook/repository/QuestionBook.java#L122-L133)：

```java
for (Question question : questions) {   // 增强 for 把 iterator 藏起来了
    if (tag.equals(question.getTag())) {
        questions.remove(question);     // 错误行：改的是集合，不是迭代器
        removed++;
    }
}
```

实际运行输出（完整堆栈见日志）：

```text
>>> 捕获到 ConcurrentModificationException，堆栈如下：
java.util.ConcurrentModificationException
    at java.base/java.util.ArrayList$Itr.checkForComodification(ArrayList.java:1096)
    at java.base/java.util.ArrayList$Itr.next(ArrayList.java:1050)
    at com.zry.wrongbook.repository.QuestionBook.removeByTagWrongWay(QuestionBook.java:128)
    at com.zry.wrongbook.ui.StepTwoDemo.demoWrongWay(StepTwoDemo.java:45)
    at com.zry.wrongbook.ui.StepTwoDemo.main(StepTwoDemo.java:29)
异常发生后集合里还剩 5 条（只删掉了第一条，数据已经不一致）：
  2 [英语] apple 的中文意思？（错 1 次）
  3 [数学] 三角形内角和是多少度？（错 1 次）
  ...
```

**为什么会抛：**

- `ArrayList` 里有个 `modCount`，每 `add` / `remove` 一次就 +1；
- 迭代器创建时把当时的 `modCount` 存进自己的 `expectedModCount`；
- `questions.remove(q)` 只让集合的 `modCount` 变了，迭代器的
  `expectedModCount` 还是旧值；
- 增强 for 下一次 `next()` 会先调 `checkForComodification()`，发现两个值不相等，
  立刻抛 `ConcurrentModificationException`。

**为什么栈顶指向 `for` 那行（128 行）而不是 `remove` 那行：**
增强 for 的 `iterator.next()` 被编译器放在循环头，异常是在“下一次取元素”时抛的，
所以堆栈落在 `for` 行。

**为什么说这种写法“有时报错、有时不报”：**
CME 是在 remove 之后的**下一次 `next()`** 才抛。如果被删的正好是最后一条，
`hasNext()` 直接返回 false，循环结束，异常根本不会出现。所以复现时一定要让
被删元素后面还有元素——本 demo 里“数学”有 3 条，且第一条不在末尾。

## 第 2 步：改成 Iterator.remove

正确写法在 [QuestionBook.java:96](../src/main/java/com/zry/wrongbook/repository/QuestionBook.java#L96-L111)：

```java
Iterator<Question> iterator = questions.iterator();
while (iterator.hasNext()) {        // hasNext() 和 next() 成对使用
    Question question = iterator.next();
    if (tag.equals(question.getTag())) {
        iterator.remove();          // 关键：删的是迭代器
        removed++;
    }
}
```

运行结果：

```text
removeByTag("数学") 删除 3 条，剩余 3 条：
  2 [英语] apple 的中文意思？（错 1 次）
  4 [Java] int 类型占几个字节？（错 1 次）
  5 [英语] book 的复数形式？（错 1 次）
```

**两种写法只差一行：** `questions.remove(question)` → `iterator.remove()`。
`Iterator.remove()` 内部会调集合的 `remove`，然后同步
`expectedModCount = modCount`，所以删除后继续遍历是安全的。

**Iterator 版本的约束：**

- `hasNext()` / `next()` 必须配对，一次 `next()` 最多跟一次 `remove()`；
- 必须先 `next()` 再 `remove()`，否则抛 `IllegalStateException`；
- 用迭代器遍历期间，不要再调用 `list.remove / add / clear`。

## 第 3~5 步：6 条导入数据，按编号去重

数据：编号 101、102、103、103、104、105 —— 6 条，其中编号 103 重复两次。

去重代码在 [QuestionBook.java:146](../src/main/java/com/zry/wrongbook/repository/QuestionBook.java#L146-L176)：

```java
Set<Long> seenIds = new HashSet<>();
...
if (!seenIds.add(question.getId())) {
    continue;                       // add 返回 false：编号重复，跳过
}
questions.add(question);
```

运行结果：

```text
去重前：6 条
去重后：5 条（跳过 1 条重复编号）
现在错题本里共 5 条：
  101 [数学] 2 + 2 = ?（错 1 次）
  102 [英语] cat 的中文意思？（错 1 次）
  103 [Java] String 是可变的吗？（错 1 次）
  104 [数学] 5 的阶乘是多少？（错 1 次）
  105 [英语] dog 的中文意思？（错 1 次）
```

**`Set.add` 的返回值：** `true` = 这个编号第一次出现，保留；`false` = 已存在，
丢弃。一次调用同时完成“判断 + 登记”，比先 `contains` 再 `add` 少一次查找。

实现里还做了两件小事：

- `seenIds` 预先放入本子已有的编号，重复导入同一批数据也不会出现同号错题；
- 导入后把 `nextId` 顶到 `最大编号 + 1`，以后 `add()` 不会撞号。

## 对照“看代码重点”自查

| 检查项 | 结论 |
| --- | --- |
| 两种写法差在哪一行 | 错误版 `questions.remove(question)`（130 行）vs 正确版 `iterator.remove()`（106 行） |
| hasNext / next 是否配对 | 配对：`while (iterator.hasNext())`，循环体内只调一次 `next()` |
| 删除后有没有继续遍历 | 正确版继续 while，安全；错误版下一次 `next()` 立即 CME |
| 6 条数据、2 条重号 | 101~105，103 出现 2 次 |
| 去重前后数量 | 6 条 → 5 条，跳过 1 条 |

> 说明：`removeByTagWrongWay` 标了 `@Deprecated`，只用于课堂演示复现异常，
> 正式代码里调用的是 `removeByTag`。
